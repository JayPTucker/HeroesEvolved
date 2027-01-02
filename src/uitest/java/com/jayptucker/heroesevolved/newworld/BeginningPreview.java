package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.client.newworld.LandfallClient;
import com.jayptucker.heroesevolved.client.newworld.LoadingFall;
import com.jayptucker.heroesevolved.client.newworld.VolumeTitle;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import com.jayptucker.heroesevolved.worldwalking.Bearer;
import com.jayptucker.heroesevolved.worldwalking.Hilt;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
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
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * A world started as a player starts one (newworld/Beginning), with nothing staged: pressing Create, whatever the game shows until they hang
 * in the sky, the loading fall for as long as the town takes to be chosen and the land to be made, the change of world behind it, the land, the
 * strike, the volume's title, and getting up. Run {@code python3 tools/preview.py beginning}; photographs in
 * {@code build/beginning-preview/screenshots/}: {@code 0-wait-*} every half second until they come to, by the clock on the wall.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class BeginningPreview {
    private static boolean started, over;
    private static int startup, age, struck = -1, up = -1, woke, seamAt = -1;
    private static long pressed, lastShot, fell, came;
    private static String capture, was = "";

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> PreviewQuiet.guard("beginning", () -> task.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id))));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.beginning")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(Integer.getInteger("heroes.preview.view", 10));
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(0D);
            pressed = System.currentTimeMillis();
            mc.createWorldOpenFlows().createFreshLevel("Beginning-" + pressed,
                    new LevelSettings("Beginning Preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(Long.getLong("heroes.preview.seed", 73), true, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL).createWorldDimensions(), mc.screen);
            return;
        }
        if (pressed == 0 || mc.player == null || mc.level == null) return;
        age++;
        String where = mc.level.dimension().location().getPath();
        if (!where.equals(was)) {
            PreviewQuiet.report("BEGINNING_IN " + where + " after " + since() + " s");
            if (was.equals("sky") && where.equals("new_world")) { seamAt = age; fell = System.currentTimeMillis(); }
            was = where;
        }
        if (seamAt >= 0 && age - seamAt < 12) capture = String.format(Locale.ROOT, "1-seam-%02d.png", age - seamAt);
        float e = LandfallClient.eyes(0);
        if (!LoadingFall.on() && e > 0 && came == 0) {
            came = System.currentTimeMillis();
            PreviewQuiet.report("BEGINNING_LOADED after " + since() + " s");
            PreviewQuiet.check("BEGINNING_WAIT", seamAt >= 0, "they hung in the sky until there was somewhere to fall to, and the same fall went on");
            server(p -> PreviewQuiet.check("BEGINNING_TOWN", FirstTown.bell(p.serverLevel()) != null && NewWorldData.get(p.getServer()).crossed(p.getUUID()).began(), "the first town is chosen, and they came as everyone in this world does"));
        }
        for (int at : new int[]{72, 98, 118, 150}) if (e >= at && woke < at) { woke = at; capture = "2-eyes-" + at + ".png"; }
        if (struck < 0 && came > 0 && LandfallClient.on() && !LandfallClient.falling()) struck = age;
        if (struck >= 0 && age - struck == 22) capture = "3-the-crater.png";
        float title = VolumeTitle.t(0);
        for (int at : new int[]{70, 160, 259, 350, 425}) if (title == at) capture = "4-title-" + at + ".png";
        if (struck >= 0 && up < 0 && !LandfallClient.on()) up = age;
        if (up >= 0 && age - up == 30) {
            capture = "5-up.png";
            PreviewQuiet.check("BEGINNING_STEEL", mc.player.getMaxHealth() == 16, "the first to come down has the blade's steel in two hearts");
            server(p -> {
                PreviewQuiet.check("BEGINNING_HILT", Bearer.is(p) && p.getInventory().contains(Hilt::is), "and what is left of Hiro's sword");
                PreviewQuiet.check("BEGINNING_POWER", !PlayerAbilityService.getData(p).hasAssignedPower() || PlayerAbilityService.getData(p).assignedPower().filter(a -> !a.getValue().isUnlocked()).isPresent(), "no power awake in them");
                PreviewQuiet.report("BEGINNING_LEAD " + com.jayptucker.heroesevolved.reborn.Reborn.lead(p));
            });
        }
        if (up >= 0 && age - up == 60) PreviewQuiet.quit();
        if (age > 6000) { PreviewQuiet.report("BEGINNING FAIL it never got to the ground (eyes " + e + ", loading " + LoadingFall.on() + ")"); PreviewQuiet.quit(); }
    }

    private static String since() { return String.format(Locale.ROOT, "%.1f", (System.currentTimeMillis() - pressed) / 1000.0); }

    @SubscribeEvent
    public static void frame(RenderFrameEvent.Post event) {
        long now = System.currentTimeMillis();
        // Whatever the game shows from the press on, in a world or not.
        if (pressed > 0 && came == 0 && capture == null && now - lastShot >= (now - pressed < 15_000 ? 500 : 4_000)) {
            lastShot = now;
            shoot(String.format(Locale.ROOT, "0-wait-%05.1f.png", (now - pressed) / 1000.0));
        }
        if (capture != null) { shoot(capture); capture = null; }
    }

    private static void shoot(String name) {
        var mc = Minecraft.getInstance();
        try (var shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var f = mc.gameDirectory.toPath().resolve("screenshots").resolve(name);
            Files.createDirectories(f.getParent());
            shot.writeToFile(f);
        } catch (Exception e) {
            PreviewQuiet.report("BEGINNING FAIL " + name + ": " + e);
        }
    }
}

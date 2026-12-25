package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.hole.DriftFilm;
import com.jayptucker.heroesevolved.client.newworld.LandfallClient;
import com.jayptucker.heroesevolved.client.newworld.LoadingFall;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.hole.BlackHole;
import com.jayptucker.heroesevolved.network.ClientScreenTintState;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldGeometry;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
 * From the black hole into the new world in the player's own eyes (client/hole/DriftFilm, client/newworld/LandfallClient):
 * the console sends them into the hole at midnight, in the rain; adrift in space, the turn to
 * the sun, the powers going by and striking it, the rift bursting behind them, the pull, the light; the loading fall
 * (client/newworld/LoadingFall), blurred, until the land is there; a blink and a clear sky, the land as they roll over, and the camera
 * leaving them for the fall as it always was, to the strike; the volume's title over the crater; and up. Run:
 * {@code ./gradlew runClient --init-script tools/drift-preview.init.gradle}, about a minute; photographs in
 * {@code build/drift-preview/screenshots/}, numbered by their clocks. {@code -Pframes=1} also photographs
 * every tick from the light to the camera leaving them into {@code frames/} there, for a clip (a slow computer needs
 * {@code heroes.preview.tickrate} too, or it skips some). HolePreview has the whole death.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class DriftPreview {
    private static final int[] DRIFT = {8, 40, 66, 78, 100, 110, 114, 122, 134, 141, 145, 152, 160, 170, 174, 180, 187, 193, 199, 206, 212, 221}, EYES = {66, 72, 80, 98, 118, 128, 150},
            LOADING = {2, 8, 14, 20, 26, 34, 40, 48, 56, 66, 80, 94};
    private static final boolean FRAMES = Integer.getInteger("heroes.preview.frames", 0) > 0;
    private static boolean started;
    private static int startup, age, drifted, loading, woke, out = -1, struck = -1;
    private static double height;
    /** Ticks from the strike to their being on their feet. */
    private static boolean sunSeen;
    private static int seen, whole;
    private static final int up = NewWorldGeometry.SAFE_AFTER + com.jayptucker.heroesevolved.newworld.VolumeGeometry.TITLE + com.jayptucker.heroesevolved.newworld.ThroneGeometry.LENGTH + 4;
    private static String capture, frame;

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> PreviewQuiet.guard("drift", () -> task.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id))));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.drift")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(12);
            mc.options.fov().set(70);
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(0D);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Drift-" + System.currentTimeMillis(),
                    new LevelSettings("Drift Preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(73, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++;
        if (age % 20 == 0) { ClientScreenTintState.clear(); mc.getToasts().clear(); }
        if (age == 104) server(PrologueService::skip);
        if (age == 120) server(p -> {
            CryoChamberService.release(p);
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.TIME_MANIPULATION_ID));
            // Something to burn: armor on, a full pack, the story's sword.
            p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
            p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
            p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
            p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
            var things = java.util.List.of(Items.DIAMOND_PICKAXE, Items.DIAMOND_SWORD, Items.BOW, Items.BREAD, Items.TORCH, Items.OAK_LOG, Items.IRON_INGOT, Items.COOKED_BEEF,
                    Items.WATER_BUCKET, Items.COBBLESTONE, Items.ARROW, Items.GOLD_INGOT, Items.EMERALD, Items.LAPIS_LAZULI, Items.REDSTONE, Items.COAL, Items.STRING, Items.BONE,
                    Items.GUNPOWDER, Items.ENDER_PEARL, Items.GOLDEN_APPLE, Items.OBSIDIAN, Items.GLASS, Items.SADDLE);
            for (int i = 0; i < things.size(); i++) p.getInventory().setItem(i, new ItemStack(things.get(i), things.get(i).getDefaultMaxStackSize() > 1 ? 7 + i % 9 : 1));
            p.getInventory().setItem(30, new ItemStack(com.jayptucker.heroesevolved.registry.ModItems.HIRO_SWORD.get()));
            var overworld = p.getServer().overworld();
            overworld.setDayTime(18000);
            overworld.setWeatherParameters(0, 6000, true, false);
        });
        if (age == 130) server(p -> PreviewQuiet.report("DRIFT_TAKEN " + BlackHole.takeNow(p)));
        float t = DriftFilm.t(0), e = LandfallClient.eyes(0);
        if (t >= 0 && drifted < DRIFT.length && t >= DRIFT[drifted]) capture = String.format(Locale.ROOT, "1-drift-%03d.png", DRIFT[drifted++]);
        if (LoadingFall.on() && loading < LOADING.length && LoadingFall.age(0) >= LOADING[loading]) capture = String.format(Locale.ROOT, "1b-loading-%03d.png", LOADING[loading++]);
        if (FRAMES && (t >= DRIFT[DRIFT.length - 1] - 12 || drifted == DRIFT.length && (out < 0 || age - out < 40))) frame = String.format(Locale.ROOT, "frames/%05d.png", age);
        if (e >= 0 && mc.screen == null && woke < EYES.length && e >= EYES[woke]) {
            capture = String.format(Locale.ROOT, "2-eyes-%03d.png", EYES[woke++]);
            if (woke == 1 || woke == 3 || woke == EYES.length) land(mc, EYES[woke - 1]);
            if (woke == 1) {
                PreviewQuiet.check("DRIFT_SEEN", drifted == DRIFT.length, "they floated in space first (" + drifted + " photographs of " + DRIFT.length + ")");
                server(p -> {
                    long hour = p.level().getDayTime() % 24000;
                    PreviewQuiet.check("DRIFT_SUNNY", NewWorld.is(p.level()) && hour >= NewWorldGeometry.MORNING && hour <= NewWorldGeometry.AFTERNOON && !p.level().isRaining(),
                            "midnight in the rain became a sunny morning (hour " + hour + ", in " + p.level().dimension().location() + ")");
                });
            }
        }
        if (LandfallClient.falling() && e < 0 && mc.screen == null && out < 0) {
            out = age;
            var fall = LandfallClient.faller(mc.player.getId());
            height = fall == null ? -1 : mc.player.getY() - fall.aim().y;
            PreviewQuiet.check("DRIFT_LOADING", loading == LOADING.length && LoadingFall.frames() > 20 && LoadingFall.drawn() >= .97F,
                    "they lay in the sky, seeing nothing clearly, until the land was there (" + LoadingFall.frames() + " frames, " + Math.round(LoadingFall.drawn() * 100) + "% of it)");
            PreviewQuiet.check("DRIFT_EYES", woke == EYES.length, "they fell in their own eyes first (" + woke + " photographs of " + EYES.length + ")");
            PreviewQuiet.check("DRIFT_HEIGHT", Math.abs(height - NewWorldGeometry.FALL_FROM) < 25, "the camera leaves them as high as the fall always began (" + Math.round(height) + " blocks)");
        }
        if (out >= 0) for (int at : new int[]{1, 6, 14, 26, 44, 58}) if (age - out == at && LandfallClient.falling()) capture = String.format(Locale.ROOT, "3-fall-%03d.png", at);
        if (out >= 0 && struck < 0 && !LandfallClient.falling()) {
            struck = age;
            PreviewQuiet.report("DRIFT_FALL " + (struck - out) / 20F + " s from the switch to the strike");
        }
        if (struck >= 0 && age - struck == 5) capture = "4-strike.png";
        if (struck >= 0 && age - struck == 22) capture = "4-the-crater.png";
        if (struck >= 0 && age - struck == 28) {
            PreviewQuiet.check("DRIFT_LANDED", mc.player.isAlive() && NewWorld.is(mc.level), "and they came down in the new world, alive");
            server(p -> {
                int ash = 0, left = 0;
                for (int i = 0; i < 36; i++) { var s = p.getInventory().getItem(i); if (s.is(com.jayptucker.heroesevolved.registry.ModItems.ASH.get())) ash++; else if (!s.isEmpty()) left++; }
                int worn = 0, sound = 0;
                for (ItemStack on : p.getArmorSlots()) if (!on.isEmpty()) { worn++; if (on.getMaxDamage() - on.getDamageValue() > on.getMaxDamage() * .06) sound++; }
                PreviewQuiet.check("DRIFT_BURNT", ash == 0 && left == 25 && worn == 2 && sound == 0, "of 24 stacks " + ash + " are ash, " + left + " left with the sword; " + worn + " of 4 pieces of armor still on, " + sound + " of them sound");
            });
        }
        // A whole sun over all of it: the hole put them down a little before it was struck.
        if (LandfallClient.on() && LandfallClient.falling() && com.jayptucker.heroesevolved.client.FlareClient.scarred()) sunSeen = true;
        if (struck >= 0 && age == struck) PreviewQuiet.check("DRIFT_FALL_SUN", !sunSeen, "the sun is whole all the way down");
        // The volume's title, from above.
        float title = com.jayptucker.heroesevolved.client.newworld.VolumeTitle.t(0);
        for (int at : new int[]{15, 40, 70, 100, 130, 160, 200, 235, 259, 300, 350, 390, 425, 490}) if (title == at) capture = String.format(Locale.ROOT, "4b-title-%03d.png", at);
        if (title == 259) PreviewQuiet.check("DRIFT_TITLE", LandfallClient.on() && mc.player.getForcedPose() == net.minecraft.world.entity.Pose.SLEEPING, "the volume's title, over them lying in their crater");
        // Coming round, and then on their feet: the sun is whole.
        int awake = struck < 0 ? -1 : age - struck - NewWorldGeometry.AFTER - com.jayptucker.heroesevolved.newworld.VolumeGeometry.TITLE - com.jayptucker.heroesevolved.newworld.ThroneGeometry.LENGTH;
        for (int at : new int[]{60, 100, 130, 160}) if (awake == at) capture = String.format(Locale.ROOT, "4c-awake-%03d.png", at);
        if (struck >= 0 && age - struck >= up && age - struck < up + 12) {
            var sun = com.jayptucker.heroesevolved.render.FlareSkyRenderer.sunAt(mc.level.getDayTime());
            mc.player.setYRot((float) Math.toDegrees(Math.atan2(-sun.x, sun.z)));
            mc.player.setXRot((float) -Math.toDegrees(Math.asin(sun.y)) + 12);
        }
        if (struck >= 0 && age - struck == up + 10) {
            capture = "4d-the-sun-after.png";
            float shown = com.jayptucker.heroesevolved.client.FlareClient.shown(0);
            PreviewQuiet.check("DRIFT_AWAKE_SUN", shown < 0 && !com.jayptucker.heroesevolved.client.FlareClient.counting() && !com.jayptucker.heroesevolved.client.FlareWatchClient.active(),
                    "on their feet, the sun is whole (" + shown + ") and no countdown is on");
        }
        // The blade's pieces and the blood, in every one of these scenes and gone once they are up (endgame/BladeWounds).
        boolean filmed = t >= 0 || LandfallClient.on();
        if (filmed && struck < 0 || struck >= 0 && age - struck < up - 10) {
            seen++;
            if (com.jayptucker.heroesevolved.client.hole.LastCutClient.wounded(mc.player, 0) < 0) whole++;
        }
        if (struck >= 0 && age - struck == up - 10) PreviewQuiet.check("DRIFT_WOUNDED", seen > 1000 && whole == 0,
                "the blade's pieces are in them from space until they come round (" + seen + " ticks, missing in " + whole + ")");
        if (struck >= 0 && age - struck == up + 48) PreviewQuiet.check("DRIFT_HEALED", com.jayptucker.heroesevolved.client.hole.LastCutClient.wounded(mc.player, 0) < 0, "and gone once they are up");
        if (struck >= 0 && age - struck == up + 48) PreviewQuiet.check("DRIFT_HEARTS", mc.player.getMaxHealth() == 16 && com.jayptucker.heroesevolved.worldwalking.SteelHearts.in(mc.player),
                "eight hearts, and two of steel for good (" + mc.player.getMaxHealth() + ")");
        // What is left in the pack.
        if (struck >= 0 && age - struck == up + 14) mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        if (struck >= 0 && age - struck == up + 24) capture = "5-the-pack.png";
        if (struck >= 0 && age - struck == up + 52) PreviewQuiet.quit();
        // Longer than the whole run to the pack, titles and all (about 2,050 ticks).
        if (age > 2600) { PreviewQuiet.report("DRIFT FAIL it never got to the ground (drift " + t + ", eyes " + e + ")"); PreviewQuiet.quit(); }
    }

    /** How much of the land round where they fall the server has made, and this client has been given and has drawn. */
    private static void land(Minecraft mc, int e) {
        int cx = mc.player.chunkPosition().x, cz = mc.player.chunkPosition().z, here = 0;
        for (int x = -10; x <= 10; x++) for (int z = -10; z <= 10; z++) if (mc.level.getChunkSource().hasChunk(cx + x, cz + z)) here++;
        int given = here;
        String drawn = mc.levelRenderer.getSectionStatistics();
        server(p -> {
            int made = 0;
            for (int x = -10; x <= 10; x++) for (int z = -10; z <= 10; z++) if (p.serverLevel().getChunkSource().getChunkNow(cx + x, cz + z) != null) made++;
            PreviewQuiet.report("DRIFT_LAND at " + e + ": of 441 chunks " + made + " made, " + given + " given; " + drawn);
        });
    }

    @SubscribeEvent
    public static void frame(RenderFrameEvent.Post event) {
        if (frame != null) { shoot(frame); frame = null; }
        if (capture != null) { shoot(capture); capture = null; }
    }

    private static void shoot(String name) {
        var mc = Minecraft.getInstance();
        try (var shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var f = mc.gameDirectory.toPath().resolve("screenshots").resolve(name);
            Files.createDirectories(f.getParent());
            shot.writeToFile(f);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}

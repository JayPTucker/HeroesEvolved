package com.jayptucker.heroesevolved.cutscene;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.EndData;
import com.jayptucker.heroesevolved.endgame.hole.HoleData;
import com.jayptucker.heroesevolved.network.ClientScreenTintState;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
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
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Every cutscene played by hand from the console's "Cutscenes" row (cutscene/Cutscenes), one after another, for a player in
 * full iron with a pack of things: each is photographed as it plays, and after each they must be back where they stood
 * with everything they had, and nothing of it left in the world's saves. {@code -Pscenes=lastday,butterfly,...} plays only
 * those; {@code -Pstop=<ticks>} stops each by hand that far in. Run:
 * {@code ./gradlew runClient --init-script tools/cutscene-preview.init.gradle}; photographs in
 * {@code build/cutscene-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class CutscenePreview {
    /** Ticks between photographs of a scene (only from FROM to TO), and how long one may take before it is called stuck. */
    private static final int EVERY = Integer.getInteger("heroes.preview.every", 60), STUCK = 20 * 200,
            FROM = Integer.getInteger("heroes.preview.from", 0), TO = Integer.getInteger("heroes.preview.to", 1_000_000);

    private static List<Cutscene> scenes;
    private static boolean started;
    private static int startup, age, at = -1, since, shots, stop;
    /** What the server last said: ticks into the scene, or -1; and whether it is showing one at all. */
    private static volatile int ticks = -1;
    private static volatile boolean showing, asked;
    private static Vec3 home;
    private static String capture, pack;
    /** Ticks this client really drew the scene's own film: the server playing one that nobody sees is no showing. */
    private static int filmed;

    /** Whether the film of {@code c} is on this client's screen. */
    private static boolean filming(Cutscene c) {
        return switch (c) {
            case LAST_DAY -> com.jayptucker.heroesevolved.client.effects.intro.LastDayCinematic.playing();
            case WAKE, BUTTERFLY, THEFT -> com.jayptucker.heroesevolved.client.effects.intro.MomentFilm.playing();
            case DEATH -> com.jayptucker.heroesevolved.client.hole.LastCutFilm.playing();
            case SPACE -> com.jayptucker.heroesevolved.client.hole.DriftFilm.playing();
            case FALL -> com.jayptucker.heroesevolved.client.newworld.LandfallClient.on();
            case PLUNGE, GREETING -> com.jayptucker.heroesevolved.client.hole.PlungeFilm.playing();
            case VOLUME -> com.jayptucker.heroesevolved.client.newworld.VolumeTitle.on();
        };
    }

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> PreviewQuiet.guard("cutscene", () -> task.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id))));
    }

    private static List<Cutscene> chosen() {
        String only = System.getProperty("heroes.preview.scenes", "");
        return only.isBlank() ? List.of(Cutscene.values()) : java.util.Arrays.stream(only.split(",")).map(Cutscene::find).toList();
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.cutscene")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            scenes = chosen();
            stop = Integer.getInteger("heroes.preview.stop", 0);
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(10);
            mc.options.fov().set(70);
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(0D);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Cutscenes-" + System.currentTimeMillis(),
                    new LevelSettings("Cutscene Preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(73, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++;
        if (at < 0 && age % 20 == 0) { ClientScreenTintState.clear(); mc.getToasts().clear(); }
        if (age == 104) server(PrologueService::skip);
        if (age == 120) server(p -> {
            CryoChamberService.release(p);
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.TIME_MANIPULATION_ID));
            var world = p.getServer().overworld();
            p.teleportTo(world, 200.5, -60, 200.5, 30, 5);
            p.getInventory().clearContent();
            p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
            p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
            var things = List.of(Items.DIAMOND_PICKAXE, Items.BREAD, Items.TORCH, Items.OAK_LOG, Items.IRON_INGOT, Items.COOKED_BEEF, Items.ARROW, Items.BOW, Items.COBBLESTONE, Items.WATER_BUCKET);
            for (int i = 0; i < things.size(); i++) p.getInventory().setItem(i, new ItemStack(things.get(i), things.get(i).getDefaultMaxStackSize() > 1 ? 16 : 1));
        });
        // (They wake in the bunker first: nothing is shown to anyone still in that scene.)
        if (age == 300) next(mc);
        if (at < 0) return;
        if (age % 2 == 0) server(p -> { ticks = Cutscenes.ticks(p); showing = Cutscenes.showing(p); });
        since++;
        Cutscene now = scenes.get(at);
        if (filming(now)) filmed++;
        if (ticks >= 0 && ticks / EVERY >= shots) {
            if (ticks >= FROM && ticks <= TO) capture = String.format(Locale.ROOT, "%d-%s-%04d.png", at + 1, now.id, ticks);
            shots = ticks / EVERY + 1;
        }
        if (stop > 0 && ticks >= stop && !asked) {
            asked = true;
            server(p -> PreviewQuiet.report("CUTSCENE_STOP " + AdminEvents.cancel(p.getServer(), p, AdminEvents.SHOW)));
        }
        if (since > STUCK) { PreviewQuiet.report("CUTSCENE FAIL " + now.id + " never ended (" + ticks + " ticks in)"); PreviewQuiet.quit(); return; }
        if (since > 40 && !showing && ticks < 0) {
            int done = since;
            int film = filmed;
            boolean plays = shots > 0 && film > 40;
            server(p -> {
                boolean back = home != null && p.level() == p.getServer().overworld() && p.position().distanceTo(home) < 1.5;
                PreviewQuiet.check("CUTSCENE_" + now.id.toUpperCase(Locale.ROOT), plays && back && packed(p).equals(pack),
                        "it played (" + shots + " photographs, its film on screen for " + film / 20 + " s, " + done / 20 + " s with the dark), and they are back at " + p.position() + " in "
                                + p.level().dimension().location() + (packed(p).equals(pack) ? " with everything they had" : " but their pack changed: " + packed(p)));
                var server = p.getServer();
                PreviewQuiet.check("CUTSCENE_" + now.id.toUpperCase(Locale.ROOT) + "_NOTHING", !HoleData.get(server).open() && NewWorldData.get(server).crossed(p.getUUID()) == null
                                && !EndData.get(server).completed && !com.jayptucker.heroesevolved.time.wayback.WayBackData.get(server).travelled(),
                        "and nothing of it is in the world's saves");
            });
            capture = String.format(Locale.ROOT, "%d-%s-home.png", at + 1, now.id);
            at = -2 - at;
            since = 0;
        }
    }

    /** Between scenes: at home a moment, then the next, or done. */
    @SubscribeEvent
    public static void between(ClientTickEvent.Post event) {
        if (at > -2 || ++since < 40) return;
        at = -2 - at;
        if (at + 1 >= scenes.size()) { PreviewQuiet.quit(); at = -1; age = 1_000_000; return; }
        next(Minecraft.getInstance());
    }

    private static void next(Minecraft mc) {
        at++;
        since = shots = filmed = 0;
        ticks = -1;
        showing = asked = false;
        int button = scenes.get(at).ordinal();
        server(p -> {
            home = p.position();
            pack = packed(p);
            PreviewQuiet.report("CUTSCENE_PLAY " + AdminEvents.start(p.getServer(), p, AdminEvents.SHOW, button));
            showing = Cutscenes.showing(p);
        });
    }

    private static String packed(ServerPlayer p) {
        var out = new StringBuilder();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) out.append(p.getInventory().getItem(i)).append(' ');
        return out.toString();
    }

    @SubscribeEvent
    public static void frame(RenderFrameEvent.Post event) {
        if (capture == null) return;
        var mc = Minecraft.getInstance();
        try (var shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var f = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
            Files.createDirectories(f.getParent());
            shot.writeToFile(f);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        capture = null;
    }
}

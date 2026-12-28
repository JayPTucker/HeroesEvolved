package com.jayptucker.heroesevolved.cutscene;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.ChapterFilm;
import com.jayptucker.heroesevolved.cutscene.ChapterTitles.Chapter;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.time.wayback.WayBack;
import com.jayptucker.heroesevolved.time.wayback.WayBackPast;
import com.jayptucker.heroesevolved.uitest.FilmRoll;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import com.jayptucker.heroesevolved.wither.WitherArena;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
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
import java.util.Locale;
import java.util.function.Consumer;

/**
 * The first volume's chapter titles as a player meets them (the console's showings are {@link CutscenePreview}'s): into
 * Claire's fight through a real breach, the whole title and the fight after it, and then a real trip into the stopped second,
 * its title skipped halfway with Sneak held. Run:
 * {@code ./gradlew runClient --init-script tools/chapter-title-preview.init.gradle}; photographs in
 * {@code build/chapter-title-preview/screenshots/}. {@code -Pfilm=true}: Chapter Four's alone, filmed, or played for its sound
 * ({@link FilmRoll}: {@code -Plive -Psound -Pwave}), up to a few seconds of the Wither's own score.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class ChapterTitlePreview {
    private static final Vec3 HOME = new Vec3(200.5, -60, 200.5);
    private static final int EVERY = Integer.getInteger("heroes.preview.every", 60), SKIP = 150;

    private static final boolean FILM = Boolean.getBoolean("heroes.preview.film");

    private static boolean started;
    private static int startup, age, part, since, shots, after;
    private static String capture;
    private static volatile int past = -1;
    private static volatile boolean seen, speaking;
    /** Whether the user's own track played under Chapter Three's title whenever it was looked for. */
    private static boolean covered, own = true;

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> PreviewQuiet.guard("chapter-title", () -> task.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id))));
    }

    private static void check(boolean ok, String what) { PreviewQuiet.check("CHAPTER_TITLE", ok, what); }

    private static void next() { part++; since = shots = after = 0; seen = covered = false; }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.chaptertitle")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(10);
            mc.options.fov().set(70);
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(FILM && FilmRoll.LIVE ? 1D : 0D);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("ChapterTitles-" + System.currentTimeMillis(),
                    new LevelSettings("Chapter Titles", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(73, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++;
        if (age == 104) server(PrologueService::skip);
        if (age == 120) server(p -> {
            CryoChamberService.release(p);
            p.removeAllEffects();
            var time = ModAbilities.TIME_MANIPULATION_ID;
            p.setData(ModDataAttachments.TIME_INTRO_SEEN, true);
            p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(time));
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(time).unlock(time));
            PlayerProgressionService.setPowerLevel(p, 15);
            p.teleportTo(p.getServer().overworld(), HOME.x, HOME.y, HOME.z, 30, 5);
            p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HIRO_SWORD.get()));
        });
        if (FILM && age == 280) server(p -> FilmRoll.level(p.getServer()));
        if (FILM && age == 290) FilmRoll.clock();
        if (age == 300) {
            next();
            server(p -> {
                ClaireStory.cageNow(p.getServer());
                WitherArena.openForSignal(p.serverLevel(), HOME.add(0, 0, 8), 180);
                WitherArena.tick(p.getServer());
                check(WitherArena.enter(p), "they walk into Claire's fight");
            });
        }
        if (part == 0) return;
        since++;
        if (since > 20 * 120) { check(false, "part " + part + " never ended"); PreviewQuiet.quit(); part = 0; return; }
        float t = ChapterFilm.t(0);
        String name = part == 1 ? "four" : "three";
        if (FILM) { film(t); return; }
        Chapter chapter = part == 1 ? Chapter.FOUR : Chapter.THREE;
        if (t >= 0 && t / EVERY >= shots) { capture = String.format(Locale.ROOT, "%d-%s-%04d.png", part, name, (int) t); shots = (int) t / EVERY + 1; }
        if (since % 4 == 0) server(p -> {
            seen = ChapterTitles.seen(p, chapter);
            past = WayBackPast.ticks();
            var boss = WitherArena.boss();
            speaking = boss != null && boss.speaking();
        });
        // The second one is skipped partway, as a player does it.
        // (A real trip loads a new world: its loading screen once covered the whole title.)
        if (part == 2 && t > 60 && t < SKIP - 5) own &= com.jayptucker.heroesevolved.client.sound.WayBackMusic.playing() == com.jayptucker.heroesevolved.client.sound.WayBackMusic.Part.INTRO;
        if (t > 1 && mc.screen instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen) covered = true;
        if (part == 2 && t >= SKIP && t < SKIP + 60) mc.options.keyShift.setDown(true);
        if (shots == 0 || t >= 0) return;
        mc.options.keyShift.setDown(false);
        if (++after == 30) capture = String.format(Locale.ROOT, "%d-%s-after.png", part, name);
        if (after < 40) return;
        check(!covered, "nothing covers the title of part " + part + " once it has begun");
        if (part == 1) {
            check(seen && speaking, "the title played out, it counts, and the Wither speaks after it");
            server(p -> {
                WitherArena.reset(p.getServer(), false);
                ClaireStory.reset(p.getServer());
            });
            next();
        } else {
            check(seen && past > 0 && shots <= SKIP / EVERY + 2, "the title was skipped with Sneak, it counts, and the moment runs (" + past + ")");
            check(own, "the way back's own track plays under its title");
            part = 0;
            PreviewQuiet.quit();
        }
    }

    /** Chapter Four's title from its first tick (it stands by before that), and what comes after it. */
    private static void film(float t) {
        if (!FilmRoll.rolling() && shots == 0 && ChapterFilm.four() >= 0) { FilmRoll.roll("CHAPTER_FOUR"); FilmRoll.mark("title"); shots = 1; }
        if (shots == 0 || t >= 0) { if (shots == 1 && t >= 340) { capture = "1-four.png"; shots = 2; } return; }
        if (after++ == 0) FilmRoll.mark("after");
        if (after < 120) return;
        check(FilmRoll.seen("title") && FilmRoll.seen("after"), "the title and what comes after it");
        FilmRoll.cut();
        part = 0;
        PreviewQuiet.quit();
    }

    /** The trip, tried until the owner is free to go. */
    @SubscribeEvent
    public static void trip(ClientTickEvent.Post event) {
        if (part != 2 || shots > 0 || since < 60 || since % 40 != 0) return;
        server(p -> {
            if (WayBack.running()) return;
            WayBack.seen(p);
            String refused = WayBack.begin(p, true);
            if (refused != null) PreviewQuiet.report("CHAPTER_TITLE the trip waits: " + refused);
        });
    }

    @SubscribeEvent
    public static void frame(RenderFrameEvent.Post event) {
        if (FILM && Boolean.getBoolean("heroes.preview.chaptertitle")) FilmRoll.frame();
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

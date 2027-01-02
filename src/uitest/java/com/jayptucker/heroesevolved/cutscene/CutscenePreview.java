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
 * those; {@code -Pstop=<ticks>} stops each by hand that far in. A chapter's title ({@code chapterthree}, {@code chapterfour})
 * may say how many stand in it: {@code chapterfour*4} puts three others beside you, and films it past all four. Run:
 * {@code ./gradlew runClient --init-script tools/cutscene-preview.init.gradle}; photographs in
 * {@code build/cutscene-preview/screenshots/}. {@code -Pframes=<n>} also photographs every {@code n}th tick of each film by
 * this client's own clock, into {@code frames/<scene>/} there: a strip of it, or a clip at 20 a second with {@code n} 1 (a slow
 * computer needs {@code heroes.preview.tickrate} too, or it skips some).
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class CutscenePreview {
    /** Ticks between photographs of a scene (only from FROM to TO), and how long one may take before it is called stuck. */
    private static final int EVERY = Integer.getInteger("heroes.preview.every", 60), STUCK = 20 * 360,
            FRAMES = Integer.getInteger("heroes.preview.frames", 0), FROM = Integer.getInteger("heroes.preview.from", 0), TO = Integer.getInteger("heroes.preview.to", 1_000_000);

    private static List<Cutscene> scenes;
    /** How many stand in each. */
    private static List<Integer> people;
    private static boolean started;
    private static int startup, age, at = -1, since, shots, stop;
    /** What the server last said: ticks into the scene, or -1; and whether it is showing one at all. */
    private static volatile int ticks = -1;
    private static volatile boolean showing, asked, awake, taken;
    /** Ticks until it is asked for again, if its place was still being built. */
    private static volatile int wait;
    private static boolean fresh;
    /** Whether any of them is played in the new world, which is then made first and gone to once. */
    private static boolean begun, there;
    private static boolean crowded;
    private static Vec3 home;
    private static net.minecraft.world.level.Level homeLand;
    private static String capture, frame, pack;
    /** Ticks this client really drew the scene's own film: the server playing one that nobody sees is no showing. */
    private static int filmed;

    /** Whether the film of {@code c} is on this client's screen. */
    static boolean filming(Cutscene c) {
        return switch (c) {
            case LAST_DAY -> com.jayptucker.heroesevolved.client.effects.intro.LastDayCinematic.playing();
            case WAKE, BUTTERFLY, THEFT -> com.jayptucker.heroesevolved.client.effects.intro.MomentFilm.playing();
            case DEATH, UNDONE -> com.jayptucker.heroesevolved.client.hole.LastCutFilm.playing();
            case CAST_OFF -> com.jayptucker.heroesevolved.client.hole.CastOffFilm.playing();
            case REVEAL -> com.jayptucker.heroesevolved.client.hole.RevealFilm.t(0) >= 0;
            case SPACE -> com.jayptucker.heroesevolved.client.hole.DriftFilm.playing();
            case LOADING -> com.jayptucker.heroesevolved.client.newworld.LandfallClient.eyes(0) >= 0;
            case FALL -> com.jayptucker.heroesevolved.client.newworld.LandfallClient.on();
            case PLUNGE, GREETING -> com.jayptucker.heroesevolved.client.hole.PlungeFilm.playing();
            case VOLUME -> com.jayptucker.heroesevolved.client.newworld.VolumeTitle.on();
            case THRONE -> com.jayptucker.heroesevolved.client.newworld.ThroneFilm.playing();
            case FELT -> com.jayptucker.heroesevolved.client.newworld.FeltFilm.playing();
            case REUNION -> com.jayptucker.heroesevolved.client.reborn.ReunionFilm.playing();
            case SUPPER -> com.jayptucker.heroesevolved.client.reborn.SupperFilm.playing();
            case NIGHT, SIX -> com.jayptucker.heroesevolved.client.reborn.NightFilm.playing();
            case MORNING -> com.jayptucker.heroesevolved.client.reborn.MorningFilm.playing();
            case NINE_FIFTEEN -> com.jayptucker.heroesevolved.client.reborn.NineFifteenFilm.playing();
            case COUNTED -> com.jayptucker.heroesevolved.client.reborn.CountedFilm.playing();
            case KITE, GOES -> com.jayptucker.heroesevolved.client.reborn.KiteFilm.playing();
            case PULLS, CLIMBS, HOLDS -> com.jayptucker.heroesevolved.client.reborn.LastNightFilm.playing();
            case MENDS -> com.jayptucker.heroesevolved.client.reborn.MendFilm.playing();
            case STEEL -> com.jayptucker.heroesevolved.client.reborn.SteelFilm.playing();
            case GIRDERS -> com.jayptucker.heroesevolved.client.reborn.GirdersFilm.playing();
            case LEAVING -> com.jayptucker.heroesevolved.client.reborn.LeavingFilm.playing();
            case TRACKER -> com.jayptucker.heroesevolved.client.reborn.BeamFilm.playing();
            case GLASS -> com.jayptucker.heroesevolved.client.reborn.ColdFilm.playing();
            case HALL -> com.jayptucker.heroesevolved.client.reborn.HallFilm.playing();
            case DOOR -> com.jayptucker.heroesevolved.client.reborn.DoorFilm.playing();
            case CHAPTER_THREE, CHAPTER_FOUR -> com.jayptucker.heroesevolved.client.effects.ChapterFilm.playing();
        };
    }

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> PreviewQuiet.guard("cutscene", () -> task.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id))));
    }

    private static List<Cutscene> chosen() {
        String only = System.getProperty("heroes.preview.scenes", "");
        List<Cutscene> all = only.isBlank() ? List.of(Cutscene.values()) : java.util.Arrays.stream(only.split(",")).map(s -> Cutscene.find(s.split("\\*")[0])).toList();
        people = only.isBlank() ? all.stream().map(c -> 1).toList()
                : java.util.Arrays.stream(only.split(",")).map(s -> s.contains("*") ? Integer.parseInt(s.split("\\*")[1]) : 1).toList();
        return all;
    }

    /** The others of a party of {@code count}, standing in {@code c}'s title with {@code p}, and the title filmed past them all. */
    static void crowd(ServerPlayer p, Cutscene c, int count) {
        var chapter = c == Cutscene.CHAPTER_THREE ? ChapterTitles.Chapter.THREE : ChapterTitles.Chapter.FOUR;
        var kit = List.of(Items.DIAMOND_CHESTPLATE, Items.LEATHER_CHESTPLATE, Items.GOLDEN_CHESTPLATE, Items.CHAINMAIL_CHESTPLATE);
        for (int i = 1; i < count; i++) {
            Vec3 at = chapter == ChapterTitles.Chapter.THREE ? com.jayptucker.heroesevolved.time.wayback.WayBackMoment.landing(i) : com.jayptucker.heroesevolved.wither.ChapterFourGeometry.stands(i);
            var other = com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink.other(p.serverLevel(), new Vec3(at.x, p.getY(), at.z), p.getYRot(), new String[]{"Ando", "Monica", "Micah"}[(i - 1) % 3], ModAbilities.TIME_MANIPULATION_ID);
            other.setOnGround(true);
            other.setItemSlot(EquipmentSlot.CHEST, new ItemStack(kit.get(i % kit.size())));
        }
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new com.jayptucker.heroesevolved.network.ChapterTitlePayload(chapter.ordinal(), p.level().getGameTime() - ChapterTitles.ticks(chapter), count));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.cutscene")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            scenes = chosen();
            there = scenes.stream().anyMatch(FilmPerf::there);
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
                    // (Volume Two's own are played in its first town, its dungeons and Noonday, which want a world with buildings in it.)
                    new WorldOptions(Long.getLong("heroes.preview.seed", there ? 20261222L : 73), there, false),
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
        // (They wake in the bunker first, which takes a slow computer longer: nothing is shown to anyone still in that scene.)
        if (age >= 300 && there && !FilmPerf.landed) {
            if (age % 20 == 0) server(p -> FilmPerf.land(p, scenes));
            if (age > 12_000) { PreviewQuiet.report("CUTSCENE FAIL the new world was never ready"); PreviewQuiet.quit(); age = -1_000_000; }
            return;
        }
        if (age >= 300 && !begun && age % 10 == 0) server(p -> awake = !com.jayptucker.heroesevolved.story.bunker.BunkerService.isAwakening(p));
        if (awake && !begun) { begun = true; next(mc); }
        if (at < 0) return;
        if (age % 2 == 0) server(p -> { ticks = Cutscenes.ticks(p); showing = Cutscenes.showing(p) || com.jayptucker.heroesevolved.newworld.LandFirst.waiting(p); });
        // (The server has yet to take it up: it may be making land, or Odessa.)
        if (!taken) { if (wait > 0 && --wait == 0) play(); if (++since > STUCK) { PreviewQuiet.report("CUTSCENE FAIL the server never took up " + scenes.get(at).id); PreviewQuiet.quit(); } return; }
        if (since > 0 && fresh) { fresh = false; since = 0; }
        since++;
        Cutscene now = scenes.get(at);
        if (filming(now) && ++filmed > 0 && FRAMES > 0 && filmed % FRAMES == 0) frame = String.format(Locale.ROOT, "frames/%s/%05d.png", now.id, filmed);
        if (ticks >= 0 && people.get(at) > 1 && !crowded) { crowded = true; int count = people.get(at); server(p -> crowd(p, now, count)); }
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
                boolean back = home != null && p.level() == homeLand && p.position().distanceTo(home) < 1.5;
                PreviewQuiet.check("CUTSCENE_" + now.id.toUpperCase(Locale.ROOT), plays && back && packed(p).equals(pack),
                        "it played (" + shots + " photographs, its film on screen for " + film / 20 + " s, " + done / 20 + " s with the dark), and they are back at " + p.position() + " in "
                                + p.level().dimension().location() + (packed(p).equals(pack) ? " with everything they had" : " but their pack changed: " + packed(p)));
                var server = p.getServer();
                PreviewQuiet.check("CUTSCENE_" + now.id.toUpperCase(Locale.ROOT) + "_NOTHING", !HoleData.get(server).open() && (there || NewWorldData.get(server).crossed(p.getUUID()) == null)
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
        showing = asked = crowded = false;
        server(p -> com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink.alone());
        taken = false;
        fresh = true;
        play();
    }

    private static void play() {
        int button = scenes.get(at).ordinal();
        server(p -> {
            home = p.position();
            homeLand = p.level();
            pack = packed(p);
            String said = AdminEvents.start(p.getServer(), p, AdminEvents.SHOW, button);
            PreviewQuiet.report("CUTSCENE_PLAY " + said);
            showing = Cutscenes.showing(p) || com.jayptucker.heroesevolved.newworld.LandFirst.waiting(p);
            if (said.contains("still being built")) wait = 60; else taken = true;
        });
    }

    private static String packed(ServerPlayer p) {
        var out = new StringBuilder();
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) out.append(p.getInventory().getItem(i)).append(' ');
        return out.toString();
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

package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.DazeView;
import com.jayptucker.heroesevolved.client.hole.DriftFilm;
import com.jayptucker.heroesevolved.client.hole.HeldClient;
import com.jayptucker.heroesevolved.client.hole.LastCutClient;
import com.jayptucker.heroesevolved.client.newworld.LandfallClient;
import com.jayptucker.heroesevolved.client.newworld.LoadingFall;
import com.jayptucker.heroesevolved.client.newworld.ThroneFilm;
import com.jayptucker.heroesevolved.client.newworld.VolumeTitle;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.hole.BlackHole;
import com.jayptucker.heroesevolved.mixin.EndFightAccess;
import com.jayptucker.heroesevolved.network.ClientScreenTintState;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.claire.ClaireHome;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.story.companion.PeterHome;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.time.TimeCrack;
import com.jayptucker.heroesevolved.uitest.FilmRoll;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * The whole way from the End into the new world, filmed in one go as a player sees it: Sylar's last line, the black hole
 * taking everyone, the island going in, adrift in space, the loading fall, the fall, the strike, the volume's title, the
 * First hearing of it, coming round, and on their feet. Nothing is staged after the first jump: every scene follows the one
 * before by itself, through the films' own lenses, with the screen as a player has it.
 *
 * <p>How a slow computer films it without missing a tick, and the second run for its sound: {@link FilmRoll}.
 *
 * <p>Run: {@code ./gradlew runClient --init-script tools/arrival-film.init.gradle [-Psize=1280x720] [-Pfps=30]}. The frames are
 * {@code build/arrival-film/film/00001.jpg} on, and {@code marks.txt} there says at which frame each scene began.
 * {@code -Pwhole=true} begins at the blow that brings Sylar down instead of his last line (what {@link EndingFilm} films), with three
 * others beside them ({@code -Pfriends=}): the whole ending, about six and a half minutes of film.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class ArrivalFilm {
    /** How long it goes on once they are on their feet, in seconds. */
    private static final int STANDING = 9;
    /** Given up on after this many seconds of film. */
    private static final int LONGEST = Boolean.getBoolean("heroes.preview.whole") ? 720 : 420;
    /** From the blow that brings him down, and with how many others. */
    private static final boolean WHOLE = Boolean.getBoolean("heroes.preview.whole");
    private static final int FRIENDS = Integer.getInteger("heroes.preview.friends", WHOLE ? 3 : 0);

    private static boolean started, jumped, done;
    private static int startup, age, up = -1;

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> PreviewQuiet.guard("arrival", () -> task.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id))));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.arrival")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(Integer.getInteger("heroes.preview.view", 12));
            mc.options.guiScale().set(0);
            mc.options.fov().set(70);
            mc.resizeDisplay();
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(FilmRoll.LIVE ? 1D : 0D);
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MUSIC).set("false".equals(System.getProperty("heroes.preview.music")) ? 0D : 1D);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Arrival-" + System.currentTimeMillis(),
                    new LevelSettings("Arrival Film", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(Long.getLong("heroes.preview.seed", 73), true, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null || done) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++;
        mc.getToasts().clear();
        if (!FilmRoll.rolling() && age % 20 == 0) ClientScreenTintState.clear();
        if (age == 104) server(PrologueService::skip);
        if (age == 110) server(ArrivalFilm::stage);
        if (age == 160 && FRIENDS > 0) server(p -> EndingFilm.friends(p, FRIENDS));
        if (age == 196 && FRIENDS > 0) server(p -> EndingFilm.dressed());
        if (age == 170) server(p -> PreviewQuiet.report("ARRIVAL_CAST " + PeterHome.summon(p) + " " + ClaireHome.summon(p)));
        // The server has fallen behind making the world, and would race through what follows to make it up: it is let off that first.
        if (age == 190) server(p -> FilmRoll.level(p.getServer()));
        if (age == 200) FilmRoll.clock();
        if (age == 230) server(p -> PreviewQuiet.report("ARRIVAL_CUT " + EndBattle.operatorStart(p, 8)));
        var cut = LastCutClient.cut();
        if (age > 230 && !jumped) {
            if (WHOLE && cut != null) jumped = true;
            else if (cut != null && LastCutClient.t(0) >= 12) {
                jumped = true;
                server(p -> PreviewQuiet.report("ARRIVAL_LAST_LINE " + EndBattle.operatorStart(p, 9)));
            } else if (age > 2400) { PreviewQuiet.report("ARRIVAL FAIL the last cut never began"); PreviewQuiet.quit(); done = true; }
        }
        // Rolling from his last line, or from the first of it.
        if (jumped && !FilmRoll.rolling() && cut != null && (WHOLE || LastCutClient.t(0) >= cut.after())) {
            mc.gui.getChat().clearMessages(true);
            mc.options.hideGui = false;
            FilmRoll.roll("ARRIVAL");
        }
        if (FilmRoll.rolling()) mark(now(mc, cut));
    }

    /** Which scene is on this player's screen. */
    private static String now(Minecraft mc, com.jayptucker.heroesevolved.network.LastCutPayload cut) {
        if (DriftFilm.playing()) return "space";
        if (ThroneFilm.playing()) return "throne";
        if (VolumeTitle.on()) return "title";
        if (DazeView.active()) return "waking";
        if (LandfallClient.on()) return LoadingFall.on() ? "loading" : LandfallClient.eyes(0) >= 0 ? "eyes" : LandfallClient.falling() ? "falling"
                : LandfallClient.filming() ? "strike" : "up";
        String scene = FilmRoll.scene();
        if (HeldClient.held()) return "inside";
        if (cut != null && !scene.equals("inside") && (scene.isEmpty() || scene.startsWith("hole") || scene.startsWith("last") || scene.equals("undone"))) {
            float t = LastCutClient.t(0);
            if (t < cut.after()) return t < 0 ? "undone" : "last cut";
            return t >= cut.players() ? "hole takes them" : t >= cut.open() ? "hole" : "last line";
        }
        return scene.equals("waking") ? "up" : scene;
    }

    private static void mark(String now) {
        FilmRoll.mark(now);
        if (now.equals("up") && up < 0) up = age;
        if (up >= 0 && age - up >= STANDING * 20 || FilmRoll.seconds() > LONGEST) {
            done = true;
            if (up < 0) PreviewQuiet.report("ARRIVAL FAIL they never got to their feet: still " + FilmRoll.scene());
            for (String must : List.of("hole", "inside", "space", "loading", "falling", "title", "throne", "waking", "up"))
                PreviewQuiet.check("ARRIVAL_" + must.toUpperCase(Locale.ROOT), FilmRoll.seen(must), "they saw it");
            FilmRoll.cut();
            PreviewQuiet.quit();
        }
    }

    @SubscribeEvent
    public static void frame(RenderFrameEvent.Post event) { if (!done && Boolean.getBoolean("heroes.preview.arrival")) FilmRoll.frame(); }

    /** The End with Sylar on his last hit by the middle of the island, and them in front of him in iron, Hiro's sword in hand. */
    static void stage(ServerPlayer p) {
        var server = p.getServer();
        CryoChamberService.release(p);
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.TIME_MANIPULATION_ID));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.TIME_MANIPULATION_ID));
        PlayerProgressionService.setPowerLevel(p, 20);
        com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
        EndBattle.reset(server, false);
        BlackHole.reset(server);
        TimeCrack.mend(server);
        PeterHome.reset(server);
        ClaireStory.reset(server);
        ClaireStory.storyDone(server);
        p.removeAllEffects();
        p.getInventory().clearContent();
        p.getInventory().add(new ItemStack(ModItems.HIRO_SWORD.get()));
        var pack = List.of(Items.DIAMOND_PICKAXE, Items.BREAD, Items.TORCH, Items.GOLDEN_APPLE, Items.ENDER_PEARL, Items.ARROW, Items.BOW, Items.COOKED_BEEF);
        for (int i = 0; i < pack.size(); i++) p.getInventory().setItem(i + 1, new ItemStack(pack.get(i), pack.get(i).getDefaultMaxStackSize() > 1 ? 16 : 1));
        p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
        p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
        var end = server.getLevel(Level.END);
        EndScenery.hold(end);
        p.teleportTo(end, 17, 72, 21, 0, 0);
        var fight = end.getDragonFight();
        var access = (EndFightAccess) fight;
        access.heroes$needsScan(false);
        access.heroes$dragonKilled(false);
        for (Entity e : java.util.stream.StreamSupport.stream(end.getAllEntities().spliterator(), false).toList()) if (e instanceof EnderDragon) e.discard();
        EnderDragon dragon = EntityType.ENDER_DRAGON.create(end);
        dragon.setPos(.5, 89, .5);
        dragon.setDragonFight(fight);
        access.heroes$dragonUUID(dragon.getUUID());
        end.addFreshEntity(dragon);
        var battle = EndBattle.begin(dragon, List.of(p));
        battle.still(true);
        battle.unmasked(new Vec3(0, 64, 0));
        battle.beginSylar();
        battle.holdOff(10000);
        battle.sylar.setPos(.5, battle.seal == null ? 66 : battle.seal.ground(.5, 12), 12);
        p.teleportTo(end, 6, battle.seal == null ? 66 : battle.seal.ground(6, 20), 20, 0, 0);
        p.getAbilities().invulnerable = true;
        p.onUpdateAbilities();
    }
}

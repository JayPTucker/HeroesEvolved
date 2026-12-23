package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.hole.DriftFilm;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.hole.BlackHole;
import com.jayptucker.heroesevolved.endgame.hole.HoleGeometry;
import com.jayptucker.heroesevolved.client.newworld.LandfallClient;
import com.jayptucker.heroesevolved.newworld.Landfall;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.mixin.EndFightAccess;
import com.jayptucker.heroesevolved.network.ClientScreenTintState;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.time.TimeCrack;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.*;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.util.function.Consumer;

/**
 * 2.0 part one in a real client (docs/the-living-seal.md, "The fall" and "His death and the black hole"): the Dragon's
 * fall, the italic laugh in the dialogue box, the change into Sylar, his reveal, then his death's film: the last cut (the
 * player, a Space-Time owner, blinking in and running him through with Hiro's sword, the blade bursting off the hilt and
 * its pieces in them), his last words, the black hole taking him, the inrush tearing things out of the pack and sweeping
 * the player in, the island eaten seen from inside, then adrift in space from the hole, and the crossing: the fall
 * into the new world with their power gone, the strike, coming round, and a piece of the End coming down after them with
 * Aerolite in it (docs/the-new-world.md).
 * Run: {@code ./gradlew runClient --init-script tools/hole-preview.init.gradle}; photographs in
 * {@code build/hole-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class HolePreview {
    private static boolean started;
    private static int startup, age, fell = -1, fight = -1, filmSeen = -1, fallAt = -1, strikeAt = -1;
    private static volatile Vec3 piece;
    /** When the lens first turned to the piece of the End coming down. */
    private static int pieceCamAt = -1;
    private static volatile boolean pieceChecked;
    private static String capture;
    private static final int[] FILM_SHOTS = {40, 114, 145, 160, 180, 206};
    private static final String[] FILM_NAMES = {"11-adrift.png", "12-the-powers-go-by.png", "13-the-sun-struck.png",
            "14-the-sun-erupts.png", "15-dragged-back.png", "16-into-the-rift.png"};
    private static int filmShot;

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> PreviewQuiet.guard("hole", () -> task.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id))));
    }

    private static void camera(Vec3 at, Vec3 look) {
        Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
        TempestCamera.fix(at, look);
    }

    private static void gui(boolean shown) { Minecraft.getInstance().options.hideGui = !shown; }

    /** A camera that keeps beside the falling body: this far off it, re-aimed every frame from where it is drawn. */
    private static Vec3 follow;

    @SubscribeEvent
    public static void follow(RenderFrameEvent.Pre event) {
        var mc = Minecraft.getInstance();
        if (follow == null || mc.player == null) return;
        Vec3 me = mc.player.getPosition(event.getPartialTick().getGameTimeDeltaPartialTick(true));
        TempestCamera.fix(me.add(follow), me.add(0, .9, 0));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.hole")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(10);
            mc.options.guiScale().set(2);
            mc.options.fov().set(70);
            mc.resizeDisplay();
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(0D);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Hole-" + System.currentTimeMillis(),
                    new LevelSettings("Hole Preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(73, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++;
        if (age % 20 == 0) { ClientScreenTintState.clear(); mc.getToasts().clear(); }
        if (age == 104) server(PrologueService::skip);
        if (age == 110) {
            gui(false);
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            server(p -> {
                CryoChamberService.release(p);
                // The story that opens the End (a trip that beat Sylar, Claire freed): without it the End sends a
                // survival player home.
                com.jayptucker.heroesevolved.story.claire.ClaireStory.storyDone(p.getServer());
                EndBattle.reset(p.getServer(), false);
                BlackHole.reset(p.getServer());
                TimeCrack.mend(p.getServer());
                p.removeAllEffects();
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.FLIGHT_ID));
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.FLIGHT_ID));
                PlayerProgressionService.setPowerLevel(p, 20);
                com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
                // Hiro's sword in the pack: the player runs him through with it.
                p.getInventory().add(BLADE.isEmpty() ? new ItemStack(ModItems.HIRO_SWORD.get())
                        : new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.parse(BLADE))));
                p.getAbilities().invulnerable = true;
                p.onUpdateAbilities();
                var l = p.getServer().getLevel(Level.END);
                EndScenery.hold(l);
                p.teleportTo(l, 17, 72, 21, 0, 0);
                var f = l.getDragonFight();
                var a = (EndFightAccess) f;
                a.heroes$needsScan(false);
                a.heroes$dragonKilled(false);
                for (Entity entity : java.util.stream.StreamSupport.stream(l.getAllEntities().spliterator(), false).toList())
                    if (entity instanceof EnderDragon) entity.discard();
                EnderDragon dragon = EntityType.ENDER_DRAGON.create(l);
                dragon.setPos(.5, 89, .5);
                dragon.setDragonFight(f);
                a.heroes$dragonUUID(dragon.getUUID());
                l.addFreshEntity(dragon);
                var e = EndBattle.begin(dragon, java.util.List.of(p));
                e.still(true);
                e.holdOff(10000);
                p.teleportTo(l, 17, e.seal.ground(17, 21), 21, 0, 0);
            });
        }
        // The fall: the Dragon is brought down by the console's Finish Dragon, as a last blow would.
        if (age == 230) {
            fell = age;
            server(p -> PreviewQuiet.report("HOLE_FALL " + EndBattle.operatorStart(p, 4)));
        }
        if (fell >= 0) fall(mc, age - fell);
        if (fight >= 0) death(mc, age - fight);
        film(mc);
    }

    /** The fall, the laugh, the change and the reveal, on the encounter's own clock. */
    private static void fall(Minecraft mc, int t) {
        Vec3 lay = EndClientState.view().active() ? new Vec3(0, 66, 0) : Vec3.ZERO;
        var dragons = mc.level.getEntitiesOfClass(EnderDragon.class, mc.player.getBoundingBox().inflate(160));
        if (!dragons.isEmpty()) lay = dragons.getFirst().position();
        var sylars = mc.level.getEntitiesOfClass(com.jayptucker.heroesevolved.story.sylar.SylarEntity.class, mc.player.getBoundingBox().inflate(160));
        if (sylars.size() > 0) lay = sylars.getFirst().position();
        // His second reveal line, most of it typed.
        int second = EndGeometry.FALL_TICKS + EndGeometry.REVEAL_AT[1];
        if (t == second + 60) gui(true);
        if (t == second + 70) capture = "07-the-reveal.png";
        if (t == second + 74) gui(false);
        // When he stands inside the shell (EndGeometry.SYLAR_AT is the shell's swap, not a constant).
        if (t == EndGeometry.FALL_TICKS + EndGeometry.SYLAR_AT + 6) camera(lay.add(7, 2.5, 5), lay.add(0, 1.4, 0));
        if (t == EndGeometry.FALL_TICKS + EndGeometry.SYLAR_AT + 14) capture = "05-sylar-stands.png";
        switch (t) {
            case 18 -> camera(lay.add(22, 9, 16), lay.add(0, 2, 0));
            case 34 -> capture = "01-the-fall.png";
            case EndGeometry.LAUGH_AT + 16 -> { gui(true); camera(lay.add(16, 6, 12), lay.add(0, 2, 0)); }
            case EndGeometry.LAUGH_AT + 24 -> capture = "02-the-laugh.png";
            case EndGeometry.LAUGH_AT + 26 -> gui(false);
            case EndGeometry.FALL_TICKS + 20 -> camera(lay.add(15, 6, 11), lay.add(0, 2, 0));
            case EndGeometry.FALL_TICKS + 34 -> capture = "03-the-change-begins.png";
            case EndGeometry.FALL_TICKS + 58 -> capture = "04-the-body-folds.png";
            case EndGeometry.FALL_TICKS + 112 -> capture = "06-the-rings-close.png";
            case EndGeometry.FALL_TICKS + EndGeometry.CHANGE_TICKS + 10 -> {
                server(p -> PreviewQuiet.check("HOLE_STAGE", EndBattle.current() != null && EndBattle.current().stage == EndBattle.SYLAR,
                        "the change ends in Sylar's fight"));
                fight = age;
                fell = -1;
            }
            default -> { }
        }
    }

    /**
     * His death as the film plays it (client/hole/LastCutFilm), photographed on its own clock: the player (a Space-Time
     * owner carrying Hiro's sword) blinks in and runs him through, he takes the blade, it glows and bursts off the hilt,
     * they are thrown back with its pieces in them, he cracks and kneels for his last words, opens the hole and is
     * taken; they fight the inrush while it tears things out of their pack, are swept in, and watch the island go in from
     * inside. A few fixed side shots (TempestCamera.fix overrides the film) check the blade and the wounds up close.
     */
    private static void death(Minecraft mc, int t) {
        // The change's photographs fixed the lens: let the film place it.
        if (t == 1) TempestCamera.fix(null, null);
        if (t == 1) server(p -> {
            var e = EndBattle.current();
            e.sylar.setPos(.5, e.seal == null ? 66 : e.seal.ground(.5, 8), 8);
            // A Space-Time owner, so the film shows them blinking in.
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.TIME_MANIPULATION_ID));
            com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
            // Things in the pack for the inrush to tear out.
            p.getInventory().setItem(3, new ItemStack(net.minecraft.world.item.Items.DIAMOND, 12));
            p.getInventory().setItem(4, new ItemStack(net.minecraft.world.item.Items.GOLDEN_APPLE, 4));
            p.getInventory().setItem(5, new ItemStack(net.minecraft.world.item.Items.ENDER_PEARL, 16));
            // Stand off to the side of him, in the open.
            p.teleportTo(p.serverLevel(), 14, EndGeometry.waveHeight(p.serverLevel(), 14, 18, 64), 18, 0, 0);
        });
        if (t == 6) server(p -> PreviewQuiet.report("HOLE_FINISH " + EndBattle.operatorStart(p, 8)));
        if (com.jayptucker.heroesevolved.client.hole.LastCutClient.cut() != null && cutAt < 0) cutAt = age;
        if (cutAt < 0) { if (t > 400) { PreviewQuiet.report("HOLE_CUT FAIL the film never began"); PreviewQuiet.quit(); } return; }
        float f = com.jayptucker.heroesevolved.client.hole.LastCutClient.t(0);
        // Every beat of the film's clock, even one a slow tick skipped.
        int c = (int) f;
        for (int k = lastCut + 1; k <= c; k++) cutBeat(mc, k);
        lastCut = Math.max(lastCut, c);
        inside(mc);
    }

    /**
     * {@code -Ponly=stab}: only the blade in him and the hands on it, up close from four sides, then the game closes just
     * after the burst. {@code -Pblade=minecraft:diamond_sword} runs him through with another sword (without it, Hiro's).
     */
    private static final boolean STAB = "stab".equals(System.getProperty("heroes.preview.hole.only", ""));
    /** {@code -Ponly=hole}: closes once it has them, before the island goes in and the fall. */
    private static final boolean HOLE = "hole".equals(System.getProperty("heroes.preview.hole.only", ""));
    private static final String BLADE = System.getProperty("heroes.preview.hole.blade", "");

    /** From beside him, beyond him, the other side, and over the stabber's shoulder, off the grip: ahead (toward the stabber), across, up. */
    private static final double[][] GRIP_FROM = {{.1, 1.5, .35}, {-1.3, 1.1, .5}, {.1, -1.5, .35}, {1.1, -.75, .95}};

    private static void grip(int c, Vec3 s, Vec3 face, Vec3 side) {
        Vec3 grip = LastCutGeometry.hilt(s, face);
        for (int round = 0; round < 2; round++) for (int i = 0; i < GRIP_FROM.length; i++) {
            int at = (round == 0 ? LastCutGeometry.THRUST + 3 : LastCutGeometry.BLAST - 24) + i * 5;
            double[] from = GRIP_FROM[i];
            if (c == at) TempestCamera.fix(grip.add(face.scale(from[0])).add(side.scale(from[1])).add(0, from[2], 0), grip.add(0, .1, 0));
            if (c == at + 3) capture = (BLADE.isEmpty() ? "grip-" : "grip-" + BLADE.replace(':', '-') + "-") + (round == 0 ? "in-" : "hot-") + i + ".png";
        }
        // And the film's own shots of it, between the two rounds and after them.
        if (c == LastCutGeometry.THRUST + 22 || c == LastCutGeometry.BLAST - 5) TempestCamera.fix(null, null);
        int[] film = {LastCutGeometry.THRUST + 2, LastCutGeometry.GRAB - 4, LastCutGeometry.GRAB + 4, LastCutGeometry.HEAT + 10, LastCutGeometry.BLAST - 2, LastCutGeometry.BLAST + 2};
        for (int i = 0; i < film.length; i++) if (c == film[i]) capture = "grip-film-" + i + ".png";
        if (c == LastCutGeometry.BLAST + 10) PreviewQuiet.quit();
    }

    private static int cutAt = -1, lastCut = -1, sweptAt = -1, heldAt = -1, carried = -1;

    /** One tick of the film's clock. */
    private static void cutBeat(Minecraft mc, int c) {
        var cut = com.jayptucker.heroesevolved.client.hole.LastCutClient.cut();
        Vec3 s = cut == null ? Vec3.ZERO : cut.ground(), face = cut == null ? new Vec3(0, 0, 1) : cut.facing();
        Vec3 side = face.cross(new Vec3(0, 1, 0)).normalize();
        // The scene's own clock: longer when Peter or Claire is there (Claire comes to the End by herself).
        if (cut == null) return;
        if (STAB) { grip(c, s, face, side); return; }
        int words = cut.words(), after = cut.after(), open = cut.open(), inrush = cut.players();
        switch (c) {
            case 6 -> capture = "08-the-last-cut-begins.png";
            case LastCutGeometry.BLINK_IN + 1 -> capture = "09-blinked-in.png";
            case LastCutGeometry.THRUST + 2 -> {
                capture = "09b-run-through.png";
                server(p -> {
                    var e = EndBattle.current();
                    PreviewQuiet.check("HOLE_CUT", e != null && e.cut != null && e.cut.stabber() == p && e.cut.blink,
                            "the Space-Time owner blinks in and runs him through");
                });
            }
            // Fixed side shots: the blade through him, from beside, close.
            case LastCutGeometry.THRUST + 8 -> TempestCamera.fix(s.add(face.scale(.6)).add(side.scale(2.6)).add(0, 1.3, 0), s.add(face.scale(.45)).add(0, 1.15, 0));
            case LastCutGeometry.THRUST + 10 -> capture = "09c-side-the-blade-through-him.png";
            case LastCutGeometry.THRUST + 11 -> TempestCamera.fix(null, null);
            case LastCutGeometry.GRAB + 4 -> capture = "09d-he-takes-the-blade.png";
            case LastCutGeometry.BLAST - 8 -> capture = "09e-it-glows-red.png";
            case LastCutGeometry.BLAST - 2 -> TempestCamera.fix(s.add(face.scale(.6)).add(side.scale(-2.4)).add(0, 1.2, 0), s.add(face.scale(.4)).add(0, 1.1, 0));
            case LastCutGeometry.BLAST - 1 -> capture = "09f-side-white-hot.png";
            case LastCutGeometry.BLAST -> TempestCamera.fix(null, null);
            case LastCutGeometry.BLAST + 7 -> capture = "09g-it-bursts.png";
            case LastCutGeometry.BLAST + 32 -> capture = "09h-thrown-back.png";
            case LastCutGeometry.BLAST + 36 -> server(p -> {
                PreviewQuiet.check("HOLE_SWORD", p.getInventory().countItem(ModItems.HIRO_SWORD_SHARDS.get()) == 1
                        && p.getInventory().countItem(ModItems.HIRO_SWORD.get()) == 0, "Hiro's sword is left a hilt");
                PreviewQuiet.check("HOLE_CRACK", TimeCrack.cracked(p.getServer()), "time is cracked");
            });
            case LastCutGeometry.CRACK + 22 -> capture = "09i-he-cracks.png";
            case LastCutGeometry.KNELT - 4 -> {
                capture = "09j-the-wounded.png";
                PreviewQuiet.check("HOLE_WOUND", com.jayptucker.heroesevolved.client.hole.LastCutClient.wounded(mc.player, 0) > 0,
                        "the blade's pieces are in the one who held it");
            }
            case LastCutGeometry.KNELT -> {
                Vec3 me = mc.player.position();
                Vec3 out = me.subtract(s).multiply(1, 0, 1).normalize();
                TempestCamera.fix(me.subtract(out.scale(1.7)).add(side.scale(.5)).add(0, 1.2, 0), me.add(0, .95, 0));
            }
            case LastCutGeometry.KNELT + 2 -> capture = "09k-wounds-close.png";
            case LastCutGeometry.KNELT + 3 -> TempestCamera.fix(null, null);
            default -> { }
        }
        if (c == words + 30) gui(true);
        if (c == words + 40) capture = "10-his-last-words.png";
        if (c == words + EndGeometry.WORD_AT[1] + 30) capture = "10a-listening.png";
        if (c == words + EndGeometry.WORD_AT[2] + 20) capture = "10b-everyone.png";
        if (c == after + 30) capture = "10c-if-im-going.png";
        if (c == after + 40) gui(false);
        if (c == open + 20) capture = "10d-the-hole-opens.png";
        if (c == open + 50) capture = "10e-it-takes-him.png";
        if (c == inrush + 20) capture = "11-the-inrush.png";
        // Able to stop time, they turn and try to as Claire (who came alone) shouts it, and it has their power first.
        int tries = cut.halt();
        for (int beat : new int[]{4, 10, 18, 24, 32, 40, 48, 60, 67, 72, 86}) if (c == tries + beat) capture = "11h-halt-" + (beat < 10 ? "0" : "") + beat + ".png";
        if (c == tries + 46) PreviewQuiet.check("HOLE_POWER_TORN",
                com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.boundTo(com.jayptucker.heroesevolved.styles.Piece.END_HOLE_POWER, mc.player.getId()) != null
                        && com.jayptucker.heroesevolved.client.effects.setpiece.TornPowerArt.glow(mc.player.getId(), 0) > .3F,
                "the hole tears their power out of them, their body lit in its colour ("
                        + com.jayptucker.heroesevolved.client.effects.setpiece.TornPowerArt.glow(mc.player.getId(), 0) + ")");
        if (c == tries + 52) {
            // Three-quarters in front of them, at chest height: the body lit, the strands going off to it.
            Vec3 me = mc.player.position(), hole = com.jayptucker.heroesevolved.client.hole.LastCutClient.hole();
            Vec3 to = hole.subtract(me).multiply(1, 0, 1).normalize(), across = to.cross(new Vec3(0, 1, 0));
            TempestCamera.fix(me.subtract(to.scale(3.6)).add(across.scale(2.7)).add(0, 2.3, 0), me.lerp(hole, .08).add(0, 1, 0));
        }
        if (c == tries + 54) capture = "11d-power-torn-out.png";
        if (c == tries + 55) TempestCamera.fix(null, null);
        if (c == inrush + 40) server(p -> {
            carried = p.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) + p.getInventory().countItem(net.minecraft.world.item.Items.GOLDEN_APPLE)
                    + p.getInventory().countItem(net.minecraft.world.item.Items.ENDER_PEARL);
            var at = BlackHole.at(p.getServer());
            if (at != null) for (int i = 0; i < 2; i++) com.jayptucker.heroesevolved.endgame.hole.Inrush.tear(p, p.serverLevel(), at);
            int now = p.getInventory().countItem(net.minecraft.world.item.Items.DIAMOND) + p.getInventory().countItem(net.minecraft.world.item.Items.GOLDEN_APPLE)
                    + p.getInventory().countItem(net.minecraft.world.item.Items.ENDER_PEARL);
            PreviewQuiet.check("HOLE_TORN", now < carried && p.getInventory().countItem(ModItems.HIRO_SWORD_SHARDS.get()) == 1,
                    "the inrush tears things out of the pack, never the hilt (" + carried + " to " + now + ")");
        });
        if (c == inrush + 46) capture = "11a-torn-out-of-the-pack.png";
        if (c == inrush + 52) {
            Vec3 me = mc.player.position(), hole = com.jayptucker.heroesevolved.client.hole.LastCutClient.hole();
            Vec3 across = hole.subtract(me).multiply(1, 0, 1).normalize().cross(new Vec3(0, 1, 0));
            TempestCamera.fix(me.add(across.scale(6)).add(0, 3, 0), me.lerp(hole, .25));
        }
        if (c == inrush + 54) capture = "11b-side-items-flying-in.png";
        if (c == inrush + 55) TempestCamera.fix(null, null);
        if (c == inrush + 80) capture = "11c-dragged-back.png";
    }

    /** Swept in, then inside: the island going in, until nothing is left. */
    private static void inside(Minecraft mc) {
        if (sweptAt < 0 && com.jayptucker.heroesevolved.network.ClientArmPoseState.get(mc.player.getId()) == com.jayptucker.heroesevolved.ability.ArmPose.END_SWEPT)
            sweptAt = age;
        if (sweptAt >= 0 && age - sweptAt == 6) capture = "12-swept-off-their-feet.png";
        if (sweptAt >= 0 && age - sweptAt == 20) capture = "12a-swept-in.png";
        if (sweptAt >= 0 && age - sweptAt == 30) capture = "12b-the-last-of-it-torn-out.png";
        if (heldAt < 0 && com.jayptucker.heroesevolved.client.hole.HeldClient.held()) {
            heldAt = age;
            server(p -> PreviewQuiet.check("HOLE_INSIDE", BlackHole.held(p) && p.isSpectator() && !com.jayptucker.heroesevolved.endgame.hole.HoleEater.eaten(p.getServer()),
                    "the hole takes them before the island is gone, held safe as a spectator"));
        }
        if (heldAt < 0) return;
        int in = age - heldAt;
        if (in == 30) capture = "13-the-island-from-inside.png";
        if (in == 40 && HOLE) PreviewQuiet.quit();
        if (in == 160) capture = "13a-going-in.png";
        if (in == 420) capture = "13b-round-it.png";
        var server = mc.getSingleplayerServer();
        if (in > 0 && in % 100 == 0) {
            long nanos = server.getAverageTickTimeNanos();
            PreviewQuiet.report("HOLE_PACE " + nanos / 1_000_000 + " ms a tick; " + com.jayptucker.heroesevolved.endgame.hole.HoleEater.status(server)
                    + " flying=" + com.jayptucker.heroesevolved.client.hole.HoleEatClient.flying().size());
        }
        if (eatenAt < 0 && in % 10 == 0) server(p -> { if (com.jayptucker.heroesevolved.endgame.hole.HoleEater.eaten(p.getServer())) eaten = true; });
        if (eaten && eatenAt < 0) {
            eatenAt = age;
            server(p -> {
                var end = p.getServer().getLevel(Level.END);
                int left = 0;
                for (int x = -96; x <= 96; x += 8) for (int z = -96; z <= 96; z += 8) for (int y = end.getMinBuildHeight(); y < end.getMaxBuildHeight(); y++)
                    if (end.hasChunkAt(new net.minecraft.core.BlockPos(x, y, z)) && !end.getBlockState(new net.minecraft.core.BlockPos(x, y, z)).isAir()) left++;
                PreviewQuiet.check("HOLE_EATEN", left == 0, "nothing of the island is left (" + left + " blocks found in a sweep of its columns; "
                        + com.jayptucker.heroesevolved.endgame.hole.HoleEater.status(p.getServer()) + ")");
            });
        }
        if (eatenAt >= 0 && age - eatenAt == 20) capture = "13c-nothing-left.png";
    }

    private static volatile boolean eaten;
    private static int eatenAt = -1;
    /** Ticks from the burst until they come round, and how many of them the blade's pieces weren't in them. */
    private static int worn, whole;

    private static boolean shot20;
    private static int bracedAt = -1;
    private static int loadedAt = -1;
    private static int heapAt = -1;

    /** The film from the hole, then the fall into the new world. */
    private static void film(Minecraft mc) {
        int up = com.jayptucker.heroesevolved.newworld.NewWorldGeometry.SAFE_AFTER + com.jayptucker.heroesevolved.newworld.VolumeGeometry.TITLE;
        if (DriftFilm.playing() || LandfallClient.on() || strikeAt >= 0 && age - strikeAt < up - 10) {
            worn++;
            if (com.jayptucker.heroesevolved.client.hole.LastCutClient.wounded(mc.player, 0) < 0) whole++;
        }
        if (strikeAt >= 0 && age - strikeAt == up - 10) PreviewQuiet.check("HOLE_STILL_WOUNDED", worn > 1000 && whole == 0,
                "the blade's pieces are still in them, from space until they come round (" + worn + " ticks, missing in " + whole + ")");
        if (DriftFilm.playing()) {
            if (filmSeen < 0) {
                filmSeen = age; gui(false); TempestCamera.fix(null, null);
                server(p -> PreviewQuiet.check("HOLE_HELD", BlackHole.held(p) && p.isSpectator(), "the player is held by the hole once nothing is left"));
            }
            float t = DriftFilm.t(0);
            if (filmShot < FILM_SHOTS.length && t >= FILM_SHOTS[filmShot]) capture = FILM_NAMES[filmShot++];
        }
        // The crossing: out of the hole and down into the new world.
        if (LandfallClient.on() && fallAt < 0) {
            fallAt = age;
            PreviewQuiet.check("HOLE_FILM", filmShot == FILM_SHOTS.length, "they saw it all adrift in space (" + filmShot + " shots)");
            server(p -> PreviewQuiet.check("HOLE_CROSSED", NewWorld.crossed(p) && NewWorld.is(p.level()) && !BlackHole.held(p)
                    && p.getData(ModDataAttachments.PLAYER_ABILITIES).assignedPower().isEmpty() && Landfall.falling(p),
                    "the hole lets them go into the new world, falling, their power gone (" + p.level().dimension().location() + ")"));
        }
        if (fallAt >= 0) {
            int f = age - fallAt;
            // After the new world's ground has loaded round them (the dimension's loading screen comes first).
            // And they have looked out of their own eyes first (photographed by DriftPreview).
            if (mc.screen == null && loadedAt < 0 && LandfallClient.eyes(0) < 0) loadedAt = age;
            if (loadedAt >= 0 && age - loadedAt == 20) capture = "17-out-of-the-sky.png";
            if (loadedAt >= 0 && age - loadedAt == 50) capture = "17a-falling-into-the-new-world.png";
            int body = loadedAt < 0 ? -1 : age - loadedAt;
            var aimed = LandfallClient.falling() ? LandfallClient.faller(mc.player.getId()) : null;
            boolean braceNow = aimed != null && bracedAt < 0 && com.jayptucker.heroesevolved.render.FreefallPoseRenderer.height(mc.player, aimed, 0) < 20;
            if (braceNow) bracedAt = age;
            // Beside them as they fall, a few blocks out and a little below, looking up at them against the sky (kept
            // beside them every frame: parked where they were expected, the body ran off the top of the picture).
            if (body == 4 || body == 34 || braceNow) follow = new Vec3(5.2, -1.4, 3);
            if (body == 6) capture = "16a-tumbling-out-of-the-hole.png";
            if (body == 36) capture = "16b-freefall-spread.png";
            if (bracedAt >= 0 && age - bracedAt == 2) capture = "16c-braced-to-strike.png";
            if (body == 7 || body == 37 || bracedAt >= 0 && age - bracedAt == 3) { follow = null; TempestCamera.fix(null, null); }
            var faller = com.jayptucker.heroesevolved.render.FreefallPoseRenderer.stance(mc.player, 0);
            if (body == 6) PreviewQuiet.report("HOLE_TUMBLE " + (faller == null ? "no pose" : "pitch " + faller.pitch() + " roll " + faller.roll()));
            if (body == 36) PreviewQuiet.check("HOLE_FREEFALL", faller != null && faller.pitch() > 60 && faller.pitch() < 100,
                    "they fall belly down, spread (" + (faller == null ? "no pose" : "pitch " + faller.pitch()) + ")");
            if (bracedAt >= 0 && age - bracedAt == 2) PreviewQuiet.check("HOLE_BRACE", faller != null && faller.pitch() < 40,
                    "feet first to strike (" + (faller == null ? "no pose" : "pitch " + faller.pitch() + ", "
                            + (aimed == null ? "?" : com.jayptucker.heroesevolved.render.FreefallPoseRenderer.height(mc.player, aimed, 0)) + " up") + ")");
            if (strikeAt < 0 && !LandfallClient.falling()) {
                strikeAt = age;
            }
        }
        if (strikeAt >= 0) {
            int s = age - strikeAt;
            if (s == 5) capture = "18-the-strike.png";
            if (s == 20) capture = "18a-the-crater.png";
            // Coming round in their own eyes, lying there (DazeView, with the narrator's lines over the eyelids): the
            // second try at opening them, the blinks at the sky, the first piece of the End across it, and up.
            int titled = com.jayptucker.heroesevolved.newworld.VolumeGeometry.TITLE;
            if (s == com.jayptucker.heroesevolved.newworld.NewWorldGeometry.AFTER + com.jayptucker.heroesevolved.newworld.VolumeGeometry.OVER_TITLE) capture = "18b-the-volumes-title.png";
            if (s == com.jayptucker.heroesevolved.newworld.NewWorldGeometry.AFTER + titled - com.jayptucker.heroesevolved.newworld.VolumeGeometry.OUT - 8) capture = "18c-the-chapters-title.png";
            int down = s - com.jayptucker.heroesevolved.newworld.NewWorldGeometry.AFTER - titled;
            if (down == 0) gui(true);
            if (down == 41) capture = "19-trying-to-open-their-eyes.png";
            if (down == 76) capture = "19a-blinking-at-the-sky.png";
            // As anyone nearby sees them, once the dust has gone: lying in the crater (the film's dust hides it).
            if (down == 144) {
                com.jayptucker.heroesevolved.client.DazeView.clearSight = true;
                gui(false);
                Vec3 body = mc.player.position();
                camera(body.add(3.2, 4.2, 2.6), body.add(0, .2, 0));
            }
            if (down == 148) capture = "19b-lying-in-the-crater.png";
            if (down == 150) {
                com.jayptucker.heroesevolved.client.DazeView.clearSight = false;
                TempestCamera.fix(null, null);
                gui(true);
            }
            if (down == 14) server(p -> PreviewQuiet.check("HOLE_DOWN", Landfall.down(p) && com.jayptucker.heroesevolved.client.DazeView.active()
                    && mc.player.getForcedPose() == net.minecraft.world.entity.Pose.SLEEPING, "they lie where they struck, eyes shut, coming round"));
            if (s == com.jayptucker.heroesevolved.newworld.NewWorldGeometry.SAFE_AFTER + titled + 12) {
                capture = "19c-on-their-feet.png";
                PreviewQuiet.check("HOLE_HEARTS", mc.player.getMaxHealth() == 16 && com.jayptucker.heroesevolved.worldwalking.SteelHearts.in(mc.player),
                        "eight hearts, and two of steel for good (" + mc.player.getMaxHealth() + ")");
                server(p -> PreviewQuiet.check("HOLE_UP", !Landfall.down(p) && !com.jayptucker.heroesevolved.client.DazeView.active()
                        && mc.player.getForcedPose() == null, "and they get up"));
            }
            if (s == 110) {
                server(p -> {
                    PreviewQuiet.check("HOLE_LANDED", !Landfall.falling(p) || Landfall.struck(p), "they are down");
                    PreviewQuiet.check("HOLE_ALIVE", p.isAlive() && p.getHealth() > p.getMaxHealth() * .5F, "they live through it (" + p.getHealth() + ")");
                    var pieces = Landfall.lastPieces();
                    piece = pieces.isEmpty() ? null : pieces.get(0);
                    PreviewQuiet.check("HOLE_PIECES", !pieces.isEmpty(), "pieces of the End are coming (" + pieces.size() + ")");
                });
            }
            // A piece of the End coming down, seen from where they landed: over their shoulder, up at it.
            var falling = com.jayptucker.heroesevolved.client.ClientMeteors.views().stream().filter(v -> v.end).findFirst().orElse(null);
            if (falling != null && s > com.jayptucker.heroesevolved.newworld.NewWorldGeometry.SAFE_AFTER + titled + 14 && heapAt < 0) {
                Vec3 sky = falling.sky(0);
                Vec3 eye = mc.player.getEyePosition().add(0, 1.5, 0);
                camera(eye.add(eye.subtract(sky).normalize().scale(3)), sky);
                gui(false);
                if (pieceCamAt < 0) pieceCamAt = age;
                float fallen = falling.fallen(0);
                // Once the lens has been on it a few ticks (a capture set on its first tick photographed the old view).
                if (fallen > .4F && fallen < .85F && age - pieceCamAt >= 4 && capture == null && !shot20) { shot20 = true; capture = "20-a-piece-of-the-end-coming-down.png"; }
            }
            if (piece != null && s > 420 && !pieceChecked && s % 20 == 0) {
                Vec3 at = piece;
                server(p -> {
                    var level = p.serverLevel();
                    int ore = 0, stone = 0;
                    var c = net.minecraft.core.BlockPos.containing(at);
                    // Its chunk may have unloaded once its landing let go of it: load it to look (a preview may).
                    for (int cx = (c.getX() - 7) >> 4; cx <= (c.getX() + 7) >> 4; cx++)
                        for (int cz = (c.getZ() - 7) >> 4; cz <= (c.getZ() + 7) >> 4; cz++) level.getChunk(cx, cz);
                    for (var q : net.minecraft.core.BlockPos.betweenClosed(c.offset(-7, -8, -7), c.offset(7, 6, 7))) {
                        var b = level.getBlockState(q);
                        if (b.is(com.jayptucker.heroesevolved.registry.ModBlocks.AEROLITE_ORE.get())) ore++;
                        else if (b.is(net.minecraft.world.level.block.Blocks.END_STONE)) stone++;
                    }
                    if (ore > 0) {
                        pieceChecked = true;
                        PreviewQuiet.check("HOLE_AEROLITE", ore >= 5 && stone >= 20, "the piece of the End left Aerolite ore (" + ore + ") in End stone (" + stone + ")");
                    }
                });
            }
            if (pieceChecked && heapAt < 0) heapAt = age;
            if (heapAt >= 0 && piece != null) {
                int h = age - heapAt;
                Vec3 heart = piece;
                // It came down 140 to 420 blocks off, past what this client has loaded: walk them over to it (a preview
                // may), so its ground is drawn round it.
                if (h == 1) server(p -> {
                    var level = p.serverLevel();
                    int x = net.minecraft.util.Mth.floor(heart.x + 10), z = net.minecraft.util.Mth.floor(heart.z + 10);
                    level.getChunk(x >> 4, z >> 4);
                    int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                    p.teleportTo(level, x + .5, y, z + .5, 135, 20);
                });
                if (h == 60) camera(heart.add(7, 5, 7), heart.add(0, -1, 0));
                if (h == 80) capture = "21-the-piece-of-the-end-and-its-aerolite.png";
                if (h == 82) camera(heart.add(-3, 2.5, 4), heart.add(0, -1.5, 0));
                if (h == 100) capture = "21a-aerolite-close.png";
                if (h == 120) PreviewQuiet.quit();
            }
            if (s % 200 == 0 && s > 0 && s < 1400) server(p -> PreviewQuiet.report("HOLE_LIFE " + p.getHealth() + " " + p.isAlive()));
            if (s == 1400 && !pieceChecked) {
                PreviewQuiet.report("HOLE_AEROLITE FAIL no Aerolite where the first piece came down (" + piece + ")");
                PreviewQuiet.quit();
            }
        }
        if (fight >= 0 && fallAt < 0 && age - fight > 6000) {
            PreviewQuiet.report("HOLE_CROSSED FAIL they never fell into the new world");
            PreviewQuiet.quit();
        }
    }

    @SubscribeEvent
    public static void frame(RenderFrameEvent.Post event) {
        if (capture == null) return;
        var mc = Minecraft.getInstance();
        try (var shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var f = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
            Files.createDirectories(f.getParent());
            shot.writeToFile(f);
            System.out.println("HOLE_CAPTURE " + capture + " camera=" + mc.gameRenderer.getMainCamera().getPosition());
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        capture = null;
    }
}

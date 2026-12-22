package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.hole.LastCutClient;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Cast;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Line;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Who;
import com.jayptucker.heroesevolved.endgame.hole.BlackHole;
import com.jayptucker.heroesevolved.entity.client.StoryActorRenderer;
import com.jayptucker.heroesevolved.mixin.EndFightAccess;
import com.jayptucker.heroesevolved.network.ClientScreenTintState;
import com.jayptucker.heroesevolved.network.LastCutPayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.claire.ClaireData;
import com.jayptucker.heroesevolved.story.claire.ClaireHome;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.story.companion.PeterData;
import com.jayptucker.heroesevolved.story.companion.PeterHome;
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
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * Peter and Claire in Sylar's death (endgame/Reckoning; docs/the-living-seal.md) in a real client, straight to his last
 * hit with no fight before it: every line they say to him as the film shows it, then the hole taking Claire out of
 * Peter's hands, him after her, and the players last; then Peter alone and Claire alone. Between photographs the world's
 * tick rate is turned up, so all three take about three minutes. Casts: {@code -Pcast=both,peter,claire} (the default is
 * all three). Run: {@code ./gradlew runClient --init-script tools/reckoning-preview.init.gradle}; photographs in
 * {@code build/reckoning-preview/screenshots/}, named by cast.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class ReckoningPreview {
    private static boolean started;
    private static int startup, age, run = -1, runAge;
    /** The film the last run watched: the next begins with another. */
    private static long lastStart = -1;
    private static final List<Cast> CASTS = new ArrayList<>();
    /** What happens on each tick of the film's clock, this run. */
    private static final TreeMap<Integer, Runnable> BEATS = new TreeMap<>();
    private static String capture;
    private static float rate = 20;

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> PreviewQuiet.guard("reckoning", () -> task.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id))));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.reckoning")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            for (String c : System.getProperty("heroes.preview.reckoning.cast", "both,peter,claire").split(",")) CASTS.add(Cast.valueOf(c.trim().toUpperCase(java.util.Locale.ROOT)));
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(8);
            // Auto, as players have it: a small scale once hid that the dialogue box covered Peter's hold on Claire.
            mc.options.guiScale().set(0);
            mc.options.fov().set(70);
            mc.resizeDisplay();
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(0D);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Reckoning-" + System.currentTimeMillis(),
                    new LevelSettings("Reckoning Preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(73, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++;
        if (age % 20 == 0) { ClientScreenTintState.clear(); mc.getToasts().clear(); }
        if (age == 104) server(PrologueService::skip);
        if (age == 110) {
            mc.options.hideGui = false;
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            server(p -> {
                CryoChamberService.release(p);
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.TIME_MANIPULATION_ID));
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.TIME_MANIPULATION_ID));
                PlayerProgressionService.setPowerLevel(p, 20);
                com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
            });
            next();
        }
        if (run < 0 || run >= CASTS.size()) return;
        runAge++;
        Cast cast = CASTS.get(run);
        if (runAge == 2) server(p -> stage(p, cast));
        if (runAge == 60) server(p -> PreviewQuiet.report("RECKONING_" + cast + " " + bring(p, cast)));
        if (runAge == 80) server(p -> PreviewQuiet.report("RECKONING_" + cast + " " + EndBattle.operatorStart(p, 8)));
        var cut = LastCutClient.cut();
        if (cut == null || runAge < 80 || cut.start() == lastStart && BEATS.isEmpty()) {
            if (runAge > 600) { PreviewQuiet.report("RECKONING_" + cast + " FAIL the film never began"); PreviewQuiet.quit(); }
            return;
        }
        if (BEATS.isEmpty()) { plan(mc, cast, cut); lastStart = cut.start(); }
        int now = (int) LastCutClient.t(0);
        while (!BEATS.isEmpty() && BEATS.firstKey() <= now) BEATS.pollFirstEntry().getValue().run();
        // Fast through what isn't photographed, and at the world's own pace round each photograph (bodies and boxes settle).
        float want = capture == null && !BEATS.isEmpty() && BEATS.firstKey() - now > 11 ? 120 : 20;
        if (want != rate) { rate = want; server(p -> p.server.tickRateManager().setTickRate(want)); }
    }

    private static void next() {
        run++;
        runAge = 0;
        BEATS.clear();
        TempestCamera.fix(null, null);
    }

    /** The End as it was, and straight to Sylar on his last hit, off to one side of the portal. */
    private static void stage(ServerPlayer p, Cast cast) {
        var server = p.getServer();
        EndBattle.reset(server, false);
        BlackHole.reset(server);
        TimeCrack.mend(server);
        PeterHome.reset(server);
        ClaireStory.reset(server);
        ClaireStory.storyDone(server);
        p.setGameMode(GameType.SURVIVAL);
        p.removeAllEffects();
        p.getInventory().clearContent();
        p.getInventory().add(new ItemStack(ModItems.HIRO_SWORD.get()));
        p.getAbilities().invulnerable = true;
        p.onUpdateAbilities();
        var l = server.getLevel(Level.END);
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
        var e = EndBattle.begin(dragon, List.of(p));
        e.still(true);
        e.unmasked(new Vec3(0, 64, 0));
        e.beginSylar();
        e.holdOff(10000);
        // The worst place to end it: both in the air out by a tower, the player flying (a flyer thrown back hung in the air).
        e.sylar.setPos(46, 92, 30);
        p.teleportTo(l, 41, 90, 27, 0, 0);
        p.getAbilities().mayfly = true;
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
    }

    private static String bring(ServerPlayer p, Cast cast) {
        return (cast.peter() ? PeterHome.summon(p) + " " : "") + (cast.claire() ? ClaireHome.summon(p) : "");
    }

    /** At {@code at} on the film's clock (after whatever else is on that tick). */
    private static void on(int at, Runnable beat) { BEATS.merge(at, beat, (a, b) -> () -> { a.run(); b.run(); }); }

    private static void shot(int at, String name) { on(at, () -> capture = name); }

    private static void lens(int at, java.util.function.Supplier<Vec3[]> where) {
        on(at, () -> { Vec3[] w = where.get(); TempestCamera.fix(w == null ? null : w[0], w == null ? null : w[1]); Minecraft.getInstance().options.hideGui = w != null; });
    }

    private static void plan(Minecraft mc, Cast cast, LastCutPayload cut) {
        String tag = cast.name().toLowerCase(java.util.Locale.ROOT) + "-";
        PreviewQuiet.check("RECKONING_CAST", cut.company().cast() == cast, "the film knows who came: " + cut.company().cast());
        shot(5, tag + "00-gathered.png");
        shot(10, tag + "00-gathered-b.png");
        // Everyone at the heart, from over it.
        Vec3 g = cut.ground(), way = cut.facing();
        lens(22, () -> new Vec3[]{g.subtract(way.scale(7)).add(0, 9, 0), g.add(way.scale(4))});
        shot(24, tag + "00-stage-from-above.png");
        lens(26, () -> null);
        shot(LastCutGeometry.THRUST + 10, tag + "00-run-through.png");
        shot(LastCutGeometry.BLAST + 6, tag + "00-the-burst.png");
        shot(LastCutGeometry.LANDED + 3, tag + "00-thrown.png");
        shot(LastCutGeometry.KNELT - 6, tag + "00-wounded.png");
        // Their whole body from the side, on the ground (over his kneeling, which another run photographs).
        lens(LastCutGeometry.KNELT - 4, () -> {
            Vec3 me = mc.player.position(), off = way.cross(new Vec3(0, 1, 0)).normalize();
            return new Vec3[]{me.add(off.scale(3.4)).add(0, .9, 0), me.add(0, .7, 0)};
        });
        shot(LastCutGeometry.KNELT - 2, tag + "00-wounded-x-side.png");
        lens(LastCutGeometry.KNELT, () -> null);
        on(LastCutGeometry.KNELT - 5, () -> {
            var me = mc.player;
            // How far down the first thing under their middle is.
            var hit = mc.level.clip(new ClipContext(me.position().add(0, .5, 0), me.position().add(0, -20, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, me));
            double gap = me.getY() - hit.getLocation().y;
            PreviewQuiet.check("RECKONING_GROUNDED", !me.getAbilities().flying && Math.abs(gap) < .16,
                    String.format(java.util.Locale.ROOT, "wounded on the ground: %.2f over it, flying %s", gap, me.getAbilities().flying));
            double out = Math.hypot(g.x - .5, g.z - .5);
            PreviewQuiet.check("RECKONING_HEART", out < 12.5, String.format(java.util.Locale.ROOT, "he dies %.1f blocks from the island's middle", out));
        });
        shot(LastCutGeometry.KNELT + 4, tag + "00a-they-come.png");
        int talk = LastCutGeometry.CUT_TICKS;
        Line[] lines = ReckoningGeometry.lines(cast);
        for (int i = 0; i < lines.length; i++) {
            shot(talk + lines[i].at() + 9, tag + "0" + (i + 1) + "a-" + lines[i].key() + ".png");
            shot(talk + lines[i].at() + 62, tag + "0" + (i + 1) + "b-" + lines[i].key() + ".png");
        }
        // The whole scene from outside it, and their bodies head to foot (the lens fixed over the film's).
        Vec3 s = cut.ground(), f = cut.facing(), to = cut.company().to();
        int mid = talk + lines[1].at() + 24;
        lens(mid, () -> new Vec3[]{s.add(f.scale(6.4)).add(to.scale(-.6)).add(0, 2.2, 0), s.add(f.scale(1)).add(to.scale(1.1)).add(0, .9, 0)});
        shot(mid + 2, tag + "0x-side-bodies.png");
        lens(mid + 4, () -> null);
        int words = cut.words();
        shot(words + 40, tag + "10-last-words.png");
        shot(words + EndGeometry.WORD_AT[1] + 20, tag + "10a-listening.png");
        shot(words + EndGeometry.WORD_AT[2] + 20, tag + "10b-everyone.png");
        shot(cut.after() + 30, tag + "10c-last-line.png");
        shot(cut.open() - 6, tag + "11-they-run.png");
        shot(cut.open() + 50, tag + "11a-it-takes-him.png");
        int h = cut.inrush();
        Vec3 hold = cut.company().hold();
        java.util.function.Supplier<Vec3> right = () -> ReckoningGeometry.across(hold, LastCutClient.hole()).cross(new Vec3(0, 1, 0)).normalize();
        if (cast == Cast.BOTH) {
            shot(h + 8, tag + "12-hold-on.png");
            lens(h + 24, () -> new Vec3[]{hold.add(right.get().scale(4.2)).add(0, 1.6, 0), hold.add(ReckoningGeometry.across(hold, LastCutClient.hole()).scale(.7)).add(0, 1.7, 0)});
            shot(h + 27, tag + "12x-side-the-grip.png");
            on(h + 28, ReckoningPreview::palms);
            lens(h + 29, () -> null);
            shot(h + 54, tag + "12a-dont-let-go.png");
            shot(h + ReckoningGeometry.SLIDE + 4, tag + "12b-slipping.png");
            shot(h + ReckoningGeometry.SLIP - 3, tag + "12c-fingertips.png");
            shot(h + ReckoningGeometry.SLIP + 2, tag + "12d-gone.png");
            shot(h + ReckoningGeometry.CRY + 4, tag + "13-no.png");
            shot(h + ReckoningGeometry.CRY + 11, tag + "13a-no.png");
            shot(h + ReckoningGeometry.CHASE - 2, tag + "13b-she-goes-in.png");
            on(h + ReckoningGeometry.CHASE, () -> server(p -> PreviewQuiet.check("RECKONING_ORDER", !PeterData.get(p.server).crossed(), "Peter is still on the ground as she flies in")));
            shot(h + ReckoningGeometry.LEAP - 3, tag + "14-he-runs.png");
            shot(h + ReckoningGeometry.LEAP + 5, tag + "14a-he-leaps.png");
            shot(h + ReckoningGeometry.LEAP + 16, tag + "14b-after-her.png");
        } else {
            shot(h + 10, tag + "12-the-shout.png");
            shot(h + ReckoningGeometry.TORN - 8, tag + "12a-behind.png");
            shot(h + ReckoningGeometry.TORN + 6, tag + "12b-torn-off-their-feet.png");
            shot(h + ReckoningGeometry.TORN + 18, tag + "12c-in.png");
        }
        shot(cut.players() + 20, tag + "15-then-the-players.png");
        on(cut.players() + 26, () -> server(p -> {
            PreviewQuiet.check("RECKONING_IN", (!cast.peter() || PeterData.get(p.server).crossed()) && (!cast.claire() || ClaireData.get(p.server).crossed()) && !BlackHole.held(p),
                    cast + ": whoever came is in the hole, and the player isn't yet");
        }));
        if (run + 1 < CASTS.size()) on(cut.players() + 30, ReckoningPreview::next);
        else {
            shot(cut.players() + HOLE_SWEEP, tag + "16-swept.png");
            on(cut.players() + HOLE_SWEEP + 6, PreviewQuiet::quit);
        }
    }

    private static final int HOLE_SWEEP = com.jayptucker.heroesevolved.endgame.hole.HoleGeometry.SWEEP_FROM - com.jayptucker.heroesevolved.endgame.hole.HoleGeometry.INRUSH_FROM + 8;

    /** Where the drawn palms are, against where the server has their clasped hands: what CLASP_OUT, CLASP_UP and REACHED are measured from. */
    private static void palms() {
        var cut = LastCutClient.cut();
        if (cut == null || !(LastCutClient.company(Who.PETER) instanceof StoryActorEntity peter) || !(LastCutClient.company(Who.CLAIRE) instanceof StoryActorEntity claire)) return;
        Vec3 his = StoryActorRenderer.palm(peter), hers = StoryActorRenderer.palm(claire), hole = LastCutClient.hole(), hold = cut.company().hold();
        if (his == null || hers == null) { PreviewQuiet.report("RECKONING_PALMS FAIL not drawn"); return; }
        Vec3 across = ReckoningGeometry.across(hold, hole), right = across.cross(new Vec3(0, 1, 0)).normalize(), stream = ReckoningGeometry.stream(hold, hole);
        Vec3 out = hers.subtract(0, ReckoningGeometry.MIDDLE, 0);
        double apart = peter.position().add(his).distanceTo(claire.position().add(hers));
        PreviewQuiet.report(String.format(java.util.Locale.ROOT, "RECKONING_PALMS his: out %.3f up %.3f side %.3f; hers from her middle: along %.3f side %.3f up %.3f; stream pitch %.1f; apart %.3f",
                his.dot(across), his.y, his.dot(right), -out.dot(stream), out.dot(right), out.dot(right.cross(stream)), Math.toDegrees(Math.asin(stream.y)), apart));
        PreviewQuiet.check("RECKONING_GRIP", apart < .3, String.format(java.util.Locale.ROOT, "his palm is on her wrist as drawn (%.2f blocks apart)", apart));
    }

    @SubscribeEvent
    public static void photograph(RenderFrameEvent.Post event) {
        if (capture == null) return;
        var mc = Minecraft.getInstance();
        try (var shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var to = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
            Files.createDirectories(to.getParent());
            shot.writeToFile(to);
            System.out.println("RECKONING_CAPTURE " + capture + " camera=" + mc.gameRenderer.getMainCamera().getPosition());
        } catch (Exception e) {
            PreviewQuiet.report("RECKONING FAIL couldn't photograph " + capture + ": " + e);
        }
        capture = null;
    }
}

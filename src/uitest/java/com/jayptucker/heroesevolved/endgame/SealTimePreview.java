package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.ClientMobTime;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.mixin.EndFightAccess;
import com.jayptucker.heroesevolved.network.ClientScreenTintState;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.time.TimeSlowService;
import com.jayptucker.heroesevolved.time.TimeStopService;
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
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.feature.SpikeFeature;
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
 * The End fight's fixes in a real client (December 21, 2026): stopped time holds the Dragon the player sees and the fight
 * the server runs, slowed time slows both and never steps back, a Riftwing stalls where a player on foot can reach it,
 * and Fold Space aimed near the top of every real obsidian tower lands on it. Test driver, never ships.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class SealTimePreview {
    private static final String TAG = "SEAL_TIME";
    private static boolean started;
    private static int startup, age;
    private static String capture;
    // What the client drew: the Dragon's place and its pose's clock.
    private static Vec3 heldAt;
    private static float heldPose, slowFrom, lastPose;
    private static double drift;
    private static float poseDrift, back;
    private static int stalls;
    private static double low = Double.MAX_VALUE;

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> PreviewQuiet.guard("age " + age, () -> task.accept(server.getPlayerList().getPlayer(id))));
    }
    private static EnderDragon dragon() {
        var mc = Minecraft.getInstance();
        var all = mc.level.getEntitiesOfClass(EnderDragon.class, mc.player.getBoundingBox().inflate(160));
        return all.isEmpty() ? null : all.getFirst();
    }
    private static void look(Vec3 from, Vec3 at) { Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK); TempestCamera.fix(from, at); }
    private static void sky() {
        var d = dragon();
        if (d == null) return;
        Vec3 p = Minecraft.getInstance().player.position(), away = p.subtract(d.position()).multiply(1, 0, 1).normalize();
        look(p.add(away.scale(18)).add(0, 9, 0), p.lerp(SealGeometry.chest(d), .42));
    }
    /** The age its drawn pose is at: the server's, run on by the client. */
    private static float pose() { return EndClientState.view().seal().age() + EndClientState.since(0); }
    private static String say(double value) { return String.format(Locale.ROOT, "%.3f", value); }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.sealtime")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(8);
            mc.options.fov().set(70);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("SealTime-" + System.currentTimeMillis(),
                    new LevelSettings("Seal Time Preview", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(73, false, false), a -> a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++;
        if (age % 20 == 0) { ClientScreenTintState.clear(); mc.getToasts().clear(); }
        if (age == 104) server(PrologueService::skip);
        if (age == 110) {
            mc.options.hideGui = true;
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            server(SealTimePreview::stage);
        }
        watch();
        switch (age) {
            // How far its hitboxes are from the server's while it flies in normal time: what a held Dragon is measured against.
            case 228 -> hitboxes("flying");
            case 230 -> sky();
            case 235 -> air();
            // Mid-windup: the lane is on the ground and its neck is drawn back.
            case 247 -> server(p -> TimeStopService.start(p, 5));
            // The last of its flight still plays out (the client smooths a few ticks behind the server); then nothing may move.
            case 260 -> { heldAt = dragon().position(); heldPose = pose(); capture = "01-stopped.png"; }
            case 320 -> {
                capture = "02-still-stopped.png";
                PreviewQuiet.check(TAG, ClientMobTime.rate(EndClientState.view().boss()) == 0, "the client knows the Dragon's time is stopped");
                PreviewQuiet.check(TAG, drift < .01 && poseDrift < .01, "for 60 ticks the Dragon drawn holds its place and pose (moved " + say(drift) + ", pose ran " + say(poseDrift) + ")");
                hitboxes("stopped");
                server(p -> {
                    var e = EndBattle.current();
                    double apart = e.dragon.position().distanceTo(heldAt);
                    PreviewQuiet.check(TAG, e.seal.casting == SealGeometry.Move.BREATH && apart < .05, "and so does the fight on the server, in the same place (" + e.seal.casting + ", " + say(apart) + " blocks apart)");
                });
            }
            case 324 -> server(TimeStopService::stop);
            case 350 -> capture = "03-let-go.png";
            case 360 -> PreviewQuiet.check(TAG, dragon().position().distanceTo(heldAt) > 3, "let go, it flies its run");
            case 420 -> server(p -> TimeSlowService.start(p, 1));
            case 424 -> air();
            case 440 -> { sky(); slowFrom = lastPose = pose(); back = 0; }
            case 500 -> {
                float ran = pose() - slowFrom;
                PreviewQuiet.check(TAG, ran > 9 && ran < 15, "slowed, its pose runs a fifth as fast (" + say(ran) + " ticks in 60)");
                PreviewQuiet.check(TAG, back < .02, "and never steps back (" + say(back) + ")");
                capture = "04-slowed.png";
            }
            case 505 -> server(TimeSlowService::stop);
            case 560 -> server(p -> {
                var e = EndBattle.current();
                e.seal.interrupt(); e.seal.liftTo(new Vec3(.5, 89, .5)); e.transition = 0;
                p.teleportTo(p.serverLevel(), 17, e.seal.ground(17, 21), 21, 0, 0);
                e.seal.brood.nextSpew = 0; e.seal.brood.spewNow();
            });
            case 820 -> {
                PreviewQuiet.check(TAG, stalls > 20 && low < 3, "a Riftwing hangs in reach of someone on foot after it spits (" + stalls + " ticks, " + say(low) + " blocks from their eyes)");
                server(p -> { EndBattle.current().seal.brood.clear(); folds(p); });
            }
            case 850 -> {
                var top = SpikeFeature.getSpikesForLevel(mc.getSingleplayerServer().getLevel(Level.END)).stream().filter(s -> !s.isGuarded()).max(java.util.Comparator.comparingInt(SpikeFeature.EndSpike::getHeight)).orElseThrow();
                Vec3 p = mc.player.position(), in = new Vec3(-top.getCenterX(), 0, -top.getCenterZ()).normalize();
                look(p.add(in.scale(9)).add(-in.z * 4, 4, in.x * 4), p.add(0, .5, 0));
            }
            case 862 -> capture = "06-on-the-tower.png";
            case 875 -> PreviewQuiet.quit();
            default -> {}
        }
    }

    /** Every tick: what the client draws while time is stopped, slowed, and while a Riftwing hangs near the player. */
    private static void watch() {
        var mc = Minecraft.getInstance();
        if (age > 260 && age <= 320) { drift = Math.max(drift, dragon().position().distanceTo(heldAt)); poseDrift = Math.max(poseDrift, Math.abs(pose() - heldPose)); }
        if (age > 440 && age <= 500) { back = Math.max(back, lastPose - pose()); lastPose = pose(); }
        if (age > 560 && age < 820) for (Riftwing w : Riftwing.client()) {
            if (w.state() != Riftwing.State.STALL) continue;
            stalls++;
            low = Math.min(low, Math.sqrt(w.getBoundingBox().distanceToSqr(mc.player.getEyePosition())));
            if (stalls == 1) { Vec3 p = mc.player.position(); look(p.add(7, 2.5, 5), p.add(0, 2, 0)); }
            if (stalls == 12) capture = "05-riftwing-in-reach.png";
        }
    }

    private static void hitboxes(String when) {
        var d = dragon();
        Vec3 at = d.position();
        float yaw = d.getYRot();
        Vec3[] drawn = java.util.Arrays.stream(d.getParts()).map(Entity::position).toArray(Vec3[]::new);
        server(p -> {
            var real = EndBattle.current().dragon;
            StringBuilder line = new StringBuilder(TAG + " " + when + ": body " + say(at.distanceTo(real.position())) + " apart, turned " + say(net.minecraft.util.Mth.wrapDegrees(yaw - real.getYRot())) + ", noAi " + real.isNoAi() + "; hitboxes");
            for (int i = 0; i < drawn.length; i++) line.append(' ').append(((net.minecraft.world.entity.boss.EnderDragonPart) real.getParts()[i]).name).append(' ').append(say(drawn[i].distanceTo(real.getParts()[i].position())));
            PreviewQuiet.report(line.toString());
        });
    }

    private static void air() {
        server(p -> { var e = EndBattle.current(); e.seal.interrupt(); e.seal.liftTo(new Vec3(.5, 89, .5)); e.transition = 0; e.seal.start(SealGeometry.Move.BREATH); });
    }

    private static void stage(ServerPlayer p) {
        CryoChamberService.release(p);
        EndBattle.reset(p.getServer(), false);
        p.removeAllEffects();
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.TIME_MANIPULATION_ID));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.TIME_MANIPULATION_ID));
        PlayerProgressionService.setPowerLevel(p, 20);
        PlayerPowerSyncService.sync(p);
        var level = p.getServer().getLevel(Level.END);
        EndScenery.hold(level);
        p.teleportTo(level, 17, 72, 21, 0, 0);
        var fight = level.getDragonFight();
        var access = (EndFightAccess) fight;
        access.heroes$needsScan(false);
        access.heroes$dragonKilled(false);
        for (Entity entity : java.util.stream.StreamSupport.stream(level.getAllEntities().spliterator(), false).toList()) if (entity instanceof EnderDragon) entity.discard();
        EnderDragon dragon = EntityType.ENDER_DRAGON.create(level);
        dragon.setPos(.5, 89, .5);
        dragon.setDragonFight(fight);
        access.heroes$dragonUUID(dragon.getUUID());
        level.addFreshEntity(dragon);
        var e = EndBattle.begin(dragon, List.of(p));
        e.still(true);
        e.holdOff(10000);
        p.getAbilities().flying = false;
        p.onUpdateAbilities();
        p.teleportTo(level, 17, e.seal.ground(17, 21), 21, 0, 0);
    }

    /** From the island at about 45 degrees, a little over and a little under the lip of every tower the End made. */
    private static void folds(ServerPlayer p) {
        var level = p.serverLevel();
        var action = ModAbilities.TIME_MANIPULATION.get().actions().get(AbilitySlot.PRIMARY);
        Vec3 last = null;
        int landed = 0, tried = 0;
        StringBuilder missed = new StringBuilder();
        for (var spike : SpikeFeature.getSpikesForLevel(level)) {
            Vec3 centre = new Vec3(spike.getCenterX() + .5, 0, spike.getCenterZ() + .5), in = centre.scale(-1).multiply(1, 0, 1).normalize();
            double top = spike.getHeight() + (spike.isGuarded() ? 4 : 0), rise = top - 66;
            Vec3 at = centre.add(in.scale(spike.getRadius() + rise));
            double ground = EndGeometry.waveHeight(level, at.x, at.z, 62);
            for (double over : new double[]{.5, 1.5, -.5, -1.5}) {
                p.absMoveTo(at.x, ground, at.z, 0, 0);
                Vec3 lip = centre.add(in.scale(spike.getRadius() + .5)).add(0, top + over, 0), to = lip.subtract(p.getEyePosition());
                float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z)), pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
                p.absMoveTo(at.x, ground, at.z, yaw, pitch);
                p.setYHeadRot(yaw);
                action.activate(new AbilityUseContext(p, ModAbilities.TIME_MANIPULATION_ID, 5, false));
                tried++;
                Vec3 to2 = p.position();
                if (Math.abs(to2.y - top) < 1.1 && to2.subtract(centre).horizontalDistance() <= spike.getRadius() + 1.5) { landed++; if (!spike.isGuarded()) last = last == null || to2.y > last.y ? to2 : last; }
                else missed.append(String.format(Locale.ROOT, " [tower %d, %.1f over: %s]", spike.getHeight(), over, to2));
            }
        }
        PreviewQuiet.check(TAG, landed == tried, "folds aimed near a tower's lip land on it (" + landed + " of " + tried + ")" + missed);
        if (last != null) p.teleportTo(level, last.x, last.y, last.z, 0, 0);
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if (capture == null) return;
        var mc = Minecraft.getInstance();
        try (var shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var file = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
            Files.createDirectories(file.getParent());
            shot.writeToFile(file);
        } catch (Exception e) { throw new RuntimeException(e); }
        capture = null;
    }
}

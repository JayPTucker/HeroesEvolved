package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.hole.CastOffFilm;
import com.jayptucker.heroesevolved.client.hole.LastCutClient;
import com.jayptucker.heroesevolved.client.hole.LastCutFilm;
import com.jayptucker.heroesevolved.combat.BossLives;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.mixin.EndFightAccess;
import com.jayptucker.heroesevolved.network.ClientScreenTintState;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.companion.PeterHome;
import com.jayptucker.heroesevolved.story.claire.ClaireHome;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.item.Item;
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

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * Out of lives in the End, in a real client (docs/the-living-seal.md, "Out of lives"): a friend going down on one knee and
 * then this player, from outside and in their own eyes; everyone down, and the Dragon throwing them all off the island; and
 * everyone down before Sylar, up to the blade. {@code -Pspent=knee,castoff,grasp,company} takes only those ({@code company} is
 * the last with Peter and Claire there); {@code -Pfriends=5} is how many others there are. Run:
 * {@code ./gradlew runClient --init-script tools/spent-preview.init.gradle}; photographs in
 * {@code build/spent-preview/screenshots/}. The friends are stand-ins the server doesn't tick, as ReckoningPreview's are.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class SpentPreview {
    private static final List<String> RUNS = new ArrayList<>();
    private static final TreeMap<Integer, Runnable> BEATS = new TreeMap<>();
    private static final List<ServerPlayer> FRIENDS = new ArrayList<>();
    private static final String[] NAMES = {"Hana", "Matt", "Ada", "Ben", "Cam"};
    private static final Item[][] WORN = {{Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS}, {Items.IRON_CHESTPLATE, Items.CHAINMAIL_LEGGINGS}, {Items.DIAMOND_CHESTPLATE, Items.IRON_LEGGINGS}, {Items.GOLDEN_CHESTPLATE, Items.LEATHER_LEGGINGS}, {Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS}};
    private static boolean started;
    private static int startup, age, run = -1, runAge;
    private static String capture;
    private static boolean planned;

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> PreviewQuiet.guard("spent", () -> task.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id))));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.spent")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            RUNS.addAll(List.of(System.getProperty("heroes.preview.spent.only", "knee,castoff,grasp,company").split(",")));
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(10);
            mc.options.guiScale().set(0);
            mc.options.fov().set(70);
            mc.resizeDisplay();
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(0D);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Spent-" + System.currentTimeMillis(),
                    new LevelSettings("Spent Preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(73, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++;
        if (age % 20 == 0) { ClientScreenTintState.clear(); mc.getToasts().clear(); }
        if (age == 104) server(PrologueService::skip);
        if (age == 110) next();
        if (run < 0 || run >= RUNS.size()) return;
        runAge++;
        String now = RUNS.get(run);
        boolean sylar = now.equals("grasp") || now.equals("company");
        if (runAge == 2) { mc.gui.getChat().clearMessages(true); server(p -> stage(p, sylar)); }
        if (runAge == 60) server(p -> { friends(p, !now.equals("company") ? Integer.getInteger("heroes.preview.spent.friends", 5) : 3); if (now.equals("company")) PreviewQuiet.report("SPENT_COMPANY " + PeterHome.summon(p) + " " + ClaireHome.summon(p)); });
        // (The last run's Dragon was in chunks nobody had loaded when this one's began: it comes back with them.)
        if (runAge == 58) server(p -> { var e = EndBattle.current(); for (var d : List.copyOf(p.serverLevel().getEntities(EntityType.ENDER_DRAGON, d -> e == null || d != e.dragon))) d.discard(); });
        // (Peter and Claire step in by themselves, and stand in the way.)
        if (!now.equals("company") && runAge > 62 && runAge % 5 == 0) server(p -> { for (var c : p.serverLevel().getEntitiesOfClass(com.jayptucker.heroesevolved.story.companion.CompanionEntity.class, p.getBoundingBox().inflate(90))) c.discard(); });
        if (runAge < 90) return;
        int t;
        switch (now) {
            case "knee" -> { t = runAge - 90; if (!planned) knee(mc); }
            case "castoff" -> {
                if (runAge == 90) server(p -> down(p, List.of(p), FRIENDS));
                t = CastOffFilm.playing() ? (int) CastOffFilm.t(0) : planned ? 10_000 + runAge : -1;
                if (!planned && t >= 0) castoff();
            }
            default -> {
                if (runAge == 90) server(p -> down(p, List.of(p), FRIENDS));
                t = LastCutFilm.playing() ? (int) LastCutClient.t(0) + 1000 : -1;
                // (Not the last run's, still playing.)
                if (!planned && t >= 0 && t < 900) grasp(now);
            }
        }
        if (!planned && runAge > 700) { PreviewQuiet.report("SPENT_" + now + " FAIL it never began"); PreviewQuiet.quit(); return; }
        while (!BEATS.isEmpty() && BEATS.firstKey() <= t) BEATS.pollFirstEntry().getValue().run();
        if (planned && BEATS.isEmpty() && capture == null) next();
    }

    private static void next() {
        run++;
        runAge = 0;
        planned = false;
        PreviewQuiet.thrownOff = run < RUNS.size() && RUNS.get(run).equals("castoff");
        TempestCamera.fix(null, null);
        Minecraft.getInstance().options.hideGui = false;
        Minecraft.getInstance().options.guiScale().set(0);
        Minecraft.getInstance().resizeDisplay();
        Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON);
        if (run >= RUNS.size()) PreviewQuiet.quit();
    }

    /** The End as it was, with its fight on: the Dragon's, or straight to Sylar. */
    private static void stage(ServerPlayer p, boolean sylar) {
        var server = p.getServer();
        CryoChamberService.release(p);
        for (ServerPlayer q : FRIENDS) q.remove(Entity.RemovalReason.DISCARDED);
        FRIENDS.clear();
        EndBattle.reset(server, false);
        PeterHome.reset(server);
        ClaireStory.reset(server);
        ClaireStory.storyDone(server);
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.TIME_MANIPULATION_ID));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.TIME_MANIPULATION_ID));
        PlayerProgressionService.setPowerLevel(p, 20);
        com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
        p.setGameMode(GameType.SURVIVAL);
        p.removeAllEffects();
        p.getInventory().clearContent();
        p.getInventory().add(new ItemStack(ModItems.HIRO_SWORD.get()));
        p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        var l = server.getLevel(Level.END);
        EndScenery.hold(l);
        p.teleportTo(l, 17, 72, 21, 0, 0);
        var f = l.getDragonFight();
        var a = (EndFightAccess) f;
        a.heroes$needsScan(false);
        a.heroes$dragonKilled(false);
        for (Entity entity : java.util.stream.StreamSupport.stream(l.getAllEntities().spliterator(), false).toList()) if (entity instanceof EnderDragon) entity.discard();
        EnderDragon dragon = EntityType.ENDER_DRAGON.create(l);
        dragon.setPos(.5, 89, .5);
        dragon.setDragonFight(f);
        a.heroes$dragonUUID(dragon.getUUID());
        l.addFreshEntity(dragon);
        var e = EndBattle.begin(dragon, List.of(p));
        // (Where they went in from: open ground.)
        e.data.home(p.getUUID(), new EndData.Home(Level.OVERWORLD, new Vec3(400.5, -60, 400.5), 30, 0));
        e.still(true);
        e.holdOff(1_000_000);
        if (sylar) { e.unmasked(new Vec3(0, 64, 0)); e.beginSylar(); e.holdOff(1_000_000); }
        p.teleportTo(l, 13.5, LastCut.top(l, new Vec3(13.5, 0, 13.5), 90, 40), 13.5, 135, 0);
    }

    private static void friends(ServerPlayer p, int many) {
        var e = EndBattle.current();
        for (int i = 0; i < many; i++) {
            ServerPlayer q = ReckoningPreview.friend(p, NAMES[i], ModAbilities.PYROKINESIS_ID);
            double x = 13.5 + new double[]{-3.6, -3.5, 1.5, 6, -6}[i], z = 13.5 + new double[]{-1.4, 2, 4.5, 2, -4}[i];
            q.moveTo(x, LastCut.top(e.level, new Vec3(x, 0, z), 90, 40), z, 120 + 25 * i, 0);
            q.setItemSlot(EquipmentSlot.CHEST, new ItemStack(WORN[i][0]));
            q.setItemSlot(EquipmentSlot.LEGS, new ItemStack(WORN[i][1]));
            PlayerProgressionService.setPowerLevel(q, 20);
            e.join(q);
            FRIENDS.add(q);
        }
        // (Peter and Claire fight on, but out of the picture.)
        if (many == 5) for (var c : e.level.getEntitiesOfClass(com.jayptucker.heroesevolved.story.companion.CompanionEntity.class, p.getBoundingBox().inflate(160))) c.teleportTo(-34.5, 66, 34.5);
        PreviewQuiet.report("SPENT_FRIENDS " + e.party.size() + " in the fight");
    }

    /** Each of them out of lives, as a last death leaves them. */
    @SafeVarargs private static void down(ServerPlayer host, List<ServerPlayer>... who) {
        for (List<ServerPlayer> list : who) for (ServerPlayer q : list) { BossLives.set(q, BossLives.Fight.FINALE, BossLives.MAX); Spent.fall(q); }
        PreviewQuiet.report("SPENT_DOWN " + EndBattle.dragonStatus());
    }

    private static Minecraft mc() { return Minecraft.getInstance(); }
    private static void on(int at, Runnable beat) { BEATS.merge(at, beat, (a, b) -> () -> { a.run(); b.run(); }); }
    private static void shot(int at, String name) { on(at, () -> capture = name); }
    private static void lens(int at, java.util.function.Supplier<Vec3[]> where) {
        on(at, () -> { Vec3[] w = where.get(); TempestCamera.fix(w == null ? null : w[0], w == null ? null : w[1]); if (w != null) Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK); });
    }
    private static Vec3[] by(Entity e, double side, double ahead, double up) {
        Vec3 look = Vec3.directionFromRotation(0, e.getYRot()), across = look.cross(new Vec3(0, 1, 0));
        // (On whichever side of them the ground doesn't rise between.)
        Vec3 from = null, at = e.position().add(0, .75, 0);
        for (double turn : new double[]{0, 25, -25, 50, -50, 75, -75, 180}) {
            Vec3 way = look.scale(ahead).add(across.scale(side)).yRot((float) Math.toRadians(turn));
            Vec3 lens = e.position().add(way.x, up, way.z);
            if (from == null) from = lens;
            if (e.level().clip(new net.minecraft.world.level.ClipContext(at.add(0, -.4, 0), lens, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, e)).getType() == net.minecraft.world.phys.HitResult.Type.MISS) { from = lens; break; }
        }
        return new Vec3[]{from, at};
    }

    /** A friend goes down, then this player: from beside them, among the rest, and in their own eyes. */
    private static void knee(Minecraft mc) {
        planned = true;
        mc.options.hideGui = true;
        on(2, () -> server(p -> down(p, List.of(FRIENDS.get(0)))));
        lens(3, () -> by(mc.level.getEntity(FRIENDS.get(0).getId()), 2.6, 1.6, 1.1));
        for (int at : new int[]{4, 9, 13, 20, 27, 40, 106, 118}) shot(at + 2, String.format(Locale.ROOT, "knee-a-%03d.png", at));
        lens(122, () -> by(mc.level.getEntity(FRIENDS.get(0).getId()), -5.5, 5, 2.4));
        shot(126, "knee-b-among-them.png");
        on(130, () -> server(p -> down(p, List.of(p))));
        lens(131, () -> { mc.options.setCameraType(CameraType.FIRST_PERSON); mc.options.hideGui = false; mc.options.guiScale().set(2); mc.resizeDisplay(); return null; });
        for (int at : new int[]{134, 139, 146, 158, 170, 200}) shot(at, String.format(Locale.ROOT, "knee-c-eyes-%03d.png", at));
        on(204, () -> server(p -> { BossLives.set(p, BossLives.Fight.FINALE, 2); }));
        for (int at : new int[]{209, 216, 222, 234}) shot(at, String.format(Locale.ROOT, "knee-d-up-%03d.png", at));
    }

    /** Everyone down: the Dragon's film from end to end, and home. */
    private static void castoff() {
        planned = true;
        int last = CastOffGeometry.SPEAKS + com.jayptucker.heroesevolved.story.dialogue.Speech.ticks(CastOff.line());
        for (int at : new int[]{4, 14, 26, 40, 54, CastOffGeometry.LANDS - 2, CastOffGeometry.LANDS + 3, CastOffGeometry.BOWS, CastOffGeometry.BOWS + 12, CastOffGeometry.SPEAKS + 10, last - 10})
            shot(at, String.format(Locale.ROOT, "off-a-%03d.png", at));
        for (int at : new int[]{4, 10, 16, 20, 23, 26, 29, 33, 37, 41, 46, 52, 58, 64, 70, 78, 86, 94, 102, 110, 118}) shot(last + at, String.format(Locale.ROOT, "off-b-%03d.png", at));
        // (The stand-ins can't be sent to another world: they are gone before it is time.)
        on(last + CastOffGeometry.BEATS + CastOffGeometry.HOME - 8, () -> server(p -> { for (ServerPlayer q : FRIENDS) q.remove(Entity.RemovalReason.DISCARDED); FRIENDS.clear(); }));
        int home = 10_000;
        on(home, () -> { int from = runAge; for (int at : new int[]{12, 24, 34, 44, 60, 90, 130}) shot(10_000 + from + at, String.format(Locale.ROOT, "off-c-home-%03d.png", at)); lens(10_000 + from + 26, () -> by(mc().player, 2.8, 2.4, 1.3)); lens(10_000 + from + 40, () -> { mc().options.setCameraType(CameraType.FIRST_PERSON); return null; }); });
        on(home + 1, () -> server(p -> PreviewQuiet.check("SPENT_HOME", p.level().dimension() == Level.OVERWORLD && BossLives.lost(p, BossLives.Fight.FINALE) == 0 && p.getInventory().contains(s -> s.is(ModItems.HIRO_SWORD.get())),
                "home at " + p.position() + " in " + p.level().dimension().location() + ", " + BossLives.lost(p, BossLives.Fight.FINALE) + " lives lost")));
    }

    /** Everyone down before Sylar: all of them in his hand, the blink, the blade, and the first of what follows. */
    private static void grasp(String tag) {
        planned = true;
        for (int u : new int[]{6, 20, 36, 48, 54, 62, 70, 74, 79, 81, 83, 85, 88, 91, 95, 100, 106, 114, 122, 130, 136, 144, 150, 156, 161})
            shot(1000 - GraspGeometry.GRASP + u, String.format(Locale.ROOT, "%s-a-%03d.png", tag, u));
        for (int at : new int[]{15, 17, 19, 21, 22, 24, 26, 28, 30, 33, 37, 45, 60, 90, 100, 120, 140, 156, 170, 190, 220}) shot(1000 + at, String.format(Locale.ROOT, "%s-b-%03d.png", tag, at));
        on(1000 + 20, () -> server(p -> PreviewQuiet.report("SPENT_CUT " + p.position() + " " + EndBattle.dragonStatus())));
    }

    @SubscribeEvent
    public static void frame(RenderFrameEvent.Post event) {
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

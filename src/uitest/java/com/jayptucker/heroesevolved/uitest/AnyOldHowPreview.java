package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.Loadout;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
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
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Not photographs to look at but a real game to break: each power in turn, every move and skill pressed in any order while the camera goes round
 * first person, behind and in front, so everything it draws is drawn, half finished, on top of everything else. A piece that throws is dropped and
 * logged by {@code SetPieceClient}, and a crash stops the run: read the log for {@code failed to draw}. What the server does with the same mess is
 * {@code newpower/AnyOldHowGameTests}. Run with {@code tools/anyhow-preview.init.gradle}, {@code -Ppowers=a,b} and {@code -Pseed=2}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class AnyOldHowPreview {
    private static final boolean ON = Boolean.getBoolean("heroes.preview.anyhow");
    private static final int EACH = Integer.getInteger("heroes.anyhow.ticks", 240);
    private static final List<ResourceLocation> POWERS = java.util.Arrays.stream(System.getProperty("heroes.anyhow.powers", "").split(",")).filter(s -> !s.isBlank()).map(ResourceLocation::parse)
            .map(r -> ResourceLocation.fromNamespaceAndPath("heroesevolved", r.getPath())).toList();
    private static final RandomSource ANY = RandomSource.create(Integer.getInteger("heroes.anyhow.seed", 1)), KEYS = RandomSource.create(Integer.getInteger("heroes.anyhow.seed", 1) + 99);
    private static final List<Mob> ABOUT = new ArrayList<>();
    private static final List<String> DOWN = new ArrayList<>();
    private static boolean started;
    private static int ticks, worldTicks;
    private static String pending;

    private static void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> { ServerPlayer p = server.getPlayerList().getPlayer(mc.player.getUUID()); if (p != null) action.accept(p); });
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!ON) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Anyhow-" + System.currentTimeMillis(),
                    new LevelSettings("Any old how", GameType.SURVIVAL, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen != null && !(mc.screen instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen)) mc.setScreen(null);
        mc.getToasts().clear();
        worldTicks++;
        if (worldTicks == 190) onServer(mc, com.jayptucker.heroesevolved.story.prologue.PrologueService::skip);
        if (worldTicks == 200) onServer(mc, com.jayptucker.heroesevolved.story.bunker.CryoChamberService::release);
        int at = worldTicks - 210;
        if (at < 0) return;
        int which = at / EACH, t = at % EACH;
        if (which >= POWERS.size()) { mc.options.keyUp.setDown(false); mc.options.keyJump.setDown(false); done(mc); return; }
        ResourceLocation power = POWERS.get(which);
        if (t == 0) { System.out.println("ANYHOW begins " + power.getPath()); onServer(mc, p -> begin(p, power, which)); return; }
        if (t < 20) return;
        mc.options.setCameraType(CameraType.values()[t / 25 % 3]);
        if (t % 5 == 0) { mc.options.keyUp.setDown(KEYS.nextInt(3) == 0); mc.options.keyJump.setDown(KEYS.nextInt(5) == 0); mc.options.keyShift.setDown(KEYS.nextInt(5) == 0); }
        if (t % 48 == 40) pending = power.getPath() + "-" + t + ".png";
        onServer(mc, p -> press(p, power, t));
    }

    /** Every piece, model or layer that threw wrote it in the log. */
    private static void done(Minecraft mc) {
        try {
            var broken = Files.readAllLines(mc.gameDirectory.toPath().resolve("logs/latest.log")).stream().filter(l -> l.contains("failed to draw") || l.contains("Not building!")).distinct().toList();
            PreviewQuiet.check("ANYHOW", broken.isEmpty(), "everything drew" + (broken.isEmpty() ? "" : ": " + broken.size() + " didn't, such as " + broken.getFirst()));
        } catch (java.io.IOException e) { PreviewQuiet.check("ANYHOW", false, "no log to read: " + e); }
        PreviewQuiet.quit();
    }

    private static void begin(ServerPlayer p, ResourceLocation power, int which) {
        for (String up : DOWN) AbilityUseService.releaseAction(p, up);
        DOWN.clear();
        PlayerAbilityService.removeAssignedAbility(p);
        var world = p.getServer().overworld();
        double x = 1500 + 120 * which;
        world.setChunkForced((int) x >> 4, 0, true);
        p.teleportTo(world, x + .5, -60, .5, 0, 5);
        world.setDayTime(which % 2 == 0 ? 6000 : 14500);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power));
        PlayerProgressionService.setPowerLevel(p, 30);
        List<String> nodes = new ArrayList<>();
        for (SkillCatalog.Node n : SkillCatalog.nodes(power.getPath())) if (!n.evolution() || !nodes.contains(n.rival()) && ANY.nextBoolean()) nodes.add(n.id());
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(power.toString(), new SkillTreeData.Build(30, Set.copyOf(nodes), Map.of(), 0)));
        com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
        ABOUT.forEach(net.minecraft.world.entity.Entity::discard); ABOUT.clear();
    }

    private static void press(ServerPlayer p, ResourceLocation power, int t) {
        p.setHealth(p.getMaxHealth());
        p.getFoodData().setFoodLevel(20);
        if (t % 10 == 0) { PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p)); CooldownService.clearAll(p); }
        ABOUT.removeIf(m -> !m.isAlive() || m.isRemoved() || m.distanceToSqr(p) > 900);
        while (ABOUT.size() < 5) {
            Mob foe = (ANY.nextInt(4) == 0 ? EntityType.COW : EntityType.PILLAGER).create(p.serverLevel());
            foe.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
            foe.getAttribute(Attributes.MAX_HEALTH).setBaseValue(60); foe.setHealth(60);
            double turn = ANY.nextDouble() * Math.PI * 2, far = 3 + ANY.nextInt(8);
            foe.moveTo(p.getX() + Math.cos(turn) * far, -60, p.getZ() + Math.sin(turn) * far, ANY.nextInt(360), 0);
            p.serverLevel().addFreshEntity(foe);
            ABOUT.add(foe);
        }
        if (ANY.nextInt(8) == 0) {
            Mob look = ABOUT.get(ANY.nextInt(ABOUT.size()));
            var way = look.getBoundingBox().getCenter().subtract(p.getEyePosition());
            p.connection.teleport(p.getX(), p.getY(), p.getZ(), (float) (Math.toDegrees(Math.atan2(way.z, way.x)) - 90), (float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
        }
        if (!DOWN.isEmpty() && ANY.nextInt(8) == 0) AbilityUseService.releaseAction(p, DOWN.remove(ANY.nextInt(DOWN.size())));
        switch (ANY.nextInt(9)) {
            case 0, 1 -> {
                List<Loadout.Entry> all = Loadout.available(p, power).stream().filter(e -> e.action() != null).toList();
                if (all.isEmpty()) return;
                String key = all.get(ANY.nextInt(ANY.nextBoolean() ? Math.min(5, all.size()) : all.size())).key();
                AbilityUseService.activateAction(p, key, false);
                if (ANY.nextInt(3) == 0) AbilityUseService.releaseAction(p, key); else if (!DOWN.contains(key)) DOWN.add(key);
            }
            case 2 -> FightingStyles.strikeInput(p, -1);
            case 3 -> { if (ANY.nextInt(3) == 0) FightingStyles.dodge(p, FightingStyles.Dodge.values()[ANY.nextInt(4)]); }
            default -> {}
        }
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent()); image.writeToFile(out);
        } catch (Exception ex) { throw new RuntimeException(ex); }
        pending = null;
    }
}

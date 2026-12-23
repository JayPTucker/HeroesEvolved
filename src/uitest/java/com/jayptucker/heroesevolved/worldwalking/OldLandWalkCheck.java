package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.Loadout;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Walks in the old land with a real client ({@code tools/old-land-walk-check.init.gradle}): a client moves its own body and
 * a game test has none, so this is the only place where both sides' answers about the ground meet. The old world is a
 * superflat one, four blocks thick over the void, and the new one is as it is made: each walk is begun some way downhill
 * from where the two were lined up, or at the edge of an island of the End, or somewhere in the Nether, with the forward
 * key held. After each they must be alive, unhurt, in the world, out of its ground and with ground of it under them.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class OldLandWalkCheck {
    private static final boolean ON = Boolean.getBoolean("heroes.preview.oldlandwalk");
    private static final int HILLS = Integer.getInteger("heroes.oldlandwalk.hills", 6), ENDS = Integer.getInteger("heroes.oldlandwalk.ends", 3), NETHERS = Integer.getInteger("heroes.oldlandwalk.nethers", 3);
    private static final String STEP = "worldwalking_step_aside";

    /** Where the grounds are lined up, where the walk begins, and which way it goes. */
    private record Place(BlockPos lined, BlockPos start, float yaw) {}
    private interface Finder { @Nullable Place find(ServerLevel level, RandomSource random); }
    private record Walked(String name, ResourceKey<Level> level, Finder finder, boolean longWalk, boolean quits) {}

    private static final List<Walked> WALKS = new ArrayList<>();
    private static final RandomSource RANDOM = RandomSource.create(20261222L);
    private static boolean started, busy;
    private static int startup, age, index = -1, phase, clock, tries;
    private static String capture, world;
    private static volatile String told = "";

    // What the server has seen of the walk going on; written on its thread and read on the client's.
    private static volatile Place place;
    private static volatile boolean ready, walking, over;
    private static volatile double lowest, clientLowest;
    private static volatile Vec3 began = Vec3.ZERO;
    private static volatile int walked;

    private static void server(java.util.function.Consumer<ServerPlayer> act) {
        var mc = Minecraft.getInstance();
        var s = mc.getSingleplayerServer();
        if (s == null || mc.player == null) return;
        var id = mc.player.getUUID();
        s.execute(() -> { ServerPlayer p = s.getPlayerList().getPlayer(id); if (p != null) PreviewQuiet.guard(index < 0 || index >= WALKS.size() ? "setting up" : WALKS.get(index).name, () -> act.accept(p)); });
    }

    // ---- Where

    private static int top(ServerLevel level, int x, int z) { level.getChunk(x >> 4, z >> 4); return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z); }
    private static boolean dry(ServerLevel level, BlockPos feet) {
        return level.getFluidState(feet.below()).isEmpty() && level.getFluidState(feet).isEmpty() && level.getBlockState(feet.below()).isCollisionShapeFullBlock(level, feet.below())
                && level.getBlockState(feet).getCollisionShape(level, feet).isEmpty() && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty();
    }
    /** A place on a hill and one {@code from} to {@code to} blocks lower within a walk of it; {@code into} a rise if the walk should end inside one. */
    private static Finder downhill(int from, int to, boolean into) {
        return (level, random) -> {
            for (int i = 0; i < 160; i++) {
                int x = random.nextInt(3000) - 1500, z = random.nextInt(3000) - 1500;
                BlockPos hill = new BlockPos(x, top(level, x, z), z);
                if (!dry(level, hill)) continue;
                for (int k = 0; k < 40; k++) {
                    double a = random.nextDouble() * Math.PI * 2, r = 8 + random.nextDouble() * 32;
                    int bx = x + (int) (Math.cos(a) * r), bz = z + (int) (Math.sin(a) * r);
                    BlockPos low = new BlockPos(bx, top(level, bx, bz), bz);
                    int down = hill.getY() - low.getY();
                    if (down < from || down > to || !dry(level, low)) continue;
                    float yaw = random.nextFloat() * 360;
                    if (!into) return new Place(hill, low, yaw);
                    for (int turn = 0; turn < 16; turn++) {
                        Vec3 way = Vec3.directionFromRotation(0, turn * 22.5F);
                        boolean rises = true;
                        for (int d = 12; d <= 26 && rises; d += 2) rises = top(level, bx + (int) (way.x * d), bz + (int) (way.z * d)) > hill.getY() + 4;
                        if (rises) return new Place(hill, low, turn * 22.5F);
                    }
                }
            }
            return null;
        };
    }
    /** The last ground of an island, facing out over the void. */
    private static @Nullable Place shore(ServerLevel level, RandomSource random) {
        for (int i = 0; i < 60; i++) {
            float yaw = random.nextFloat() * 360;
            Vec3 way = Vec3.directionFromRotation(0, yaw);
            BlockPos last = null;
            for (int d = 20; d < 220; d += 2) {
                int x = (int) (way.x * d), z = (int) (way.z * d), y = top(level, x, z);
                if (y > level.getMinBuildHeight() + 1) { BlockPos here = new BlockPos(x, y, z); if (dry(level, here)) last = here; continue; }
                if (last == null) continue;
                boolean clear = true;
                for (int on = 2; on < 34 && clear; on += 3) clear = top(level, (int) (way.x * (d + on)), (int) (way.z * (d + on))) <= level.getMinBuildHeight() + 1;
                if (clear) return new Place(last, last, yaw);
                last = null;
            }
        }
        return null;
    }
    private static @Nullable Place floor(ServerLevel level, RandomSource random) {
        for (int i = 0; i < 200; i++) {
            BlockPos at = new BlockPos(random.nextInt(1200) - 600, 100, random.nextInt(1200) - 600);
            level.getChunk(at);
            for (int y = 100; y > 34; y--) if (dry(level, at.atY(y)) && level.getBlockState(at.atY(y + 2)).isAir()) return new Place(at.atY(y), at.atY(y), random.nextFloat() * 360);
        }
        return null;
    }

    static {
        for (int i = 0; i < HILLS; i++) WALKS.add(new Walked("downhill" + i, NewWorld.WORLD, downhill(5, i % 3 == 2 ? 11 : 6, false), i % 2 == 1, false));
        for (int i = 0; i < ENDS; i++) WALKS.add(new Walked("end" + i, NewWorld.END, OldLandWalkCheck::shore, i % 2 == 1, false));
        for (int i = 0; i < NETHERS; i++) WALKS.add(new Walked("nether" + i, NewWorld.NETHER, OldLandWalkCheck::floor, i % 2 == 1, false));
        if (!Boolean.getBoolean("heroes.oldlandwalk.stays")) WALKS.add(new Walked("quits", NewWorld.WORLD, downhill(3, 6, true), true, true));
    }

    // ---- On the server

    private static String key(ServerPlayer p) {
        return Loadout.available(p, NewPowers.WORLDWALKING).stream().filter(e -> e.action().definition().id().getPath().equals(STEP)).map(Loadout.Entry::key).findFirst().orElse(STEP);
    }
    private static void put(ServerPlayer p, ServerLevel level, BlockPos at, float yaw) {
        level.getChunk(at);
        p.teleportTo(level, at.getX() + .5, at.getY(), at.getZ() + .5, yaw, 0);
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
    }
    private static void rested(ServerPlayer p) {
        p.setHealth(p.getMaxHealth()); p.getFoodData().setFoodLevel(20); p.clearFire();
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        CooldownService.clearAll(p);
        Shards.SHARDS.fill(p);
        Heartbeat.next(p, 100_000);
    }
    private static void press(ServerPlayer p) {
        rested(p);
        told = AbilityUseService.activateAction(p, key(p), false) == AbilityUseResult.SUCCESS ? "held" : "refused";
    }
    private static boolean overGround(ServerPlayer p) {
        BlockPos.MutableBlockPos at = p.blockPosition().mutable();
        while (at.getY() > p.level().getMinBuildHeight()) {
            at.move(0, -1, 0);
            if (!p.level().getBlockState(at).getCollisionShape(p.level(), at).isEmpty() || !p.level().getFluidState(at).isEmpty()) return true;
        }
        return false;
    }
    /** Every tick of the walk, from the server's side of it. */
    private static void watch(ServerPlayer p) {
        boolean now = Walk.walking(p);
        if (now && !walking) { began = p.position(); lowest = clientLowest = p.getY(); }
        if (now) { walked++; lowest = Math.min(lowest, p.getY()); }
        else if (walking) over = true;
        walking = now;
    }
    private static void judge(ServerPlayer p, Walked w) {
        Vec3 at = p.position();
        String line = String.format(Locale.ROOT, "%s: walked %d ticks, %.1f blocks along; lowest %.1f from where it began (client %.1f); now %.1f %.1f %.1f in %s, health %.1f, begun at %.1f %.1f %.1f", w.name, walked, at.subtract(began).horizontalDistance(),
                lowest - began.y, clientLowest - began.y, at.x, at.y, at.z, p.level().dimension().location(), p.getHealth(), began.x, began.y, began.z);
        boolean flat = w.level.equals(NewWorld.WORLD);
        PreviewQuiet.check("OLD_LAND", p.isAlive() && p.getHealth() >= p.getMaxHealth() - .01 && at.y >= p.level().getMinBuildHeight() && p.level().noCollision(p) && overGround(p)
                && p.level().dimension().equals(w.level) && (!flat || lowest > began.y - 2), line);
    }

    /** Whatever hurts them, and when, so a walk that ends badly says why. */
    @SubscribeEvent public static void hurt(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post event) {
        if (!ON || !(event.getEntity() instanceof ServerPlayer p)) return;
        PreviewQuiet.report(String.format(Locale.ROOT, "OLD_LAND hurt: %s %.1f by %s%s at %.1f %.1f %.1f, %s, burning %d, fell %.1f, step %d tick %d", index < 0 || index >= WALKS.size() ? "-" : WALKS.get(index).name, event.getNewDamage(), event.getSource().getMsgId(),
                event.getSource().getEntity() == null ? "" : " of " + event.getSource().getEntity().getType().toShortString(), p.getX(), p.getY(), p.getZ(), Walk.walking(p) ? "walking" : "not walking", p.getRemainingFireTicks(), p.fallDistance, phase, clock));
    }

    // ---- The client's side of it

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!ON || busy) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            HeroesEvolvedConfig.COMMON.prologueEnabled.set(false);
            HeroesEvolvedConfig.COMMON.bunkerEnabled.set(false);
            mc.options.renderDistance().set(8);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            for (var rule : List.of(GameRules.RULE_DAYLIGHT, GameRules.RULE_DOMOBSPAWNING, GameRules.RULE_WEATHER_CYCLE)) rules.getRule(rule).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("OldLand-" + System.currentTimeMillis(), new LevelSettings("Old land", GameType.SURVIVAL, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(73L, false, false), access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        // Opening a world with its own dimensions again asks first: go on.
        if (world != null && mc.level == null && mc.screen != null)
            for (var child : mc.screen.children())
                if (child instanceof net.minecraft.client.gui.components.AbstractWidget w && (w.getMessage().getString().contains("Proceed") || w.getMessage().getString().contains("I know what"))) { w.onClick(w.getX() + 1, w.getY() + 1); break; }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen != null && !(mc.screen instanceof net.minecraft.client.gui.screens.DeathScreen)) mc.setScreen(null);
        if (++age < 100) return;
        mc.getToasts().clear();
        if (age == 104) server(p -> {
            CryoChamberService.release(p);
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(NewPowers.WORLDWALKING).unlock(NewPowers.WORLDWALKING));
            p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(NewPowers.WORLDWALKING));
            PlayerProgressionService.setPowerLevel(p, 12);
        });
        if (age < 140) return;
        if (index < 0) { index = 0; phase = 0; clock = 0; }
        if (index >= WALKS.size()) return;
        // Whoever a walk has killed gets up again before the next.
        if (phase == 0 && mc.player.isDeadOrDying()) { if (age % 20 == 0) mc.player.respawn(); clock = 0; return; }
        Walked w = WALKS.get(index);
        clock++;
        switch (phase) {
            case 0 -> {
                if (clock == 1) {
                    ready = walking = over = false; walked = 0; place = null; tries = 0; lowest = clientLowest = 0;
                    server(p -> {
                        ServerLevel level = p.getServer().getLevel(w.level);
                        Place found = level == null ? null : w.finder.find(level, RANDOM);
                        if (found == null) { PreviewQuiet.report("OLD_LAND FAIL " + w.name + ": nowhere like that was found"); over = true; return; }
                        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(NewPowers.WORLDWALKING.toString(), new SkillTreeData.Build(12, w.longWalk ? Set.of("worldwalking_long_walk") : Set.of(), Map.of(), 0)));
                        com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
                        OldLand.forget(p);
                        rested(p);
                        put(p, level, found.lined, found.yaw);
                        place = found;
                    });
                }
                if (over) { next(); return; }
                if (place != null && clock > 30) go(1);
            }
            // The two grounds are lined up on the hill.
            case 1 -> {
                if (clock % 10 == 1) server(p -> { OldLand.use(p); ready = OldLand.snapshot(p, p.blockPosition()) != null; });
                if (ready) { ready = false; server(p -> put(p, p.serverLevel(), place.start, place.yaw)); go(2); }
                else if (clock > 1800) { PreviewQuiet.report("OLD_LAND FAIL " + w.name + ": the old land never came: " + WorldwalkingPreviewLink.searching()); next(); }
            }
            // And known down here too.
            case 2 -> {
                if (clock % 10 == 1) server(p -> { OldLand.use(p); ready = OldLand.snapshot(p, p.blockPosition()) != null; });
                if (ready && clock > 30 || clock > 900) { server(OldLandWalkCheck::press); go(3); }
            }
            // Held until they are in it.
            case 3 -> {
                server(OldLandWalkCheck::watch);
                if (walking) { server(p -> AbilityUseService.releaseAction(p, key(p))); mc.options.keyUp.setDown(true); mc.options.keySprint.setDown(index % 2 == 0); go(4); }
                else if (clock == 24) server(p -> AbilityUseService.releaseAction(p, key(p)));
                else if (clock > 80) {
                    if (++tries < 8) { go(2); return; }
                    PreviewQuiet.report("OLD_LAND FAIL " + w.name + ": they never went in (" + told + "): " + place);
                    next();
                }
            }
            case 4 -> {
                clientLowest = Math.min(clientLowest, mc.player.getY());
                server(OldLandWalkCheck::watch);
                mc.options.keyJump.setDown(clock % 23 < 2);
                if (clock == 40) capture = w.name + "-walking.png";
                if (w.quits && clock == 60) { keys(mc, false); quit(mc, w); return; }
                if (over) { keys(mc, false); go(5); }
                else if (clock > 500) { PreviewQuiet.report("OLD_LAND FAIL " + w.name + ": the walk never ended"); keys(mc, false); next(); }
            }
            // Down to the ground, however far that is, and a moment on it.
            case 5 -> {
                if (clock < 60 || !mc.player.onGround() && clock < 300) return;
                if (clock % 20 != 0) return;
                capture = w.name + "-after.png";
                server(p -> judge(p, w));
                go(6);
            }
            case 6 -> { if (clock > 6) next(); }
            // The world is open again.
            case 7 -> {
                if (clock < 60) return;
                server(p -> { PreviewQuiet.check("OLD_LAND", !Walk.walking(p), w.name + ": nobody walks after a world is opened"); judge(p, w); });
                capture = w.name + "-after.png";
                go(6);
            }
            default -> {}
        }
    }
    private static void keys(Minecraft mc, boolean down) { mc.options.keyUp.setDown(down); mc.options.keySprint.setDown(down); mc.options.keyJump.setDown(down); }
    private static void go(int to) { phase = to; clock = 0; }
    private static void next() {
        phase = 0; clock = 0;
        if (++index >= WALKS.size()) { PreviewQuiet.report("OLD_LAND " + WALKS.size() + " walks done"); PreviewQuiet.quit(); }
    }

    /** Save and Quit in the middle of a walk, inside a hill, and back in again. */
    private static void quit(Minecraft mc, Walked w) {
        busy = true;
        var s = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        try {
            s.submit(() -> {
                ServerPlayer p = s.getPlayerList().getPlayer(id);
                boolean inside = p != null && p.level().getBlockState(p.blockPosition().above()).isSolidRender(p.level(), p.blockPosition().above());
                PreviewQuiet.report("OLD_LAND " + w.name + ": left the world " + (p == null ? "without them" : (Walk.walking(p) ? "walking, " : "not walking, ") + (inside ? "inside a hill" : "in the open") + " at " + p.position()));
            }).get();
        } catch (Exception e) { PreviewQuiet.report("OLD_LAND FAIL " + w.name + ": " + e); }
        world = s.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize().getFileName().toString();
        mc.level.disconnect();
        mc.disconnect(new GenericMessageScreen(Component.translatable("menu.savingLevel")));
        mc.setScreen(new TitleScreen());
        busy = false;
        go(7);
        mc.createWorldOpenFlows().openWorld(world, () -> PreviewQuiet.report("OLD_LAND FAIL the world didn't open again"));
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if (!ON || capture == null) return;
        var mc = Minecraft.getInstance();
        var path = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Files.createDirectories(path.getParent());
            image.writeToFile(path);
        } catch (Exception e) { PreviewQuiet.report("OLD_LAND could not photograph " + capture + ": " + e); }
        finally { capture = null; }
    }
}

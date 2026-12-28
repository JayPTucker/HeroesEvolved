package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.town.TownPlan;
import com.jayptucker.heroesevolved.town.TownScenes;
import com.jayptucker.heroesevolved.town.TownStructure;
import com.jayptucker.heroesevolved.village.Growth;
import com.jayptucker.heroesevolved.village.Rebuild;
import com.jayptucker.heroesevolved.village.VillageMemory;
import com.jayptucker.heroesevolved.village.Villages;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Real generated towns of the new world: the nearest ones to a few far-apart spots, each from the air, from the green,
 * down main street and a side street, in the hall's lobby, at its landmark, a house it builds on
 * an empty lot, and its welcome sign; then the first town's people ({@link TownScenes}): its counters, a talk and a trade
 * at one, and an officer on the street and shooting; and each town's next lane. Run with
 * {@code ./gradlew runClient --init-script tools/town-preview.init.gradle [-Ptowns=2] [-Pseed=...] [-Ponly=lobby]}; shots land in
 * {@code build/town-preview/screenshots/}, and each town prints a {@code TOWN} line with what it holds.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class TownPreview {
    private static final long SEED = Long.getLong("heroes.preview.towns.seed", 20261221L);
    private static final int RETRIES = 90;

    private interface Step { boolean run(Minecraft mc, ServerPlayer p); }

    private record Shot(String name) {}

    private static final List<Object> SCRIPT = new ArrayList<>();
    private static final AtomicInteger STATE = new AtomicInteger();   // 0 idle, 1 running, 2 done, 3 not yet
    private static boolean started, built;
    private static int ticks, age, index, waitUntil, retries, photos, expected, failures;
    private static String pending;

    private static BlockPos found;
    private static TownPlan plan;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.towns"); }

    private static void fail(String why) { failures++; System.out.println("TOWN FAIL " + why); }

    // ------------------------------------------------------------------
    // The script
    // ------------------------------------------------------------------

    private static void build() {
        BlockPos[] from = {BlockPos.ZERO, new BlockPos(3000, 0, 1500), new BlockPos(-3000, 0, 2500), new BlockPos(1500, 0, -4000)};
        for (int i = 0; i < Integer.getInteger("heroes.preview.towns.count", 2); i++) {
            BlockPos near = from[i % from.length];
            String n = String.valueOf(i + 1);
            SCRIPT.add((Step) (mc, p) -> find(p, near));
            SCRIPT.add(20);
            SCRIPT.add((Step) (mc, p) -> arrived(p));
            SCRIPT.add((Step) (mc, p) -> board(p));
            if ("lobby".equals(System.getProperty("heroes.preview.towns.only"))) { SCRIPT.add(100); hall(n); continue; }
            shot(n + "-1-air", 160, (l, b) -> look(l, 60, 62, 46, 0, 0, -8));
            shot(n + "-2-above", 60, (l, b) -> look(l, 1, 105, 0, 0, 0, 0));
            shot(n + "-3-green", 60, (l, b) -> look(l, 10, 5, 6, 0, 8, -30));
            shot(n + "-4-main-street", 40, (l, b) -> look(l, -26, 2, 0, 30, 3, 1));
            shot(n + "-5-main-street-back", 40, (l, b) -> look(l, 62, 6, 1, 0, 4, 0));
            shot(n + "-6-side-street", 60, (l, b) -> side(l));
            shot(n + "-7-landmark", 60, (l, b) -> landmark(l));
            hall(n);
            shot(n + "-9-edge", 60, (l, b) -> look(l, -96, 14, 40, -30, 2, 4));
            SCRIPT.add((Step) (mc, p) -> grow(p));
            shot(n + "-a-new-house", 60, (l, b) -> house());
            shot(n + "-b-welcome", 60, (l, b) -> welcome());
            if (i == 0) people();
            SCRIPT.add((Step) (mc, p) -> { TownScenes.lane(p, plan); return true; });
            SCRIPT.add(40);
            shot(n + "-c-lane", 80, (l, b) -> TownScenes.laneView(l, plan));
        }
    }

    /** The hall's lobby: from the doors, its two walls of signs, each wall read close to, and back from the stairs. */
    private static void hall(String n) {
        shot(n + "-8-lobby", 60, (l, b) -> lobby(l, 0, 1.7, 4.4, 0, 1.4, -4));
        shot(n + "-8b-lobby-left", 30, (l, b) -> lobby(l, 1.5, 1.7, 1.5, -4, 1.4, -2));
        shot(n + "-8c-lobby-right", 30, (l, b) -> lobby(l, -1.5, 1.7, 1, 4, 1.6, -1));
        shot(n + "-8d-list", 30, (l, b) -> lobby(l, -.6, 1.7, -2, -4, 1.5, -2));
        shot(n + "-8e-plans", 30, (l, b) -> lobby(l, .6, 1.7, -2, 4, 2, -2));
        shot(n + "-8f-lobby-from-the-stairs", 30, (l, b) -> lobby(l, 0, 2.2, -4.5, 0, 1.2, 4));
    }

    /** The first town's people: a keeper at the counter, what they say, what they sell, an officer on the beat and one shooting. */
    private static void people() {
        String[] shops = {"grocer", "books", "hardware", "pharmacy", "butcher", "tailor"};
        SCRIPT.add((Step) (mc, p) -> { TownScenes.staff(p, plan); return true; });
        for (String shop : shops) shot("p-1-" + shop, 50, (l, b) -> TownScenes.counter(l, plan, shop));
        SCRIPT.add((Step) (mc, p) -> TownScenes.talk(p, plan));
        SCRIPT.add(70);
        SCRIPT.add(new Shot("p-2-greeting"));
        expected++;
        SCRIPT.add((Step) (mc, p) -> TownScenes.reply(p, TownScenes.BUY));
        SCRIPT.add(60);
        SCRIPT.add(new Shot("p-3-where-to-buy"));
        expected++;
        SCRIPT.add((Step) (mc, p) -> TownScenes.reply(p, null));
        SCRIPT.add(50);
        SCRIPT.add(new Shot("p-4-the-way"));
        expected++;
        SCRIPT.add((Step) (mc, p) -> TownScenes.shop(p));
        SCRIPT.add(30);
        SCRIPT.add(new Shot("p-5-trade"));
        expected++;
        SCRIPT.add((Step) (mc, p) -> { p.closeContainer(); p.setGameMode(GameType.SPECTATOR); return true; });
        shot("p-6-officer", 30, (l, b) -> TownScenes.officer(l, plan));
        SCRIPT.add((Step) (mc, p) -> TownScenes.zombie(p));
        for (int k = 0; k < 3; k++) { SCRIPT.add(k == 0 ? 26 : 8); SCRIPT.add(new Shot("p-7-shooting-" + k)); expected++; }
    }

    private interface Aim { Vec3[] at(ServerLevel level, BlockPos bell); }

    private static void shot(String name, int wait, Aim aim) {
        SCRIPT.add((Step) (mc, p) -> {
            if (plan == null) return true;
            Vec3[] v = aim.at(p.serverLevel(), plan.bell());
            p.teleportTo(p.serverLevel(), v[0].x, v[0].y, v[0].z, 0, 60);
            mc.execute(() -> TempestCamera.fix(v[0], v[1]));
            return true;
        });
        SCRIPT.add(wait);
        SCRIPT.add(new Shot(name));
        expected++;
    }

    /** A camera at {@code u, v} in the town's own frame, {@code up} over the ground at the middle, looking at another such spot. */
    private static Vec3[] look(ServerLevel level, double u, double up, double v, double u2, double up2, double v2) {
        int ground = plan.lots().getFirst().ground() + 1;
        return new Vec3[] {spot(u, v, ground + up), spot(u2, v2, ground + up2)};
    }

    /** In the hall's lobby, from the cell its board is measured from: {@code x} to the right of whoever has just come in, {@code z} toward the doors. */
    private static Vec3[] lobby(ServerLevel level, double x, double up, double z, double x2, double up2, double z2) {
        var board = VillageMemory.of(level, Villages.bell(level, plan.bell().atY(plan.lots().getFirst().ground() + 2))).board();
        Direction out = board.facing(), right = out.getCounterClockWise();
        Vec3 o = Vec3.atBottomCenterOf(board.origin());
        return new Vec3[] {o.add(right.getStepX() * x + out.getStepX() * z, up, right.getStepZ() * x + out.getStepZ() * z),
                o.add(right.getStepX() * x2 + out.getStepX() * z2, up2, right.getStepZ() * x2 + out.getStepZ() * z2)};
    }

    private static Vec3 spot(double u, double v, double y) {
        BlockPos at = plan.at((int) Math.round(u), (int) Math.round(v));
        return new Vec3(at.getX() + .5, y, at.getZ() + .5);
    }

    private static Vec3[] side(ServerLevel level) {
        TownPlan.Street arm = plan.streets().get(1);
        int near = arm.from() >= 0 ? arm.from() : arm.to(), far = arm.from() >= 0 ? arm.to() : arm.from();
        return new Vec3[] {spot(arm.line(), near, arm.height(near) / 2.0 + 3), spot(arm.line(), far, arm.height(far) / 2.0 + 3)};
    }

    private static Vec3[] landmark(ServerLevel level) {
        TownPlan.Lot lot = plan.lots().stream().filter(l -> l.design() != null && l.design().id().startsWith("landmarks/")).findFirst().orElse(plan.lots().get(1));
        var r = lot.rect();
        int u = (r.u0() + r.u1()) / 2, v = (r.v0() + r.v1()) / 2;
        return new Vec3[] {spot(u, v > 0 ? v - 40 : v + 40, lot.ground() + 14), spot(u, v, lot.ground() + 8)};
    }

    private static TownPlan.Site lot;
    /** Where it built with no lot to build on. */
    private static BlockPos outside;

    /** A spectator discovers nothing: the town is remembered and counted here, as when a player walks in. */
    private static boolean board(ServerPlayer p) {
        if (plan == null) return true;
        ServerLevel level = p.serverLevel();
        BlockPos bell = Villages.bell(level, plan.bell().atY(plan.lots().getFirst().ground() + 2));
        if (!level.isPositionEntityTicking(bell)) return false;
        var v = VillageMemory.of(level, bell);
        com.jayptucker.heroesevolved.village.Settlers.consider(level, v);
        com.jayptucker.heroesevolved.village.Projects.consider(level, v);
        if (v.board() == null) fail("no board in the hall");
        return true;
    }

    /** The town builds a house on one of its empty lots, now. */
    private static boolean grow(ServerPlayer p) {
        if (plan == null) return true;
        ServerLevel level = p.serverLevel();
        BlockPos bell = Villages.bell(level, plan.bell().atY(plan.lots().getFirst().ground() + 2));
        var v = VillageMemory.of(level, bell);
        System.out.println("TOWN village " + v.name() + ", board " + (v.board() == null ? "none" : v.board().origin().toShortString()) + ", people " + v.people().people());
        var site = Growth.grow(level, v);
        if (Rebuild.laying(level, bell) != null) {   // it has no empty lots to begin with, so first comes a lane with some
            System.out.println("TOWN lays a lane first");
            Rebuild.hurry(level, Rebuild.laying(level, bell), 1_000_000);
            plan = TownStructure.planAt(level, bell);
            site = Growth.grow(level, v);
        }
        BlockPos stands = site == null ? null : site.center();
        lot = site == null ? null : plan.vacant().stream().filter(s -> s.box().isInside(stands.atY(s.box().minY()))).findFirst().orElse(null);
        outside = null;
        if (lot == null && (site == null || !plan.vacant().isEmpty())) { fail("no house on an empty lot: " + (site == null ? "no room" : site.center().toShortString())); return true; }
        if (lot == null) System.out.println("TOWN has no lots and no room for a lane: builds outside at " + (outside = site.center()).toShortString());
        Rebuild.hurry(level, site, 1_000_000);
        return true;
    }

    /** From across the street of the lot it built on. */
    private static Vec3[] house() {
        if (outside != null) { Vec3 middle = Vec3.atCenterOf(outside); return new Vec3[] {middle.add(16, 14, 16), middle.add(0, 3, 0)}; }
        TownPlan.Site at = lot == null ? plan.vacant().getFirst() : lot;
        Direction street = at.turn().rotate(Direction.NORTH);
        Vec3 middle = Vec3.atCenterOf(at.box().getCenter());
        return new Vec3[] {middle.add(street.getStepX() * 15 + street.getStepZ() * 10, 13, street.getStepZ() * 15 + street.getStepX() * 10), middle.add(0, 3, 0)};
    }

    private static Vec3[] welcome() {
        TownPlan.Welcome w = plan.welcomes().getFirst();
        Vec3 sign = Vec3.atCenterOf(w.sign(1));
        Direction out = w.facing(), side = out.getClockWise();
        return new Vec3[] {sign.add(out.getStepX() * 4 + side.getStepX(), .6, out.getStepZ() * 4 + side.getStepZ()), sign};
    }

    private static boolean find(ServerPlayer p, BlockPos near) {
        ServerLevel level = NewWorld.world(p.getServer());
        found = null;
        plan = null;
        var holder = level.registryAccess().registryOrThrow(Registries.STRUCTURE).getHolderOrThrow(TownStructure.TOWN);
        long t = System.nanoTime();
        var at = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(holder), near, 60, false);
        System.out.println("TOWN search took " + (System.nanoTime() - t) / 1_000_000 + " ms");
        if (at == null) { fail("no town within reach of " + near.toShortString()); return true; }
        found = at.getFirst();
        System.out.println("TOWN found at " + found.toShortString() + ", " + (int) Math.sqrt(found.distToLowCornerSqr(near.getX(), found.getY(), near.getZ())) + " blocks from " + near.toShortString());
        p.teleportTo(level, found.getX() + .5, 160, found.getZ() + .5, 0, 60);
        return true;
    }

    /** Waits for the town's middle to generate, and says what the town holds. */
    private static boolean arrived(ServerPlayer p) {
        if (found == null) return true;
        ServerLevel level = p.serverLevel();
        if (!level.isPositionEntityTicking(found.atY(64))) return false;
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, found.getX(), found.getZ());
        plan = TownStructure.planAt(level, new BlockPos(found.getX() + 8, top, found.getZ() + 8));
        if (plan == null) { fail("no plan at " + found.toShortString()); return true; }
        StringBuilder out = new StringBuilder("TOWN biome ").append(level.getBiome(found.atY(top)).unwrapKey().map(k -> k.location().getPath()).orElse("?"));
        for (TownPlan.Street s : plan.streets())
            out.append(s.main() ? "\nTOWN  main " : "\nTOWN  side at " + s.line() + " ").append(s.from()).append("..").append(s.to()).append(" heights ")
                    .append(s.height(s.from()) / 2.0).append(" to ").append(s.height(s.to()) / 2.0);
        for (TownPlan.Lot l : plan.lots()) out.append("\nTOWN  lot ").append(l.rect()).append(" y ").append(l.ground()).append(" ").append(l.design() == null ? "vacant" : l.design().id());
        System.out.println(out);
        int villagers = level.getEntitiesOfClass(net.minecraft.world.entity.npc.AbstractVillager.class, new net.minecraft.world.phys.AABB(found).inflate(120)).size();
        System.out.println("TOWN villagers loaded: " + villagers);
        BlockPos bell = plan.bell();
        boolean rings = false;
        int ground = plan.lots().getFirst().ground();
        for (int y = ground; y < ground + 8; y++) rings |= level.getBlockState(bell.atY(y)).is(net.minecraft.world.level.block.Blocks.BELL);
        if (!rings) fail("no bell where the plan says it hangs: " + bell.toShortString());
        return true;
    }

    // ------------------------------------------------------------------
    // Running it
    // ------------------------------------------------------------------

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Towns-" + System.currentTimeMillis(),
                    new LevelSettings("Towns preview", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(SEED, true, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        if (age == 104) { server.execute(() -> PrologueService.skip(server.getPlayerList().getPlayer(id))); return; }
        if (age == 110) {
            server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                CryoChamberService.release(p);
                p.setGameMode(GameType.SPECTATOR);
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 20 * 3000, 0, false, false));
                server.overworld().setDayTime(3_000);
                server.overworld().setWeatherParameters(24000, 0, false, false);
            });
            mc.options.hideGui = true;
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            mc.options.renderDistance().set(12);
            return;
        }
        if (age < 160) return;
        if (!built) { build(); built = true; }
        if (age < waitUntil || pending != null) return;
        if (index >= SCRIPT.size()) {
            System.out.println("TOWNS_RESULT " + (failures == 0 && photos >= expected ? "PASS" : "FAIL") + ": " + photos + " photos, " + failures + " failures");
            if (failures > 0 || photos < expected) PreviewQuiet.report("TOWNS FAIL " + failures + " failures, " + photos + " photos");
            PreviewQuiet.quit();
            index = Integer.MAX_VALUE;
            return;
        }
        if (index == Integer.MAX_VALUE) return;
        Object item = SCRIPT.get(index);
        if (item instanceof Integer n) { waitUntil = age + n; index++; return; }
        if (item instanceof Shot s) { pending = "town-" + s.name() + ".png"; index++; return; }
        Step step = (Step) item;
        switch (STATE.get()) {
            case 0 -> {
                STATE.set(1);
                server.execute(() -> {
                    try { STATE.set(step.run(mc, server.getPlayerList().getPlayer(id)) ? 2 : 3); }
                    catch (RuntimeException error) { error.printStackTrace(); fail("step " + index + " threw " + error); STATE.set(2); }
                });
            }
            case 2 -> { STATE.set(0); retries = 0; index++; }
            case 3 -> {
                STATE.set(0);
                waitUntil = age + 10;
                if (++retries > RETRIES) { fail("timed out at step " + index); retries = 0; index++; }
            }
            default -> { }
        }
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (!on() || pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path dir = mc.gameDirectory.toPath().resolve("screenshots");
            Files.createDirectories(dir);
            image.writeToFile(dir.resolve(pending));
            System.out.println("TOWN_CAPTURE " + pending);
            photos++;
        } catch (Exception error) {
            System.out.println("TOWN capture failed: " + error);
        }
        pending = null;
        waitUntil = age + 4;
    }
}

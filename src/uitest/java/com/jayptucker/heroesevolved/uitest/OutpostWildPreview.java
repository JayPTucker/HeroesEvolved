package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.flare.FlareWatch;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.MeridianGuard;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.time.intro.city.CityAudit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The Bureau's places as the new world really generates them: the nearest relay stations and Noondays to a few far-apart
 * spots, each compared with its drawing block by block ({@code WILD} lines in the log), photographed from the air and the
 * road, a relay station's map in the hand; then Noonday's guards, and the countdown as its finder sees it. Run with
 * {@code ./gradlew runClient --init-script tools/outpost-preview.init.gradle -Pwild [-Pseed=...]}; shots land in
 * {@code build/outpost-wild-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class OutpostWildPreview {
    private static final long SEED = Long.getLong("heroes.preview.outposts.seed", 20261221L);
    private interface Step { boolean run(Minecraft mc, ServerPlayer p); }
    private record Shot(String name) {}

    private static final List<Object> SCRIPT = new ArrayList<>();
    private static final AtomicInteger STATE = new AtomicInteger();   // 0 idle, 1 running, 2 done, 3 not yet
    private static boolean started, built;
    private static int ticks, age, index, waitUntil, retries, photos, expected, failures;
    private static String pending;
    private static BlockPos found;
    private static PoolElementStructurePiece piece;
    private static String drawing;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.outposts.wild"); }
    private static void fail(String why) { failures++; System.out.println("WILD FAIL " + why); }

    private static void build() {
        BlockPos[] from = {BlockPos.ZERO, new BlockPos(3000, 0, 1500), new BlockPos(-3000, 0, 2500)};
        for (int i = 0; i < 3; i++) {
            String n = "relay-" + (i + 1);
            visit(OutpostStructure.RELAY, from[i]);
            shot(n + "-air", 140, 46, 30, -26, 11, 12, 10);
            shot(n + "-road", 50, 5, 3, -22, 11, 12, 10);
            if (i == 0) {
                SCRIPT.add((Step) (mc, p) -> map(p));
                SCRIPT.add(60);
                shown("relay-1-map");
                SCRIPT.add((Step) (mc, p) -> { p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); return true; });
            }
        }
        for (int i = 0; i < 3; i++) {
            String n = "noonday-" + (i + 1);
            visit(OutpostStructure.NOONDAY, from[i]);
            shot(n + "-air", 160, 88, 50, -44, 20, 6, 32);
            shot(n + "-road", 60, 20.5, 4, -34, 20.5, 12, 30);
            shot(n + "-back", 60, -24, 26, 92, 20, 6, 40);
        }
        // The last one's gate and hall, with its guards, and then the readings.
        SCRIPT.add((Step) (mc, p) -> guards(p));
        shot("guards-gate", 40, 14, 3, -2.5, 21, 2, 6);
        shot("guards-lobby", 40, 9, 2.8, 25.6, 17, 1.8, 29);
        shot("guards-hall", 40, 14.5, -11.5, 6, 21, -14, 14);
        SCRIPT.add((Step) (mc, p) -> { mc.options.hideGui = false; mc.execute(() -> TempestCamera.fix(null, null)); Vec3 at = spot(20.5, -15, 11.2); p.teleportTo(p.serverLevel(), at.x, at.y, at.z, yaw(0), 20); return true; });
        SCRIPT.add(20);
        SCRIPT.add((Step) (mc, p) -> { FlareWatch.found(p); return true; });
        SCRIPT.add(45);
        shown("countdown-found");
        SCRIPT.add(430);
        shown("countdown-line");
        // Far enough back to see past the desk, at nothing Jade names.
        SCRIPT.add((Step) (mc, p) -> { Vec3 at = spot(20.5, 1, -20); p.teleportTo(p.serverLevel(), at.x, at.y, at.z, yaw(0), -10); return true; });
        SCRIPT.add(60);
        shown("countdown-outside");
        // The trees its lot cut through: what is left of them falls by itself, ten minutes of it here in a few seconds.
        SCRIPT.add((Step) (mc, p) -> { loose(p.serverLevel(), "at first"); p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);   // nothing falls round a spectator
            p.serverLevel().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_RANDOMTICKING).set(400, p.getServer()); return true; });
        SCRIPT.add(120);
        SCRIPT.add((Step) (mc, p) -> { p.serverLevel().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_RANDOMTICKING).set(3, p.getServer()); if (loose(p.serverLevel(), "ten minutes on") > 0) fail("leaves of trees it cut still hang there"); return true; });
        shown("countdown-leaves-fallen");
        SCRIPT.add((Step) (mc, p) -> { FlareWatch.hitsIn(p.getServer(), 5 * 3_600_000L); return true; });
        SCRIPT.add(30);
        shown("countdown-last-day");
    }

    private static void visit(ResourceKey<Structure> which, BlockPos near) {
        SCRIPT.add((Step) (mc, p) -> {
            ServerLevel level = NewWorld.world(p.getServer());
            piece = null;
            long t = System.nanoTime();
            found = OutpostStructure.nearest(level, which, near);
            if (found == null) { fail("no " + which.location().getPath() + " within reach of " + near.toShortString()); return true; }
            System.out.println("WILD " + which.location().getPath() + " at " + found.toShortString() + ", " + (int) Math.sqrt(found.distToLowCornerSqr(near.getX(), found.getY(), near.getZ()))
                    + " blocks from " + near.toShortString() + ", found in " + (System.nanoTime() - t) / 1_000_000 + " ms");
            p.teleportTo(level, found.getX() + .5, 170, found.getZ() + .5, 0, 60);
            return true;
        });
        SCRIPT.add(30);
        SCRIPT.add((Step) (mc, p) -> {
            if (found == null) return true;
            ServerLevel level = p.serverLevel();
            if (!level.isPositionEntityTicking(found.atY(64))) return false;
            var start = level.structureManager().getStructureAt(found.atY(level.getMinBuildHeight()), level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(which));
            if (!start.isValid()) start = level.structureManager().startsForStructure(new net.minecraft.world.level.ChunkPos(found), s -> s == level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(which)).stream().findFirst().orElse(start);
            if (!start.isValid()) { fail("no start at " + found.toShortString()); return true; }
            piece = (PoolElementStructurePiece) start.getPieces().stream().filter(x -> x instanceof PoolElementStructurePiece).findFirst().orElseThrow();
            drawing = piece.getElement().toString().replaceAll(".*outpost/([a-z_]+).*", "$1");
            var b = piece.getBoundingBox();
            for (int x = b.minX() - 14 >> 4; x <= b.maxX() + 14 >> 4; x++) for (int z = b.minZ() - 14 >> 4; z <= b.maxZ() + 14 >> 4; z++) if (!level.isPositionEntityTicking(new BlockPos(x << 4, 64, z << 4))) return false;
            compare(level);
            return true;
        });
    }

    private static int layer() { return Blueprint.load("outpost/" + drawing).anchorY; }

    /** Drawing coordinates, up from its ground layer, to the world. */
    private static Vec3 spot(double x, double y, double z) {
        return StructureTemplate.transform(new Vec3(x, y + layer(), z), Mirror.NONE, piece.getRotation(), BlockPos.ZERO).add(Vec3.atLowerCornerOf(piece.getPosition()));
    }
    private static float yaw(float drawn) { return drawn + switch (piece.getRotation()) { case NONE -> 0; case CLOCKWISE_90 -> 90; case CLOCKWISE_180 -> 180; case COUNTERCLOCKWISE_90 -> -90; }; }

    /** What stands there that isn't what was drawn, what hangs in the air, and how the land meets it. */
    private static void compare(ServerLevel level) {
        Map<String, Integer> wrong = new LinkedHashMap<>();
        Map<String, BlockPos> first = new LinkedHashMap<>();
        java.util.Set<BlockPos> drawn = new java.util.HashSet<>();
        for (Blueprint.Cell cell : Blueprint.load("outpost/" + drawing).cells()) {
            BlockPos at = StructureTemplate.transform(cell.offset().above(layer()), Mirror.NONE, piece.getRotation(), BlockPos.ZERO).offset(piece.getPosition());
            drawn.add(at);
            BlockState is = level.getBlockState(at);
            // A big tree turns the soil round it to podzol, whoever drew it.
            if (is.is(cell.state().getBlock()) || is.is(net.minecraft.world.level.block.Blocks.PODZOL) && cell.state().is(net.minecraft.tags.BlockTags.DIRT) || cell.state().isAir() && (is.isAir() || is.is(net.minecraft.world.level.block.Blocks.SNOW))) continue;
            String what = is.getBlock().getDescriptionId().replace("block.minecraft.", "") + " instead of " + cell.state().getBlock().getDescriptionId().replace("block.minecraft.", "");
            wrong.merge(what, 1, Integer::sum);
            first.putIfAbsent(what, cell.offset());
        }
        var b = piece.getBoundingBox();
        int ground = piece.getPosition().getY() + layer();
        System.out.println("WILD " + drawing + " turned " + piece.getRotation() + ", ground " + ground + ", biome " + level.getBiome(found.atY(ground)).unwrapKey().map(k -> k.location().getPath()).orElse("?"));
        wrong.forEach((what, n) -> fail(drawing + ": " + what + " x" + n + ", first at " + first.get(what).toShortString()));
        CityAudit.run(level, b.minX(), b.minY() + 1, b.minZ(), b.maxX(), b.maxY(), b.maxZ(), true).found().forEach((kind, places) -> {
            // The caves round its cellars are the land's own, and dark.
            List<BlockPos> ours = places.stream().filter(drawn::contains).toList();
            if (!ours.isEmpty()) fail(drawing + ": " + kind + " x" + ours.size() + " at " + ours.stream().limit(4).map(BlockPos::toShortString).toList());
        });
        // The lip of the land round it: a step of more than three between one column and the next, within six blocks.
        int cliffs = 0, water = 0;
        for (int x = b.minX() - 6; x <= b.maxX() + 6; x++) for (int z = b.minZ() - 6; z <= b.maxZ() + 6; z++) {
            if (x >= b.minX() && x <= b.maxX() && z >= b.minZ() && z <= b.maxZ()) continue;
            int here = com.jayptucker.heroesevolved.town.TownGround.surface(level.getLevel(), x, z), next = com.jayptucker.heroesevolved.town.TownGround.surface(level.getLevel(), x + 1, z);
            if (Math.abs(here - next) > 3 && (x + 1 < b.minX() || x + 1 > b.maxX())) cliffs++;
            if (!level.getFluidState(new BlockPos(x, ground + 1, z)).isEmpty()) water++;
        }
        System.out.println("WILD  round it: " + cliffs + " steep steps, " + water + " wet columns; guards " + level.getEntitiesOfClass(MeridianGuard.class, AABB.of(b)).size());
        if (drawing.equals("noonday") && level.getEntitiesOfClass(MeridianGuard.class, AABB.of(b).inflate(4)).size() < 8) fail("too few guards at Noonday");
    }

    /** How many leaves round it have no trunk in reach any more. */
    private static int loose(ServerLevel level, String when) {
        var b = piece.getBoundingBox().inflatedBy(8);
        int n = 0;
        for (BlockPos at : BlockPos.betweenClosed(b.minX(), piece.getPosition().getY() + layer(), b.minZ(), b.maxX(), b.maxY() + 8, b.maxZ())) {
            BlockState s = level.getBlockState(at);
            if (s.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock && !s.getValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT)
                    && s.getValue(net.minecraft.world.level.block.LeavesBlock.DISTANCE) == 7) n++;
        }
        System.out.println("WILD  loose leaves " + when + ": " + n);
        return n;
    }

    /** What a relay station's chest gives: the map, in the hand. */
    private static boolean map(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        long t = System.nanoTime();
        var items = level.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "chests/relay_findings")))
                .getRandomItems(new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(found)).create(LootContextParamSets.CHEST), 5);
        System.out.println("WILD a relay station's chest opened in " + (System.nanoTime() - t) / 1_000_000 + " ms: " + items);
        ItemStack map = items.stream().filter(s -> s.is(Items.FILLED_MAP)).findFirst().orElse(ItemStack.EMPTY);
        var marks = map.get(DataComponents.MAP_DECORATIONS);
        if (map.isEmpty() || marks == null || marks.decorations().isEmpty()) { fail("the map leads nowhere: " + items); return true; }
        var to = marks.decorations().values().iterator().next();
        System.out.println("WILD its map marks Noonday at " + (int) to.x() + ", " + (int) to.z() + ", " + (int) Math.hypot(to.x() - found.getX(), to.z() - found.getZ()) + " blocks off");
        p.setGameMode(GameType.CREATIVE);
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        p.setItemInHand(InteractionHand.MAIN_HAND, map);
        Minecraft.getInstance().execute(() -> { Minecraft.getInstance().options.hideGui = false; TempestCamera.fix(null, null); });
        Vec3 at = spot(5, 3, -14);
        p.teleportTo(level, at.x, at.y, at.z, yaw(0), 30);
        return true;
    }

    private static boolean guards(ServerPlayer p) {
        p.setGameMode(GameType.SPECTATOR);
        Minecraft.getInstance().execute(() -> Minecraft.getInstance().options.hideGui = true);
        return true;
    }

    private static void shown(String name) { SCRIPT.add(new Shot(name)); expected++; }

    private static void shot(String name, int wait, double x, double y, double z, double lx, double ly, double lz) {
        SCRIPT.add((Step) (mc, p) -> {
            if (piece == null) return true;
            p.setGameMode(GameType.SPECTATOR);
            Vec3 eye = spot(x, y, z), look = spot(lx, ly, lz);
            p.teleportTo(p.serverLevel(), eye.x, eye.y, eye.z, 0, 60);
            mc.execute(() -> { mc.options.hideGui = true; TempestCamera.fix(eye, look); });
            return true;
        });
        SCRIPT.add(wait);
        shown(name);
    }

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
            mc.createWorldOpenFlows().createFreshLevel("Outposts-" + System.currentTimeMillis(),
                    new LevelSettings("Outposts preview", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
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
        if (index == Integer.MAX_VALUE) return;
        if (index >= SCRIPT.size()) {
            System.out.println("WILD_RESULT " + (failures == 0 && photos >= expected ? "PASS" : "FAIL") + ": " + photos + " photos, " + failures + " failures");
            if (failures > 0 || photos < expected) PreviewQuiet.report("WILD FAIL " + failures + " failures, " + photos + " of " + expected + " photos");
            PreviewQuiet.quit();
            index = Integer.MAX_VALUE;
            return;
        }
        Object item = SCRIPT.get(index);
        if (item instanceof Integer n) { waitUntil = age + n; index++; return; }
        if (item instanceof Shot s) { pending = "wild-" + s.name() + ".png"; index++; return; }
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
                if (++retries > 90) { fail("timed out at step " + index); retries = 0; index++; }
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
            System.out.println("WILD_CAPTURE " + pending);
            photos++;
        } catch (Exception error) { fail("capture: " + error); }
        pending = null;
        waitUntil = age + 4;
    }
}

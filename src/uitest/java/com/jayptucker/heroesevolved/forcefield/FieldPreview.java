package com.jayptucker.heroesevolved.forcefield;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.combo.TrueBlue;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.forcefield.FieldGeometry.Shape;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.reborn.NoonStage;
import com.jayptucker.heroesevolved.reborn.QuestWalls;
import com.jayptucker.heroesevolved.reborn.ShipStage;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Force fields where they really stand: somebody's own round a house in the new world (shutting, standing by day and night, from
 * inside, every level, True Blue going through it, its page), and the walls round the ship and Noonday.
 * {@code ./gradlew runClient --init-script tools/field-preview.init.gradle [-Pparts=shut,look,levels,beam,page,ship,noonday]};
 * shots land in {@code build/field-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class FieldPreview {
    private interface Step { boolean run(Minecraft mc, ServerPlayer p); }
    private record Shot(String name) {}
    private static final List<Object> SCRIPT = new ArrayList<>();
    private static final AtomicInteger STATE = new AtomicInteger();   // 0 idle, 1 running, 2 done, 3 not yet
    private static final Set<String> PARTS = Set.of(System.getProperty("heroes.preview.field.parts", "shut,look,levels,beam,page,ship,noonday").split(","));
    private static final long DAY = 4500, DUSK = 12_600, NIGHT = 17_500;
    private static boolean started;
    private static int ticks, age, index, waitUntil, retries, expected, taken, failures;
    private static String pending;
    /** Where the generator stands, and the last beam's other half. */
    private static BlockPos at;
    private static ServerPlayer other;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.field"); }
    private static void fail(String why) { failures++; System.out.println("FIELD FAIL " + why); }
    private static void run(Step s) { SCRIPT.add(s); }
    private static void then(Consumer<ServerPlayer> s) { SCRIPT.add((Step) (mc, p) -> { s.accept(p); return true; }); }
    private static void wait(int n) { SCRIPT.add(n); }
    private static void shot(String name) { SCRIPT.add(new Shot(name)); expected++; }
    private static void time(long t) { then(p -> p.getServer().overworld().setDayTime(t)); }
    private static ServerLevel world(ServerPlayer p) { return NewWorld.world(p.getServer()); }
    private static ForceFieldGeneratorBlockEntity generator(ServerPlayer p) { return (ForceFieldGeneratorBlockEntity) world(p).getBlockEntity(at); }

    private interface View { Vec3[] of(ServerPlayer p); }
    private static void view(View v) { run((mc, p) -> { Vec3[] to = v.of(p); mc.execute(() -> { TempestCamera.fix(to[0], to[1]); mc.options.hideGui = true; mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); }); return true; }); }
    private static void eyes(boolean hud) { run((mc, p) -> { mc.execute(() -> { TempestCamera.fix(null, null); mc.options.hideGui = !hud; mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON); }); return true; }); }
    /** Never under the ground, whatever the hill there does. */
    private static Vec3 above(ServerPlayer p, Vec3 eye, double least) {
        world(p).getChunk(BlockPos.containing(eye));
        int y = world(p).getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(eye.x), Mth.floor(eye.z));
        return new Vec3(eye.x, Math.max(eye.y, y + least), eye.z);
    }
    /** From {@code out} blocks beyond its wall, {@code turn} degrees round and {@code up} high, looking at a place {@code to} above the generator. */
    private static View from(double out, double turn, double up, double to) {
        return p -> { Shape s = generator(p).shape(); double a = Math.toRadians(turn), d = s.r() + out; Vec3 c = Vec3.atCenterOf(at); return new Vec3[] {above(p, c.add(Math.sin(a) * d, up, Math.cos(a) * d), 1.6), c.add(0, to, 0)}; };
    }

    private static void build() {
        if (List.of("shut", "look", "levels", "beam", "page").stream().anyMatch(PARTS::contains)) base();
        if (PARTS.contains("ship")) ship();
        if (PARTS.contains("noonday")) noonday();
    }

    private static BlockPos flat(ServerLevel w) {
        var gen = w.getChunkSource().getGenerator();
        var random = w.getChunkSource().randomState();
        BlockPos best = null;
        int least = 99;
        for (int i = 0; i < 600; i++) {
            double a = i * 2.4, d = 260 + i * 6;
            int x = (int) (Math.cos(a) * d), z = (int) (Math.sin(a) * d), lo = 999, hi = -999;
            for (int k = 0; k < 9; k++) {
                int h = gen.getBaseHeight(x + (k % 3 - 1) * 20, z + (k / 3 - 1) * 20, Heightmap.Types.WORLD_SURFACE_WG, w, random);
                lo = Math.min(lo, h); hi = Math.max(hi, h);
            }
            var biome = w.getUncachedNoiseBiome(x >> 2, hi >> 2, z >> 2);
            boolean open = biome.is(net.minecraft.world.level.biome.Biomes.PLAINS) || biome.is(net.minecraft.world.level.biome.Biomes.SUNFLOWER_PLAINS) || biome.is(net.minecraft.world.level.biome.Biomes.MEADOW);
            if (lo > w.getSeaLevel() + 1 && open && hi - lo < least) { least = hi - lo; best = new BlockPos(x, hi, z); if (least < 4) break; }
        }
        return best;
    }

    private static void base() {
        run((mc, p) -> {
            p.setGameMode(GameType.CREATIVE); p.getAbilities().flying = true; p.onUpdateAbilities();
            at = flat(world(p));
            if (at == null) { fail("no flat open ground"); at = new BlockPos(300, 90, 300); }
            p.teleportTo(world(p), at.getX(), at.getY() + 12, at.getZ(), 0, 40);
            System.out.println("FIELD at " + at.toShortString());
            return true;
        });
        run((mc, p) -> { for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) if (!p.serverLevel().isPositionEntityTicking(p.blockPosition().offset(x * 16, 0, z * 16))) return false; return true; });
        then(p -> {
            ServerLevel w = world(p);
            Blueprint house = Blueprint.load("village_town_house_1");
            BlockPos by = w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.offset(-3, 0, 2));
            house.place(w, by.below(), Rotation.NONE);
            at = w.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.offset(3, 0, -3));
            w.setBlock(at, ModBlocks.FORCE_FIELD_GENERATOR.get().defaultBlockState(), 3);
            generator(p).on(false);
            generator(p).owned(new UUID(7, 7), "Mara");
            generator(p).fill(50_000_000);
            p.teleportTo(w, at.getX() + 3, at.getY(), at.getZ() - 3, 45, 10);
        });
        time(DAY);
        wait(80);
        if (PARTS.contains("shut")) {
            view(p -> { Vec3 c = Vec3.atCenterOf(at); return new Vec3[] {c.add(1.5, .9, -2.0), c}; }); wait(6); shot("block-off");
            view(from(11, 215, 5, 2)); wait(10); shot("shut-0");
            then(p -> generator(p).on(true)); wait(8); shot("shut-8"); wait(8); shot("shut-16"); wait(8); shot("shut-24"); wait(8); shot("shut-32"); wait(12); shot("shut-44");
            view(p -> { Vec3 c = Vec3.atCenterOf(at); return new Vec3[] {c.add(1.5, .9, -2.0), c}; }); wait(6); shot("block-on");
        } else { then(p -> generator(p).on(true)); wait(50); }
        if (PARTS.contains("look")) {
            view(from(9, 200, 3, 2)); wait(6); shot("look-day");
            view(from(1.6, 200, 1.2, 1.2)); wait(6); shot("look-near");
            view(p -> { Vec3 c = Vec3.atCenterOf(at); return new Vec3[] {c.add(-1, 1.2, -2), c.add(4, 4, -12)}; }); wait(6); shot("look-inside");
            view(from(7, 200, 3, 2)); then(p -> { Shape s = generator(p).shape(); for (int i = 0; i < 3; i++) generator(p).field().rings(s.surface(Vec3.atCenterOf(at).add(-4 + i * 3, 2 + i, -8), 0), .4F + .3F * i); }); wait(5); shot("look-rings-5"); wait(6); shot("look-rings-11"); wait(8); shot("look-rings-19");
            time(DUSK); view(from(9, 200, 3, 2)); wait(20); shot("look-dusk");
            time(NIGHT); wait(30); shot("look-night");
            view(p -> { Vec3 c = Vec3.atCenterOf(at); return new Vec3[] {c.add(-1, 1.2, -2), c.add(4, 4, -12)}; }); wait(6); shot("look-inside-night");
            time(DAY); wait(20);
        }
        if (PARTS.contains("levels")) {
            for (int n = 2; n <= 5; n++) {
                int level = n;
                then(p -> generator(p).setLevel(level)); wait(60);
                view(from(8 + 3 * n, 205, 4 + 2 * n, 2)); wait(6); shot("level-" + n);
                if (n == 5) { time(NIGHT); wait(30); shot("level-5-night"); view(from(2, 205, 1.5, 3)); wait(6); shot("level-5-near-night"); time(DAY); wait(20); shot("level-5-near"); }
            }
        }
        if (PARTS.contains("beam")) {
            then(p -> { generator(p).setLevel(3); generator(p).reach(2); }); wait(60);
            beam("beam", DAY); wait(20);
            then(p -> generator(p).mended()); wait(60);
            beam("beam-night", NIGHT);
            then(p -> { generator(p).mended(); }); time(DAY); wait(60);
        }
        if (PARTS.contains("page")) {
            then(p -> { WorldwalkingPreviewLink.alone(); other = null; generator(p).owned(p.getUUID(), p.getGameProfile().getName()); generator(p).setLevel(2); generator(p).fill(12_500_000); p.setGameMode(GameType.SURVIVAL); p.getInventory().add(new ItemStack(ModItems.FIELD_COIL.get(), 3)); p.teleportTo(world(p), at.getX() + .5, at.getY(), at.getZ() - 1.5, 0, 30); });
            wait(50);
            eyes(true); then(p -> PacketDistributor.sendToPlayer(p, generator(p).screen(p, com.jayptucker.heroesevolved.network.FieldScreenPayload.OPENS))); wait(14); shot("page");
            then(p -> FieldActions.press(p, new com.jayptucker.heroesevolved.network.FieldActionPayload(at, com.jayptucker.heroesevolved.network.FieldActionPayload.What.UPGRADE, 0))); wait(12); shot("page-upgraded");
            run((mc, p) -> { mc.execute(() -> mc.setScreen(null)); return true; }); wait(6);
            then(p -> { p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(ModItems.FORCE_FIELD_GENERATOR.get())); p.setGameMode(GameType.CREATIVE); }); wait(20); shot("held");
        }
    }

    /** The two of them in front of it, side by side, from the clasp to the tear. */
    private static void beam(String name, long time) {
        time(time);
        then(p -> {
            WorldwalkingPreviewLink.alone();
            ServerLevel w = world(p);
            Shape s = generator(p).shape();
            w.getEntitiesOfClass(net.minecraft.world.entity.animal.Animal.class, s.box().inflate(40)).forEach(net.minecraft.world.entity.Entity::discard);
            Vec3 c = Vec3.atCenterOf(at), a = c.add(0, 0, -(s.r() + 9));
            p.setGameMode(GameType.SURVIVAL);
            p.setInvulnerable(true);
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(NewPowers.AURORA));
            a = new Vec3(a.x, w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(a.x), Mth.floor(a.z)), a.z);
            p.teleportTo(w, a.x, a.y, a.z, 0, 0);
            p.moveTo(a.x, a.y, a.z, 0, 0); p.setYHeadRot(0); p.setYBodyRot(0);
            other = WorldwalkingPreviewLink.other(w, a.add(1.4, 0, 0), 0, "Sol", NewPowers.SUNBORN, new UUID(3, 11));
        });
        wait(20);
        then(p -> { p.moveTo(p.getX(), p.getY(), p.getZ(), 0, -3); p.connection.teleport(p.getX(), p.getY(), p.getZ(), 0, -3); TrueBlue.Pair pair = new TrueBlue.Pair(p, other); TrueBlue.start(pair); });
        view(p -> { Shape s = generator(p).shape(); Vec3 c = Vec3.atCenterOf(at); return new Vec3[] {above(p, c.add(-14, 4, -(s.r() + 11)), 2), c.add(1, 3.2, -s.r() + 2)}; });
        int was = 0;
        for (int t : new int[] {20, 34, 40, 46, 52, 58, 64, 70, 74, 78, 84, 92}) { wait(t - was); was = t; shot(name + "-" + t); }
        wait(60);
    }

    /** Both quest places belong to the story, which begins once somebody has really come down in the new world. */
    private static void landed() {
        run((mc, p) -> com.jayptucker.heroesevolved.town.FirstTown.ready(world(p)));
        then(p -> {
            com.jayptucker.heroesevolved.story.companion.PeterStage.crossed(p.getServer());
            System.out.println("FIELD " + com.jayptucker.heroesevolved.newworld.NewWorldAdmin.crossNow(p));
            p.getServer().getCommands().performPrefixedCommand(p.getServer().createCommandSourceStack(), "heroesevolved newworld land");
        });
        run((mc, p) -> !com.jayptucker.heroesevolved.newworld.Landfall.falling(p) && p.level() == world(p));
    }
    private static void ship() {
        landed();
        time(DAY);
        then(p -> { p.setGameMode(GameType.CREATIVE); ShipStage.start(p); });
        run((mc, p) -> ship(p) != null && ship(p).level() == p.serverLevel());
        wait(160);
        then(p -> System.out.println("FIELD ship " + ship(p).shape() + " " + ship(p).state() + " " + QuestWalls.SHIP.describe(p.getServer())));
        view(p -> place(p, ship(p).shape(), 30, 215, 26)); wait(60); shot("ship-day");
        view(p -> new Vec3[] {ShipStage.at(-52, 14, -20), ShipStage.at(10, 8, 12)}); wait(30); shot("ship-bow");
        time(NIGHT); wait(30); shot("ship-bow-night"); view(p -> place(p, ship(p).shape(), 30, 215, 26)); wait(40); shot("ship-night"); time(DAY);
        // Aurora by herself, up against it; then both.
        then(p -> { p.setGameMode(GameType.SURVIVAL); p.setInvulnerable(true); ShipStage.put(p, -25, 6, 11.5, -90); ShipStage.unmet(p); });
        eyes(true); wait(16); shot("ship-alone");
        then(p -> { p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.Animal.class, p.getBoundingBox().inflate(50)).forEach(net.minecraft.world.entity.Entity::discard);
            ShipStage.put(p, -25, 6, 11.5, -90);
            other = WorldwalkingPreviewLink.other(p.serverLevel(), p.position(), -90, "Sol", NewPowers.SUNBORN, new UUID(3, 11));
            other.tickCount = 100; ShipStage.put(other, -25, 6, 13, -90); });
        wait(70); shot("ship-both");
        then(p -> { ShipStage.put(p, -34, 6, 11.5, -90); ShipStage.put(other, -34, 6, 13, -90); });
        view(p -> new Vec3[] {above(p, ShipStage.at(-46, 9, -2), 3), ShipStage.at(-20, 7, 13)}); wait(20);
        then(p -> { TrueBlue.Pair pair = TrueBlue.match(p, other); if (pair == null) fail("the ship's wall doesn't teach them"); TrueBlue.start(new TrueBlue.Pair(p, other)); });
        int was = 0;
        for (int t : new int[] {30, 38, 44, 50, 54, 58, 64, 72, 90}) { wait(t - was); was = t; shot("ship-beam-" + t); }
        then(p -> { System.out.println("FIELD ship " + QuestWalls.SHIP.describe(p.getServer())); if (!QuestWalls.SHIP.torn(p.getServer())) fail("the beam didn't tear the ship's wall"); });
    }
    /** Until the land round the camera has come and been drawn, or {@code most} ticks have gone by. */
    private static void drawn(int most) {
        int[] left = {most};
        run((mc, p) -> {
            if (--left[0] < 0) { System.out.println("FIELD the land never came"); return true; }
            Vec3 at = mc.gameRenderer.getMainCamera().getPosition();
            for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) if (mc.level == null || !mc.level.getChunkSource().hasChunk((Mth.floor(at.x) >> 4) + x, (Mth.floor(at.z) >> 4) + z)) return false;
            return mc.levelRenderer.hasRenderedAllSections();
        });
    }
    private static StoryField ship(ServerPlayer p) { return StoryField.of(QuestWalls.SHIP); }
    /** From outside a long one: {@code out} blocks beyond its corner. */
    private static Vec3[] place(ServerPlayer p, Shape s, double out, double turn, double up) {
        double a = Math.toRadians(turn);
        Vec3 way = new Vec3(Math.sin(a), 0, Math.cos(a)), on = s.surface(s.centre().add(way.scale(s.across())), out);
        return new Vec3[] {above(p, new Vec3(on.x, s.centre().y - s.half().y + up, on.z), 2), s.centre()};
    }

    private static void noonday() {
        landed();
        time(DAY);
        then(p -> { p.setGameMode(GameType.CREATIVE); NoonStage.start(p); NoonStage.outside(p, 20.5, -46); });
        run((mc, p) -> StoryField.of(QuestWalls.NOONDAY) != null);
        wait(160);
        then(p -> { StoryField f = StoryField.of(QuestWalls.NOONDAY); System.out.println("FIELD noonday " + f.shape() + " " + f.state() + " " + QuestWalls.NOONDAY.describe(p.getServer())); });
        View far = p -> place(p, StoryField.of(QuestWalls.NOONDAY).shape(), 34, 205, 20);
        view(far); wait(20); drawn(500); wait(20); shot("noonday-day");
        view(p -> new Vec3[] {above(p, NoonStage.at(world(p), 30, 30, -58), 8), NoonStage.at(world(p), 20.5, 28, 10)}); wait(20); drawn(400); shot("noonday-gate");
        then(p -> NoonStage.outside(p, 20.5, -30)); eyes(false); wait(20); drawn(400); shot("noonday-near");
        time(NIGHT); view(p -> new Vec3[] {above(p, NoonStage.at(world(p), 30, 30, -58), 8), NoonStage.at(world(p), 20.5, 28, 10)}); wait(30); drawn(400); shot("noonday-night"); time(DAY);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            mc.options.gamma().set(.5);
            mc.options.renderDistance().set(8);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Field-" + System.currentTimeMillis(),
                    new LevelSettings("Force field preview", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(Long.getLong("heroes.preview.field.seed", 20261221L), true, false),
                    access -> access.registryOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        mc.getToasts().clear();
        age++;
        // (Somebody nobody plays is never sent what they carry.)
        if (other != null) com.jayptucker.heroesevolved.client.ClientReserves.update(new com.jayptucker.heroesevolved.network.ReserveStatePayload(other.getId(), NewPowers.SUNBORN.getPath(), 1000, 1000, 0, 0, NewPowers.growth(30), 0, 0));
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        if (age == 60) {
            server.execute(() -> {
                ServerPlayer p = server.getPlayerList().getPlayer(id);
                com.jayptucker.heroesevolved.story.prologue.PrologueService.skip(p);
                com.jayptucker.heroesevolved.story.bunker.CryoChamberService.release(p);
                p.setGameMode(GameType.CREATIVE);
            });
            build();
            waitUntil = age + 40;
            return;
        }
        if (age < 60 || age < waitUntil || pending != null) return;
        while (true) {
            if (index >= SCRIPT.size()) {
                if (index++ == SCRIPT.size()) {
                    System.out.println("FIELD took " + taken + " of " + expected + ", " + failures + " failure(s)");
                    if (failures > 0 || taken < expected) PreviewQuiet.report("FIELD FAIL " + failures + " failure(s), " + taken + " of " + expected + " shots");
                    PreviewQuiet.quit();
                }
                return;
            }
            Object next = SCRIPT.get(index);
            if (next instanceof Integer n) { index++; waitUntil = age + n; if (n > 0) return; continue; }
            if (next instanceof Shot s) { index++; pending = s.name; return; }
            Step step = (Step) next;
            if (STATE.get() == 0) {
                STATE.set(1);
                server.execute(() -> {
                    boolean done = true;
                    try { done = step.run(mc, server.getPlayerList().getPlayer(id)); } catch (RuntimeException error) { fail("step " + index + ": " + error); error.printStackTrace(); }
                    STATE.set(done ? 2 : 3);
                });
                return;
            }
            if (STATE.get() == 1) return;
            if (STATE.getAndSet(0) == 3 && ++retries < 900) { waitUntil = age + 2; return; }
            index++;
        }
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (!on() || pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path dir = mc.gameDirectory.toPath().resolve("screenshots");
            Files.createDirectories(dir);
            image.writeToFile(dir.resolve(pending + ".png"));
            taken++;
            System.out.println("FIELD_CAPTURE " + pending);
        } catch (Exception error) { PreviewQuiet.report("FIELD FAIL capture: " + error); }
        pending = null;
    }
}

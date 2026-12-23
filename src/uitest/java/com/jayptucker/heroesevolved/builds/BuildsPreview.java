package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.effects.setpiece.BuildArt;
import com.jayptucker.heroesevolved.client.hole.DriftFilm;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.network.ClientScreenTintState;
import com.jayptucker.heroesevolved.newworld.LandingSpots;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.WorldOptions;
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
 * Builds from the old world (docs/falling-builds.md), tried with the towns' own buildings. Two scenes, each its own run of
 * about a minute: {@code -Pscene=space} marks one with its box and shows them all adrift; {@code -Pscene=fall} brings one
 * down in the new world, from the side, then its wreck from near, above and afar ({@code -Ptown=shops/hotel} for another).
 * {@code ./gradlew runClient --init-script tools/builds-preview.init.gradle -Pscene=fall}; photographs in
 * {@code build/builds-preview-<scene>/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class BuildsPreview {
    private static final List<String> TOWN = List.of("houses/porch_house_blue", "shops/hotel", "civic/church", "landmarks/observatory", "houses/foursquare_tan", "civic/town_hall",
            "landmarks/water_tower", "shops/diner", "houses/rowhouse_red", "houses/bungalow_brick", "shops/books", "civic/police_station", "landmarks/radio_telescope", "houses/walkup_tan", "shops/garage");
    private static final int[] SPACE = {10, 24, 46, 66, 78, 96, 120, 134, 146, 160, 178, 187, 195};
    /** Ticks from the start of the fall. */
    private static final int[] FALL = {34, 62, 80, 94, 108, 124, 145, 163, 173, 179, 183, 189, 198, 212};
    private static final boolean SPACE_SCENE = !"fall".equals(System.getProperty("heroes.preview.builds.scene"));

    private static boolean started, done;
    private static int startup, age, shots, settled = -1;
    private static volatile BuildFalls.Fall fall;
    private static volatile Vec3 land;
    private static volatile BlockPos chest;
    private static Vec3 side = Vec3.ZERO;
    private static String capture;
    /** The longest frame since the strike, when the last was, and how many were slow (a photograph's own frame aside). */
    private static long worst = -1, last;
    private static int slow;

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> PreviewQuiet.guard("builds", () -> task.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id))));
    }

    /** A town building on a lawn of its own, and a copy of its box saved as a build. */
    private static Builds.Build stand(ServerLevel level, String name, BlockPos at) {
        Blueprint print = Blueprint.load("town/" + name);
        BlockPos min = at.offset(-2, -3, -2), max = at.offset(Math.min(print.width() + 1, 61), Math.min(print.height(), 60), Math.min(print.depth() + 1, 61));
        for (int x = min.getX() >> 4; x <= max.getX() >> 4; x++) for (int z = min.getZ() >> 4; z <= max.getZ() >> 4; z++) level.getChunk(x, z);
        for (BlockPos p : BlockPos.betweenClosed(min, max.atY(at.getY() - 1)))
            level.setBlock(p, (p.getY() == at.getY() - 1 ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        print.place(level, at, Rotation.NONE);
        if (!SPACE_SCENE) for (int i = 0; i < 9; i++) {
            BlockPos chest = at.offset(i % 3 * 2, 0, -1).above(i / 3);
            level.setBlock(chest, (i % 3 == 2 ? Blocks.BARREL : Blocks.CHEST).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            var held = List.of(Items.IRON_INGOT, Items.BREAD, Items.OAK_LOG, Items.DIAMOND_PICKAXE, Items.TORCH, Items.COBBLESTONE, Items.GOLD_INGOT, Items.BOOK, Items.ARROW, Items.COAL);
            for (int k = 0; k < 27; k++) { var item = held.get((k * 7 + i) % held.size()); ((Container) level.getBlockEntity(chest)).setItem(k, new ItemStack(item, Math.min(item.getDefaultMaxStackSize(), 9 + k))); }
        }
        Builds.Build b = new Builds.Build(name.substring(name.indexOf('/') + 1), level.dimension(), min, max);
        Builds.get(level.getServer()).put(b);
        PreviewQuiet.check("BUILDS_COPY", BuildKeeper.read(level.getServer(), level, b, "preview"), b.line());
        return b;
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.builds")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 20 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(SPACE_SCENE ? 8 : 12);
            mc.options.fov().set(70);
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(0D);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Builds-" + System.currentTimeMillis(),
                    new LevelSettings("Builds Preview", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(73, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null || done) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++;
        if (age % 10 == 0) { ClientScreenTintState.clear(); mc.getToasts().clear(); }
        if (age == 60) server(PrologueService::skip);
        if (age == 76) server(p -> {
            CryoChamberService.release(p);
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.PYROKINESIS_ID));
            p.setGameMode(GameType.CREATIVE);
            p.getServer().overworld().setDayTime(3000);
        });
        if (SPACE_SCENE) space(mc); else falling(mc);
        if (!SPACE_SCENE && fall == null && age > 700) { PreviewQuiet.report("BUILDS FAIL the land round it never loaded"); end(); return; }
        if (age > 1500) { PreviewQuiet.report("BUILDS FAIL it never finished"); end(); }
    }

    private static void end() { done = true; TempestCamera.fix(null, null); PreviewQuiet.quit(); }

    private static final BlockPos FIRST = new BlockPos(300, -60, 300);

    private static void space(Minecraft mc) {
        if (age == 80) server(p -> {
            for (int i = 0; i < TOWN.size(); i++) {
                Builds.Build b = stand(p.serverLevel(), TOWN.get(i), FIRST.offset(i % 5 * 72, 0, i / 5 * 72));
                if (i == 0) b.owners.put(p.getUUID(), p.getGameProfile().getName());
            }
            Builds.Build mine = Builds.get(p.getServer()).get("porch_house_blue");
            p.teleportTo(p.serverLevel(), mine.min.getX() - 14, -59, mine.min.getZ() - 12, -45, 0);
            BuildMarking.toggle(p);
            BuildMarking.corner(p, mine.min, false);
            BuildMarking.corner(p, mine.max, true);
        });
        if (age == 100) { mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); Vec3 c = Vec3.atCenterOf(FIRST); TempestCamera.fix(c.add(-15, 13, -17), c.add(7, 4, 7)); }
        if (age == 130) { PreviewQuiet.check("BUILDS_BOX", com.jayptucker.heroesevolved.client.BuildBoxClient.shown() != null, "the marked box reached the client"); capture = "1-the-box.png"; }
        if (age == 134) { TempestCamera.fix(null, null); mc.options.setCameraType(CameraType.FIRST_PERSON); server(p -> { BuildMarking.toggle(p); PreviewQuiet.report("BUILDS_SPACE " + BuildAdmin.space(p)); }); }
        float t = DriftFilm.t(0);
        if (t >= 0 && shots < SPACE.length && t >= SPACE[shots]) {
            capture = String.format(Locale.ROOT, "2-space-%03d.png", SPACE[shots++]);
            PreviewQuiet.report("BUILDS_ADRIFT at " + Math.round(t) + ": " + BuildArt.adrift() + " drawn, " + mc.getFps() + " frames a second");
        }
        if (shots == SPACE.length && t < 0 || shots == SPACE.length && t > SPACE[SPACE.length - 1] + 3) {
            PreviewQuiet.check("BUILDS_SEEN", BuildArt.adrift() == TOWN.size(), BuildArt.adrift() + " of " + TOWN.size() + " builds were adrift");
            end();
        }
    }

    private static void falling(Minecraft mc) {
        String build = System.getProperty("heroes.preview.builds.build", "houses/porch_house_blue");
        if (age == 80) server(p -> {
            stand(p.serverLevel(), build, FIRST);
            ServerLevel world = NewWorld.world(p.getServer());
            // Open ground not far from the middle of the new world.
            for (int i = 0; i < 4000 && land == null; i++) {
                int x = 200 + i % 60 * 24, z = 200 + i / 60 * 24, y = LandingSpots.height(world, x, z);
                if (y > 66 && y < 110 && LandingSpots.land(world, x, y, z) && flat(world, x, y, z)) land = new Vec3(x + .5, y, z + .5);
            }
            PreviewQuiet.check("BUILDS_LAND", land != null, "open ground at " + land);
            world.setDayTime(3000);
            p.setGameMode(GameType.SPECTATOR);
            p.teleportTo(world, land.x - 76, land.y + 14, land.z - 57, -45, 8);
        });
        if (age < 100 || land == null || !NewWorld.is(mc.level)) return;
        side = new Vec3(-.8, 0, -.6);
        // Its ground made and drawn first.
        if (fall == null && settled == -1 && age % 20 == 0 && drawn(mc)) {
            settled = -2;
            server(p -> {
                BuildCopy copy = BuildKeeper.get(p.getServer(), build.substring(build.indexOf('/') + 1));
                land = new Vec3(land.x, p.serverLevel().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(land.x), (int) Math.floor(land.z)), land.z);
                fall = BuildFalls.dropAt(p, copy, land);
            });
        }
        if (fall == null) return;
        long in = mc.level.getGameTime() - fall.start;
        if (shots < FALL.length && in >= FALL[shots]) {
            capture = String.format(Locale.ROOT, "3-fall-%03d.png", FALL[shots++]);
            PreviewQuiet.report("BUILDS_FALL at " + in + ": " + BuildArt.falling() + " falling, " + mc.getFps() + " frames a second");
        }
        if (in == BuildFalls.FALL - 5) { worst = 0; last = 0; slow = 0; }
        if (in >= BuildFalls.FALL + 45 && worst > 0) {
            long most = 0;
            for (long ns : mc.getSingleplayerServer().getTickTimesNanos()) most = Math.max(most, ns);
            PreviewQuiet.report("BUILDS_LAG at the strike: longest frame " + worst / 1_000_000 + " ms, " + slow + " frames over 50 ms; longest server tick of the last hundred " + most / 1_000_000 + " ms");
            worst = -1;
        }
        // As whoever it belongs to sees it, looking up as it goes over; then nearer for the blow.
        if (settled < 0 && in < BuildFalls.FALL - 12) TempestCamera.fix(mc.player.getEyePosition(), BuildGeometry.at(fall.from, land, in / (float) BuildFalls.FALL));
        else if (settled < 0) TempestCamera.fix(land.add(-22, 24, 30), land.add(0, 4, 0));
        if (settled < 0 && BuildFalls.down(fall) && in > FALL[FALL.length - 1] + 6) {
            settled = age;
            PreviewQuiet.report("BUILDS_WRECK " + fall.wreck.came() + " of " + fall.wreck.could + " came, " + fall.set.size() + " set down, reach " + fall.wreck.reach);
        }
        if (settled < 0) return;
        // The dust hangs for fifteen seconds: hurried along.
        if (age == settled) server(p -> p.getServer().tickRateManager().setTickRate(100));
        if (in < BuildFalls.FALL + 330) { settled = age - 1; return; }
        if (age == settled + 1) server(p -> p.getServer().tickRateManager().setTickRate(20));
        int s = age - settled;
        double r = fall.wreck.reach + 9;
        Vec3[][] views = {{side.scale(r).add(0, 6, 0), new Vec3(0, 0, 0)}, {new Vec3(.7, 0, -.7).scale(r).add(0, 7, 0), Vec3.ZERO}, {new Vec3(.6, 0, .8).scale(r).add(0, 5, 0), Vec3.ZERO},
                {new Vec3(1, 34, 1), Vec3.ZERO}, {side.scale(120).add(0, 26, 0), new Vec3(0, 14, 0)}};
        int view = s / 14;
        // One of its chests, and what is left in it.
        if (view >= views.length) {
            int c = s - views.length * 14;
            if (c == 0) {
                PreviewQuiet.check("BUILDS_CHESTS", fall.stores.size() >= 9 && fall.wreck.inside.ash() == (int) (fall.wreck.inside.stacks() * Stores.share()), fall.stores.size() + " chests and the like came down: " + fall.wreck.inside);
                chest = fall.stores.stream().filter(q -> mc.level.getBlockState(q).is(Blocks.CHEST) && mc.level.getBlockState(q.above()).isAir()).min(java.util.Comparator.comparingDouble(q -> q.distToCenterSqr(land))).orElse(null);
                if (chest == null) { PreviewQuiet.report("BUILDS FAIL no chest stands open to the air"); end(); return; }
                Vec3 front = Vec3.atLowerCornerOf(mc.level.getBlockState(chest).getValue(net.minecraft.world.level.block.ChestBlock.FACING).getNormal());
                TempestCamera.fix(chest.getCenter().add(front.scale(3.2)).add(front.z * 1.2, 2.2, front.x * 1.2), chest.getCenter());
            }
            if (c == 10) capture = "5-a-chest.png";
            if (c == 14) server(p -> { p.setGameMode(GameType.CREATIVE); p.teleportTo(chest.getX() + .5, chest.getY() + 1, chest.getZ() + .5); });
            if (c == 18) server(p -> { p.openMenu((net.minecraft.world.MenuProvider) p.level().getBlockEntity(chest)); });
            if (c == 32) capture = "5-inside-it.png";
            if (c == 38) { mc.setScreen(null); end(); }
            return;
        }
        TempestCamera.fix(land.add(views[view][0]), land.add(views[view][1]));
        if (s % 14 == 11) capture = "4-wreck-" + (view + 1) + ".png";
    }

    private static boolean flat(ServerLevel world, int x, int y, int z) {
        for (int[] o : new int[][]{{14, 0}, {-14, 0}, {0, 14}, {0, -14}, {-30, -24}, {-60, -45}}) if (Math.abs(LandingSpots.height(world, x + o[0], z + o[1]) - y) > 3) return false;
        return true;
    }

    /** Whether the land round it is here and drawn. */
    private static boolean drawn(Minecraft mc) {
        int cx = (int) land.x >> 4, cz = (int) land.z >> 4;
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) if (!mc.level.getChunkSource().hasChunk(cx + x, cz + z)) return false;
        return mc.levelRenderer.hasRenderedAllSections();
    }

    @SubscribeEvent
    public static void frame(RenderFrameEvent.Post event) {
        long now = System.nanoTime();
        if (worst >= 0 && last > 0) { worst = Math.max(worst, now - last); if (now - last > 50_000_000) slow++; }
        last = capture == null ? now : 0;
        if (capture == null) return;
        var mc = Minecraft.getInstance();
        try (var shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var f = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
            Files.createDirectories(f.getParent());
            shot.writeToFile(f);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        capture = null;
    }
}

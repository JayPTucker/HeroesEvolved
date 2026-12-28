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
import net.minecraft.core.Direction;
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
 * about a minute: {@code -Pscene=space} marks one with its box and shows them all adrift, with a hut, a tower, a wall and a
 * whole walled town; {@code -Pscene=fall} brings one down in the new world, from the side, then its wreck from near, above
 * and afar ({@code -Ptown=shops/hotel} for another, {@code -Ptown=great} for the walled town, which finds its own ground;
 * {@code -Pland=cliff} sets one down on the edge of a cliff, where none comes by itself, to see what holds it up).
 * {@code ./gradlew runClient --init-script tools/builds-preview.init.gradle -Pscene=fall}; photographs in
 * {@code build/builds-preview-<scene>/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class BuildsPreview {
    private static final List<String> TOWN = List.of("houses/porch_house_blue", "shops/hotel", "civic/church", "landmarks/observatory", "houses/foursquare_tan", "civic/town_hall",
            "landmarks/water_tower", "shops/diner", "houses/rowhouse_red", "houses/bungalow_brick", "shops/books", "civic/police_station", "landmarks/radio_telescope", "houses/walkup_tan", "shops/garage");
    /** Built here, of every size. */
    private static final List<String> OWN = List.of("hut", "tower", "wall", "great");
    private static final int[] SPACE = {10, 24, 46, 66, 78, 96, 120, 134, 146, 160, 178, 187, 195};
    /** Ticks from the start of the fall. */
    private static final int[] FALL = {34, 62, 80, 94, 108, 124, 145, 163, 173, 179, 183, 189, 198, 212};
    private static final boolean SPACE_SCENE = !"fall".equals(System.getProperty("heroes.preview.builds.scene"));

    private static final String BUILD = System.getProperty("heroes.preview.builds.build", "houses/porch_house_blue");
    private static final boolean GREAT = BUILD.equals("great");
    /** It is made to come down on the very edge of a cliff, where it never would by itself: what holds it up there is to be seen from below. */
    private static final boolean CLIFF = "cliff".equals(System.getProperty("heroes.preview.builds.land"));
    /** The way down from there. */
    private static volatile Vec3 over = Vec3.ZERO;
    /** After a great one strikes, and after its wreck stands. */
    private static int waited, patience;
    private static final int[] STRUCK = {2, 7, 14, 26, 44, 70}, STOOD = {1, 5, 12, 24, 50, 90};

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
        return save(level, name.substring(name.indexOf('/') + 1), min, max);
    }

    private static Builds.Build save(ServerLevel level, String name, BlockPos min, BlockPos max) {
        Builds.Build b = new Builds.Build(name, level.dimension(), min, max);
        Builds.get(level.getServer()).put(b);
        PreviewQuiet.check("BUILDS_COPY", BuildKeeper.read(level.getServer(), level, b, "preview"), b.line());
        return b;
    }

    private static void box(ServerLevel level, BlockPos a, BlockPos b, Block of) {
        for (int x = a.getX() >> 4; x <= b.getX() >> 4; x++) for (int z = a.getZ() >> 4; z <= b.getZ() >> 4; z++) level.getChunk(x, z);
        for (BlockPos p : BlockPos.betweenClosed(a, b)) level.setBlock(p, of.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /** A round tower with a lit window in every floor, a pointed roof on it. */
    private static void tower(ServerLevel level, BlockPos at, int r, int tall) {
        for (int y = 0; y < tall + r * 2 + 2; y++) for (int x = -r - 1; x <= r + 1; x++) for (int z = -r - 1; z <= r + 1; z++) {
            double d = Math.hypot(x, z), roof = r + 1.2 - (y - tall) * .5;
            Block b = y >= tall ? d < roof && d > roof - 1.7 ? Blocks.DARK_PRISMARINE : null
                    : d > r + .4 || d < r - .8 && y % 8 != 0 ? null
                    : y % 8 == 4 && (x == 0 || z == 0) ? Blocks.GLASS : y % 8 == 0 && d < r - .8 ? Blocks.SPRUCE_PLANKS : (x * 7 + z * 3 + y * 5) % 11 == 0 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS;
            if (b != null) level.setBlock(at.offset(x, y, z), b.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            if (y % 8 == 1 && y < tall && x == 1 && z == 1) level.setBlock(at.offset(x, y, z), Blocks.LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    /** One of {@link #OWN}, on the flat grass. */
    private static Builds.Build own(ServerLevel level, String name, BlockPos at) {
        switch (name) {
            case "hut" -> {
                box(level, at, at.offset(3, 2, 3), Blocks.OAK_PLANKS);
                box(level, at.offset(1, 0, 1), at.offset(2, 2, 2), Blocks.AIR);
                box(level, at.offset(1, 0, 0), at.offset(1, 1, 0), Blocks.AIR);
                box(level, at.offset(0, 3, 0), at.offset(3, 3, 3), Blocks.SPRUCE_SLAB);
                return save(level, name, at.offset(-1, -2, -1), at.offset(4, 4, 4));
            }
            case "tower" -> {
                box(level, at.offset(-8, -1, -8), at.offset(8, -1, 8), Blocks.GRASS_BLOCK);
                tower(level, at, 6, 104);
                return save(level, name, at.offset(-9, -3, -9), at.offset(9, 122, 9));
            }
            case "wall" -> {
                box(level, at, at.offset(219, 11, 5), Blocks.STONE_BRICKS);
                box(level, at.offset(0, 10, 1), at.offset(219, 11, 4), Blocks.AIR);
                for (int x = 0; x < 220; x += 3) box(level, at.offset(x, 12, 0), at.offset(x, 12, 0), Blocks.STONE_BRICK_SLAB);
                for (int x = 10; x < 220; x += 40) tower(level, at.offset(x, 0, 3), 5, 22);
                return save(level, name, at.offset(-1, -3, -5), at.offset(220, 40, 10));
            }
            default -> {
                // Every building of the towns on streets of its own, inside a wall with a keep in the middle.
                int side = 190;
                box(level, at.offset(-2, -1, -2), at.offset(side + 2, -1, side + 2), Blocks.GRASS_BLOCK);
                for (int i = 0; i <= 3; i++) { box(level, at.offset(4 + i * 60, -1, 4), at.offset(8 + i * 60, -1, side - 4), Blocks.DIRT_PATH); box(level, at.offset(4, -1, 4 + i * 60), at.offset(side - 4, -1, 8 + i * 60), Blocks.DIRT_PATH); }
                int n = 0;
                for (int i = 0; i < 9; i++) {
                    if (i == 4) continue;
                    Blueprint print = Blueprint.load("town/" + TOWN.get(new int[]{0, 1, 2, 3, 4, 5, 7, 8, 9, 13}[n++]));
                    print.place(level, at.offset(12 + i % 3 * 60, 0, 12 + i / 3 * 60), Rotation.NONE);
                }
                BlockPos keep = at.offset(95, 0, 95);
                box(level, keep.offset(-16, 0, -16), keep.offset(16, 26, 16), Blocks.STONE_BRICKS);
                box(level, keep.offset(-14, 1, -14), keep.offset(14, 26, 14), Blocks.AIR);
                box(level, keep.offset(-3, 0, -16), keep.offset(3, 6, -15), Blocks.AIR);
                for (int y = 8; y < 26; y += 8) box(level, keep.offset(-14, y, -14), keep.offset(14, y, 14), Blocks.SPRUCE_PLANKS);
                for (int[] c : new int[][]{{-16, -16}, {16, -16}, {-16, 16}, {16, 16}}) tower(level, keep.offset(c[0], 0, c[1]), 5, 44);
                tower(level, keep, 7, 74);
                for (int k = 0; k < 4; k++) {
                    boolean x = k < 2;
                    int off = k % 2 == 0 ? 0 : side - 3;
                    box(level, at.offset(x ? 0 : off, 0, x ? off : 0), at.offset(x ? side : off + 3, 12, x ? off + 3 : side), Blocks.STONE_BRICKS);
                }
                box(level, at.offset(90, 0, 0), at.offset(100, 7, 3), Blocks.AIR);
                for (int[] c : new int[][]{{1, 1}, {side - 1, 1}, {1, side - 1}, {side - 1, side - 1}, {86, 1}, {104, 1}}) tower(level, at.offset(c[0], 0, c[1]), 5, 22);
                for (int k = 0; k < 12; k++) { BlockPos chest = at.offset(12 + k % 3 * 60 + k, 0, 6 + k / 3 * 50); box(level, chest, chest, Blocks.CHEST); ((Container) level.getBlockEntity(chest)).setItem(3, new ItemStack(Items.IRON_INGOT, 20)); ((Container) level.getBlockEntity(chest)).setItem(13, new ItemStack(Items.BREAD, 20)); }
                return save(level, name, at.offset(-7, -4, -7), at.offset(side + 7, 104, side + 7));
            }
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.builds")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 20 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(SPACE_SCENE ? 8 : GREAT ? 20 : 12);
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
        if (SPACE_SCENE) space(mc); else if (GREAT) great(mc); else falling(mc);
        if (!SPACE_SCENE && fall == null && age > (CLIFF ? 5000 : 2400)) { PreviewQuiet.report("BUILDS FAIL the land round it never loaded"); end(); return; }
        if (age > (GREAT || CLIFF ? 6000 : 1500)) { PreviewQuiet.report("BUILDS FAIL it never finished"); end(); }
    }

    private static void end() { done = true; TempestCamera.fix(null, null); PreviewQuiet.quit(); }

    private static final BlockPos FIRST = new BlockPos(300, -60, 300);

    private static void space(Minecraft mc) {
        if (age == 80) server(p -> {
            for (int i = 0; i < TOWN.size(); i++) {
                Builds.Build b = stand(p.serverLevel(), TOWN.get(i), FIRST.offset(i % 5 * 72, 0, i / 5 * 72));
                if (i == 0) b.owners.put(p.getUUID(), p.getGameProfile().getName());
            }
            for (int i = 0; i < OWN.size(); i++) own(p.serverLevel(), OWN.get(i), FIRST.offset(i * 60, 0, 300 + i * 20));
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
            int all = TOWN.size() + OWN.size();
            PreviewQuiet.check("BUILDS_SEEN", BuildArt.adrift() == all, BuildArt.adrift() + " of " + all + " builds were adrift");
            end();
        }
    }

    private static void falling(Minecraft mc) {
        String build = BUILD;
        if (age == 80) server(p -> {
            stand(p.serverLevel(), build, FIRST);
            ServerLevel world = NewWorld.world(p.getServer());
            for (int i = 0; CLIFF && i < 60_000 && land == null; i++) {
                int x = -3000 + i % 300 * 20, z = -2000 + i / 300 * 20, y = LandingSpots.height(world, x, z);
                if (y < 95) continue;
                for (Direction d : Direction.Plane.HORIZONTAL)
                    if (LandingSpots.height(world, x + d.getStepX() * 7, z + d.getStepZ() * 7) < y - 18 && LandingSpots.height(world, x + d.getStepX() * 26, z + d.getStepZ() * 26) < y - 24 && Math.abs(LandingSpots.height(world, x - d.getStepX() * 8, z - d.getStepZ() * 8) - y) < 4) {
                        land = new Vec3(x + .5, y, z + .5);
                        over = Vec3.atLowerCornerOf(d.getNormal());
                    }
            }
            // Open ground not far from the middle of the new world.
            for (int i = 0; !CLIFF && i < 4000 && land == null; i++) {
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
        if (CLIFF) {
            Vec3 along = new Vec3(-over.z, 0, over.x);
            views = new Vec3[][] {{over.scale(r + 26).add(0, -2, 0), new Vec3(0, -6, 0)}, {over.scale(r + 12).add(along.scale(r + 14)).add(0, 6, 0), new Vec3(0, -4, 0)}, {along.scale(-r - 22).add(over.scale(8)).add(0, 1, 0), new Vec3(0, -5, 0)},
                    {over.scale(r + 8).add(0, 34, 0), Vec3.ZERO}, {over.scale(80).add(along.scale(20)).add(0, 12, 0), new Vec3(0, -4, 0)}};
        }
        int view = s / 14;
        if (CLIFF && view >= views.length) { end(); return; }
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

    /** A great one finds its own ground, as in play; seen as whoever it belongs to sees it, then from round it. */
    private static void great(Minecraft mc) {
        if (age == 80) server(p -> {
            Builds.Build b = own(p.serverLevel(), "great", FIRST);
            ServerLevel world = NewWorld.world(p.getServer());
            for (int i = 0; i < 4000 && land == null; i++) {
                int x = 200 + i % 60 * 24, z = 200 + i / 60 * 24, y = LandingSpots.height(world, x, z);
                if (y > 66 && y < 110 && LandingSpots.land(world, x, y, z) && flat(world, x, y, z)) land = new Vec3(x + .5, y, z + .5);
            }
            world.setDayTime(3000);
            p.setGameMode(GameType.SPECTATOR);
            p.teleportTo(world, land.x, land.y + 30, land.z, 0, 10);
            PreviewQuiet.report("BUILDS_GREAT " + b.line());
        });
        if (age < 100 || land == null || !NewWorld.is(mc.level)) return;
        if (settled == -1 && age % 20 == 0 && drawn(mc)) { settled = -2; server(p -> fall = BuildFalls.drop(p, BuildKeeper.get(p.getServer(), "great"))); }
        if (fall == null || fall.start == 0) return;
        Vec3 at = fall.land, eye = mc.player.getEyePosition();
        long in = mc.level.getGameTime() - fall.start - fall.ticks;
        double r = fall.reach();
        if (in < 0) side = eye.subtract(at).multiply(1, 0, 1).normalize();
        Vec3 near = at.add(side.scale(r * 1.75)).add(0, r * .7, 0), across = new Vec3(-side.z, 0, side.x);
        if (in < 0) {
            TempestCamera.fix(eye, BuildGeometry.at(fall.from, at, Math.max(0, in + fall.ticks) / (float) fall.ticks).add(0, r * .3, 0));
            float down = (in + fall.ticks) / (float) fall.ticks;
            if (shots < 8 && down >= .15F + shots * .115F) shot("6-great-fall-" + ++shots);
            return;
        }
        if (settled == -2) { settled = -3; shots = 0; server(p -> p.teleportTo((ServerLevel) p.level(), near.x, near.y, near.z, 0, 10)); }
        if (!BuildFalls.down(fall)) {
            TempestCamera.fix(near, at.add(0, r * .15, 0));
            if (shots < STRUCK.length && in >= STRUCK[shots]) shot("7-great-struck-" + String.format(Locale.ROOT, "%03d", STRUCK[shots++]));
            return;
        }
        if (settled == -3) {
            settled = age;
            shots = 0;
            PreviewQuiet.report("BUILDS_WRECK great: " + fall.wreck.came() + " of " + fall.wreck.could + " came, " + fall.set.size() + " set down, reach " + fall.wreck.reach + ", " + in + " ticks after it struck, at " + at + ", " + Math.round(eye.distanceTo(at)) + " blocks off");
        }
        int s = age - settled;
        if (shots < STOOD.length) {
            TempestCamera.fix(near, at.add(0, r * .15, 0));
            if (s >= STOOD[shots]) shot("8-great-stood-" + String.format(Locale.ROOT, "%03d", STOOD[shots++]));
            return;
        }
        if (s < STOOD[STOOD.length - 1] + 60) return;
        // All of it here, lit and drawn before it is looked at from everywhere.
        if (s == STOOD[STOOD.length - 1] + 60) { TempestCamera.fix(at.add(1, r * 2.4, 1), at); server(p -> p.teleportTo((ServerLevel) p.level(), at.x, at.y + 60, at.z, 0, 80)); waited = 0; }
        if (waited < 60 && ++waited > 0 && s == STOOD[STOOD.length - 1] + 61) { boolean here = drawn(mc, at, (int) r / 16 + 2); if (!here && patience++ < 1500) { waited = 0; settled++; return; } if (waited < 60) { settled++; return; } }
        s -= STOOD[STOOD.length - 1] + 60;
        Vec3[][] views = {{near, at}, {at.add(across.scale(r * 1.5)).add(0, 16, 0), at.add(0, 10, 0)}, {at.add(side.scale(-r * 1.3)).add(0, 40, 0), at}, {at.add(side.scale(r * .5)).add(0, r * 1.25, 0), at},
                {at.add(side.scale(r * .62)).add(0, 14, 0), at.add(0, 16, 0)}, {at.add(across.scale(-r * .5)).add(0, 12, 0), at.add(across.scale(r * .1)).add(0, 8, 0)}};
        int view = s / 20;
        if (s % 60 == 0) PreviewQuiet.report("BUILDS_DARK " + s + " ticks on: " + dark(mc.level, at, (int) r) + " columns dark at the top for the player, " + dark(fall.level, at, (int) r) + " for the server");
        // (The light may take a while after so much has changed: the first view once more, later.)
        if (view >= views.length && s < 400) { TempestCamera.fix(views[3][0], views[3][1]); return; }
        if (view >= views.length) { if (s == 400) shot("9-great-wreck-later"); if (s >= 403) end(); return; }
        TempestCamera.fix(views[view][0], views[view][1]);
        if (s % 20 == 17) shot("9-great-wreck-" + (view + 1));
    }

    private static int dark(net.minecraft.world.level.Level level, Vec3 at, int r) {
        int n = 0;
        for (int x = -r; x <= r; x += 2) for (int z = -r; z <= r; z += 2) {
            BlockPos top = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, BlockPos.containing(at.x + x, 0, at.z + z));
            if (level.getBrightness(net.minecraft.world.level.LightLayer.SKY, top) < 15) n++;
        }
        return n;
    }

    private static void shot(String name) {
        capture = name + ".png";
        PreviewQuiet.report("BUILDS_SHOT " + name + ", " + Minecraft.getInstance().getFps() + " frames a second");
    }

    private static boolean flat(ServerLevel world, int x, int y, int z) {
        for (int[] o : new int[][]{{14, 0}, {-14, 0}, {0, 14}, {0, -14}, {-30, -24}, {-60, -45}}) if (Math.abs(LandingSpots.height(world, x + o[0], z + o[1]) - y) > 3) return false;
        return true;
    }

    /** Whether the land round it is here and drawn. */
    private static boolean drawn(Minecraft mc) { return drawn(mc, land, 3); }

    private static boolean drawn(Minecraft mc, Vec3 land, int far) {
        int cx = (int) Math.floor(land.x) >> 4, cz = (int) Math.floor(land.z) >> 4;
        for (int x = -far; x <= far; x++) for (int z = -far; z <= far; z++) if (!mc.level.getChunkSource().hasChunk(cx + x, cz + z)) return false;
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

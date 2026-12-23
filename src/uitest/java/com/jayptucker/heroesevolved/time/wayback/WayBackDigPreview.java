package com.jayptucker.heroesevolved.time.wayback;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.story.sylar.FrozenCityFight;
import com.jayptucker.heroesevolved.time.intro.FractureCity;
import com.jayptucker.heroesevolved.time.intro.TimeIntroService;
import com.jayptucker.heroesevolved.time.intro.city.CityGrid;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Digs in the way back with a real client (December 2026, the user: "players cannot break blocks" in the past, and "the
 * particles may freeze in mid air as it breaks"). A test player skips the client and the player's own server tick, which
 * is where mining is timed, so this one plays it as a player does: the client's own {@code continueDestroyBlock} each
 * tick, held on one block, while the trip is on. It digs once before the stab and once in Sylar's fight, and prints what
 * the server's block became each time. After the first break it photographs the debris from the side as it bursts, then
 * hanging, and counts the chips still in the air long after ordinary ones would have gone
 * ({@code client/effects/intro/FrozenDebris}). Flag {@code heroes.preview.waybackdig}; shots in
 * {@code build/way-back-dig-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class WayBackDigPreview {
    private static final String TAG = "WAY_BACK_DIG_PREVIEW";
    private static final int LIMIT = 20 * 60 * 6, DIG_TICKS = 160;
    private static final Vec3 HOME = new Vec3(210.5, -60, 0.5);

    private static boolean started, asked, failed;
    private static int ticks, worldTicks, phase, digFrom = -1, waitFrom = -1, arrivedAt = -1;
    private static BlockPos target, shattered;
    private static String before = "", fight = "", pending;
    private static int brokeAt = -1, hangingEarly = -1, burst = -1;
    private static double earlySum;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.waybackdig"); }

    private static void check(boolean ok, String what) {
        if (!ok) failed = true;
        PreviewQuiet.check(TAG, ok, what);
    }

    private static ServerPlayer self(Minecraft mc) {
        var server = mc.getSingleplayerServer();
        return server == null || mc.player == null ? null : server.getPlayerList().getPlayer(mc.player.getUUID());
    }

    private static void stage(ServerPlayer p) {
        CryoChamberService.release(p);
        p.removeAllEffects();
        var world = p.getServer().overworld();
        for (int cx = 192 >> 4; cx <= 240 >> 4; cx++)
            for (int cz = -2; cz <= 1; cz++) world.setChunkForced(cx, cz, true);
        p.setGameMode(GameType.SURVIVAL);
        p.setData(ModDataAttachments.TIME_INTRO_SEEN, true);
        // (The chapter's title has its own photographs: cutscene/ChapterTitlePreview.)
        com.jayptucker.heroesevolved.cutscene.ChapterTitles.mark(p, com.jayptucker.heroesevolved.cutscene.ChapterTitles.Chapter.THREE);
        var time = ModAbilities.TIME_MANIPULATION_ID;
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(time));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(time).unlock(time));
        PlayerProgressionService.setPowerLevel(p, 15);
        PlayerPowerSyncService.sync(p);
        WayBack.seen(p);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.HIRO_SWORD.get()));
        p.teleportTo(world, HOME.x, HOME.y, HOME.z, 0, 4);
        PlayerEnergyService.restore(p, 999);
        System.out.println(TAG + " staged");
    }

    /** The console's start, tried until the bunker's wake-up lets the owner go (TimeGather.fetchable). */
    private static void begin(ServerPlayer p) {
        if (WayBack.running()) return;
        String refused = WayBack.begin(p, true);
        if (refused != null && worldTicks % 200 == 0) System.out.println(TAG + " begin refused: " + refused);
    }

    /**
     * A block near the player, from the street up, that a pickaxe breaks, with a spot beside it to stand on: the player is
     * set there, facing it. The dig's target, or null.
     */
    private static BlockPos near(ServerPlayer p) {
        ServerLevel city = p.serverLevel();
        BlockPos feet = p.blockPosition();
        for (int r = 1; r <= 20; r++)
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                for (int y = CityGrid.STREET_Y; y <= CityGrid.STREET_Y + 2; y++) {
                    BlockPos at = new BlockPos(feet.getX() + dx, y, feet.getZ() + dz);
                    var state = city.getBlockState(at);
                    if (state.isAir() || state.getDestroySpeed(city, at) < 0 || state.hasBlockEntity() || !state.getFluidState().isEmpty()) continue;
                    for (Direction side : Direction.Plane.HORIZONTAL) {
                        BlockPos stand = new BlockPos(at.getX(), feet.getY(), at.getZ()).relative(side);
                        if (!city.getBlockState(stand).isAir() || !city.getBlockState(stand.above()).isAir()
                                || !city.getBlockState(stand.below()).isFaceSturdy(city, stand.below(), Direction.UP)) continue;
                        Vec3 to = Vec3.atBottomCenterOf(stand);
                        float yaw = side.getOpposite().toYRot();
                        p.teleportTo(city, to.x, to.y, to.z, yaw, 30);
                        return at;
                    }
                }
            }
        return null;
    }

    /** Starts a dig: a pickaxe in hand and a block chosen beside them. */
    private static boolean aim(Minecraft mc) {
        ServerPlayer p = self(mc);
        if (p == null) return false;
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE));
        p.inventoryMenu.broadcastFullState();
        target = near(p);
        System.out.println(TAG + " dig target " + target + " (" + (target == null ? "none" : p.serverLevel().getBlockState(target)) + ") from "
                + p.blockPosition() + "; fighting " + WayBack.fighting(p) + ", mode " + p.gameMode.getGameModeForPlayer());
        digFrom = worldTicks;
        return target != null;
    }

    /** One tick of digging, as the held attack key does; the result once the block is gone or the time is up. */
    private static String dig(Minecraft mc) {
        ServerPlayer p = self(mc);
        if (p == null || target == null) return "no target";
        if (p.serverLevel().getBlockState(target).isAir()) return "broken in " + (worldTicks - digFrom) + " ticks";
        if (worldTicks - digFrom > DIG_TICKS) return "still " + p.serverLevel().getBlockState(target) + " after " + DIG_TICKS + " ticks (client sees "
                + mc.level.getBlockState(target) + ")";
        mc.gameMode.continueDestroyBlock(target, Direction.UP);
        mc.player.swing(InteractionHand.MAIN_HAND);
        return null;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(8);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("WayBackDig-" + System.currentTimeMillis(),
                    new LevelSettings("Way Back dig", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(11L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        var server = mc.getSingleplayerServer();
        worldTicks++;
        if (worldTicks == 5) server.execute(() -> { ServerPlayer p = self(mc); if (p != null) PrologueService.skip(p); });
        var city = server.getLevel(TimeIntroService.DIMENSION);
        if (!asked && worldTicks > 240 && city != null && FractureCity.get(city).ready()) {
            asked = true;
            server.execute(() -> PreviewQuiet.guard(TAG, () -> { ServerPlayer p = self(mc); if (p != null) stage(p); }));
        }
        if (worldTicks > LIMIT) { PreviewQuiet.report(TAG + " FAIL stalled in phase " + phase + " (trip " + WayBack.stage() + ")"); finish(); return; }
        if (!asked) return;
        // Everything below runs on the client thread and reads the integrated server's state, as the other drivers do.
        switch (phase) {
            case 0 -> {
                if (WayBack.stage() != WayBack.Stage.THERE || mc.level.dimension() != TimeIntroService.DIMENSION) {
                    if (waitFrom < 0) waitFrom = worldTicks;
                    if (!WayBack.running() && worldTicks % 40 == 0)
                        server.execute(() -> PreviewQuiet.guard(TAG, () -> { ServerPlayer p = self(mc); if (p != null) begin(p); }));
                    if ((worldTicks - waitFrom) % 100 == 99) System.out.println(TAG + " waiting for the past: trip " + WayBack.stage());
                    return;
                }
                if (arrivedAt < 0) arrivedAt = worldTicks;
                if (worldTicks - arrivedAt < 60) return;
                phase = aim(mc) ? 1 : 9;
                if (phase == 9) { check(false, "a block to dig beside the landing"); finish(); }
            }
            case 1 -> {
                String result = dig(mc);
                if (result == null) return;
                before = result;
                System.out.println(TAG + " before the stab: " + result);
                check(result.startsWith("broken"), "a real client breaks a block before the stab (" + result + ")");
                shattered = target;
                brokeAt = worldTicks;
                // Watch the debris from the side: three blocks off along the face, a little above.
                Vec3 middle = Vec3.atCenterOf(shattered);
                Vec3 side = Vec3.atLowerCornerOf(Direction.fromYRot(mc.player.getYRot() + 90).getNormal());
                com.jayptucker.heroesevolved.client.effects.TempestCamera.fix(middle.add(side.scale(3.2)).add(0, .9, 0), middle);
                mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
                mc.options.hideGui = true;
                phase = 10;
            }
            case 10 -> {
                int since = worldTicks - brokeAt;
                if (since == 3) {
                    shot("burst");
                    burst = debris(mc, shattered);
                }
                if (since == 20) {
                    shot("hanging");
                    hangingEarly = debris(mc, shattered);
                    earlySum = drift;
                }
                if (since == 80) {
                    shot("still-hanging");
                    int late = debris(mc, shattered);
                    System.out.println(TAG + " debris near the broken block: " + burst + " at 3 ticks, " + hangingEarly + " at 20, " + late + " at 80 (moved " + Math.abs(drift - earlySum) + ")");
                    check(late >= burst * 0.8, "what burst out is still there to hang (" + late + " of " + burst + ")");
                    check(late >= 8, "debris still hangs 80 ticks after the break (" + late + " chips; ordinary ones last at most 40 ticks)");
                    check(late == hangingEarly && Math.abs(drift - earlySum) < 1e-6, "and it hangs dead still from 20 ticks to 80");
                }
                if (since < 84) return;
                com.jayptucker.heroesevolved.client.effects.TempestCamera.fix(null, null);
                mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
                mc.options.hideGui = false;
                server.execute(() -> PreviewQuiet.guard(TAG, () -> {
                    while (!WayBack.next(server).startsWith("The moment is already")) { }
                    FrozenCityFight.pause(true);
                }));
                phase = 2;
                waitFrom = worldTicks;
            }
            case 2 -> {
                if (!FrozenCityFight.running() || worldTicks - waitFrom < 40) return;
                phase = aim(mc) ? 3 : 9;
                if (phase == 9) { check(false, "a block to dig in the fight"); finish(); }
            }
            case 3 -> {
                String result = dig(mc);
                if (result == null) return;
                fight = result;
                System.out.println(TAG + " in the fight: " + result);
                check(result.startsWith("broken"), "a real client breaks a block in Sylar's fight (" + result + ")");
                finish();
            }
            default -> { }
        }
    }

    /** The sum of the hanging chips' positions, from the last {@link #debris} count: if it doesn't change, nothing moved. */
    private static double drift;

    /** Block-breaking chips (terrain particles) within two blocks of {@code at} now, read from the client's particle engine. */
    private static int debris(Minecraft mc, BlockPos at) {
        int count = 0;
        drift = 0;
        try {
            java.lang.reflect.Field field = net.minecraft.client.particle.ParticleEngine.class.getDeclaredField("particles");
            field.setAccessible(true);
            var all = (java.util.Map<?, ? extends java.util.Collection<?>>) field.get(mc.particleEngine);
            Vec3 middle = Vec3.atCenterOf(at);
            for (var queue : all.values())
                for (Object o : queue)
                    if (o instanceof net.minecraft.client.particle.TerrainParticle chip) {
                        Vec3 c = chip.getBoundingBox().getCenter();
                        if (c.distanceTo(middle) > 2.5) continue;
                        count++;
                        drift += c.x * 3 + c.y * 5 + c.z * 7;
                    }
        } catch (ReflectiveOperationException ex) {
            check(false, "reading the particle engine: " + ex);
        }
        return count;
    }

    private static void shot(String name) { pending = "way-back-dig-" + name + ".png"; }

    @SubscribeEvent public static void render(net.neoforged.neoforge.client.event.RenderFrameEvent.Post e) {
        if (pending == null || !on()) return;
        var mc = Minecraft.getInstance();
        try (var image = net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            java.nio.file.Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            java.nio.file.Files.createDirectories(out.getParent());
            image.writeToFile(out);
            System.out.println(TAG + " captured " + pending);
        } catch (Exception ex) {
            check(false, "writing " + pending + ": " + ex);
        }
        pending = null;
    }

    private static void finish() {
        if (phase == 99) return;
        phase = 99;
        System.out.println(TAG + "_RESULT " + (failed ? "FAIL" : "PASS") + ": before the stab " + before + "; in the fight " + fight);
        var mc = Minecraft.getInstance();
        if (mc.getSingleplayerServer() != null) mc.getSingleplayerServer().execute(() -> WayBack.cancel(mc.getSingleplayerServer()));
        PreviewQuiet.quit();
    }

    private WayBackDigPreview() {}
}

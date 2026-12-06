package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.ClientDistress;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.radio.EmergencyBand;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.village.VillageMemory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BellAttachType;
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
import java.util.function.Consumer;

/**
 * How a village's distress flare ends (December 2026, Trello card 208), photographed: three villages call for help at
 * dusk (a meltdown, a renegade, a raid), then their troubles end as the village saved (green, three shells bursting),
 * hit (amber, one shell) and fallen (the column sinking to ash), seen together from far off as the endings play out, then
 * each up close by night. Run with {@code ./gradlew runClient --init-script tools/all-clear-preview.init.gradle}; shots
 * land in {@code build/all-clear-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class AllClearPreview {
    private static final int PHOTOS = 12;
    /** The three villages, west to east: saved, hit, fallen. */
    private static final int[] XS = {700, 770, 840};
    private static final VillageMemory.Outcome[] OUTCOMES = {VillageMemory.Outcome.SAVED, VillageMemory.Outcome.HIT, VillageMemory.Outcome.FALLEN};
    private static final EmergencyBand.Trouble[] TROUBLES = {EmergencyBand.Trouble.MELTDOWN, EmergencyBand.Trouble.RENEGADE, EmergencyBand.Trouble.RAID};
    private static final List<EmergencyBand.Call> CALLS = new ArrayList<>();
    private static boolean started;
    private static int ticks, age, photos;
    private static String pending;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.allclear"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { action.accept(server.getPlayerList().getPlayer(id)); }
            catch (RuntimeException error) { PreviewQuiet.report("ALLCLEAR_PREVIEW FAIL step at " + age + ": " + error); error.printStackTrace(); }
        });
    }

    private static void camera(Vec3 at, Vec3 look) { TempestCamera.fix(at, look); }

    private static void shot(String name) { pending = "allclear-" + name + ".png"; }

    private static void move(ServerPlayer p, Vec3 at) {
        p.teleportTo(p.getServer().overworld(), at.x, at.y, at.z, 0, 0);
        p.setDeltaMovement(Vec3.ZERO);
    }

    private static void set(ServerLevel level, int x, int y, int z, net.minecraft.world.level.block.state.BlockState state) {
        level.setBlockAndUpdate(new BlockPos(x, y, z), state);
    }

    /** A village square round {@code x, 0}: cobbles, a bell, a few plank houses and its people standing about. */
    private static BlockPos village(ServerLevel level, int x) {
        for (int cx = (x - 40) >> 4; cx <= (x + 40) >> 4; cx++)
            for (int cz = -3; cz <= 2; cz++) level.setChunkForced(cx, cz, true);
        for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++)
            set(level, x + dx, -61, dz, ((Math.abs(dx) + Math.abs(dz)) % 3 == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE).defaultBlockState());
        set(level, x, -60, 0, Blocks.COBBLESTONE_WALL.defaultBlockState());
        set(level, x, -59, 0, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR));
        int[][] houses = {{-12, -10}, {8, -10}, {-12, 8}, {8, 8}};
        for (int[] h : houses)
            for (int dx = 0; dx < 5; dx++) for (int dz = 0; dz < 5; dz++) for (int y = -60; y <= -57; y++) {
                boolean wall = dx == 0 || dx == 4 || dz == 0 || dz == 4;
                set(level, x + h[0] + dx, y, h[1] + dz, y == -57 ? Blocks.SPRUCE_PLANKS.defaultBlockState()
                        : wall ? (y == -59 && (dx == 2 || dz == 2) ? Blocks.GLASS_PANE : Blocks.OAK_PLANKS).defaultBlockState() : Blocks.AIR.defaultBlockState());
            }
        for (int i = 0; i < 4; i++) {
            double a = i * Math.PI / 2 + .4;
            var v = EntityType.VILLAGER.create(level);
            v.moveTo(x + .5 + Math.cos(a) * 3.5, -60, .5 + Math.sin(a) * 3.5, (float) Math.toDegrees(a) + 90, 0);
            v.getPersistentData().putBoolean(com.jayptucker.heroesevolved.gifted.GiftedMobs.ROLLED, true);
            v.setNoAi(true);
            level.addFreshEntity(v);
        }
        return new BlockPos(x, -59, 0);
    }

    /** Gives the player a walkie-talkie: flares are shown only to those with a radio. */
    private static void radio(ServerPlayer p) {
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("simpleradio", "walkie_talkie"));
        p.getInventory().setItem(8, new ItemStack(item));
        p.inventoryMenu.broadcastChanges();
    }

    /** Each village calls for help. */
    private static void call(ServerPlayer p, int... which) {
        ServerLevel level = p.serverLevel();
        CALLS.clear();
        for (int i : which)
            CALLS.add(EmergencyBand.call(level, new BlockPos(XS[i], -60, 0), TROUBLES[i], Component.literal("Preview call"), 20 * 60 * 5));
    }

    /** Each call's trouble ends, the way its village came through. */
    private static void end(ServerPlayer p, int... which) {
        ServerLevel level = p.serverLevel();
        for (int n = 0; n < which.length; n++) {
            int i = which[n];
            EmergencyBand.settle(level, new BlockPos(XS[i], -59, 0), OUTCOMES[i]);
            EmergencyBand.end(CALLS.get(n));
        }
    }

    /** Flares this client draws (only those ending, if {@code ending}). */
    private static int flares(boolean ending) {
        int n = 0;
        for (ClientDistress.Flare f : ClientDistress.all()) if (!ending || f.ending()) n++;
        return n;
    }

    private static void check(boolean ok, String what) {
        System.out.println("ALLCLEAR_PREVIEW " + (ok ? "ok " : "FAIL ") + what);
        if (!ok) PreviewQuiet.report("ALLCLEAR_PREVIEW FAIL " + what);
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
            mc.createWorldOpenFlows().createFreshLevel("AllClear-" + System.currentTimeMillis(),
                    new LevelSettings("All clear preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(93L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        if (age == 104) { server(mc, PrologueService::skip); return; }
        if (age == 110) {
            server(mc, p -> {
                CryoChamberService.release(p);
                p.setGameMode(GameType.SURVIVAL);
                p.removeAllEffects();
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 900, 4, false, false));
                p.getAbilities().invulnerable = true; p.getAbilities().mayfly = true; p.getAbilities().flying = true; p.onUpdateAbilities();
                ServerLevel level = p.getServer().overworld();
                level.setDayTime(12_600);
                level.setWeatherParameters(24000, 0, false, false);
                for (int x : XS) village(level, x);
                radio(p);
                move(p, new Vec3(770.5, -45, -250.5));
            });
            return;
        }
        if (age < 170) return;
        script(mc, age - 170);
    }

    private static void script(Minecraft mc, int t) {
        Vec3 wide = new Vec3(770.5, -45, -250.5), wideLook = new Vec3(770.5, 25, 0.5);
        switch (t) {
            // ---- At dusk, from far off: three villages calling, then how each came through ----
            case 0 -> {
                mc.options.hideGui = true;
                server(mc, p -> call(p, 0, 1, 2));
            }
            case 30 -> camera(wide, wideLook);
            case 36 -> {
                check(flares(false) == 3, "three calls flare over their villages (" + flares(false) + ")");
                shot("01-calling");
            }
            case 40 -> server(mc, p -> end(p, 0, 1, 2));
            case 48 -> {
                check(flares(true) == 3, "all three flares end in how it went (" + flares(true) + ")");
                shot("02-ending-colours");
            }
            case 66 -> shot("03-first-bursts");
            case 82 -> shot("04-bursts-open");
            case 110 -> shot("05-fallen-sinking");
            case 165 -> shot("06-fading");
            case 200 -> check(flares(false) == 0, "and then the sky is clear (" + flares(false) + ")");
            // ---- By night, up close: the village that was saved ----
            case 210 -> server(mc, p -> {
                p.serverLevel().setDayTime(17_500);
                move(p, new Vec3(700.5, -52, -140.5));
                call(p, 0);
            });
            case 240 -> camera(new Vec3(700.5, -52, -140.5), new Vec3(700.5, 12, 0.5));
            case 246 -> shot("07-saved-calling");
            case 250 -> server(mc, p -> end(p, 0));
            case 262 -> shot("08-saved-turns-green");
            case 278 -> shot("09-saved-bursts");
            case 296 -> shot("10-saved-three-rings");
            // ---- The village that fell ----
            case 400 -> server(mc, p -> {
                move(p, new Vec3(840.5, -52, -140.5));
                call(p, 2);
            });
            case 430 -> camera(new Vec3(840.5, -52, -140.5), new Vec3(840.5, 12, 0.5));
            case 440 -> server(mc, p -> end(p, 2));
            case 470 -> shot("11-fallen-ash");
            case 510 -> shot("12-fallen-gone");
            case 560 -> {
                System.out.println("ALLCLEAR_PREVIEW_RESULT " + (photos >= PHOTOS ? "PASS" : "FAIL") + ": " + photos + " photos");
                if (photos < PHOTOS) PreviewQuiet.report("ALLCLEAR_PREVIEW FAIL only " + photos + " photos");
                PreviewQuiet.quit();
            }
            default -> { }
        }
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            photos++;
            System.out.println("ALLCLEAR_CAPTURE " + pending);
        } catch (Exception ex) { PreviewQuiet.report("ALLCLEAR_PREVIEW FAIL capture " + pending + ": " + ex); }
        pending = null;
    }
}

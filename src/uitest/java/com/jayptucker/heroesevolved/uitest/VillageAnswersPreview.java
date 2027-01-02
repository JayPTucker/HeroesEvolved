package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Mercy;
import com.jayptucker.heroesevolved.gifted.Renegades;
import com.jayptucker.heroesevolved.gifted.Rarity;
import com.jayptucker.heroesevolved.gifted.SiegeGeometry;
import com.jayptucker.heroesevolved.mimicry.GiftedVillagers;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.village.Villagers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BellAttachType;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

/**
 * Answering village troubles (December 2026), photographed from the side with real people present: a renegade's Mark
 * opening, closing and closed on a villager; the ring breaking as a player stands with the next one it marks; the
 * renegade brought back (the crown shattering, gold climbing, the flash); a meltdown cooled by water (steam) and eased by
 * a telepath (violet rings); and the blackout at totality: the ground cracking, things climbing out, and the light coming
 * back (the dead alight, a spider sinking, the surge from the player). Run with
 * {@code ./gradlew runClient --init-script tools/village-answers-preview.init.gradle}; shots land in
 * {@code build/village-answers-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class VillageAnswersPreview {
    private static final int PHOTOS = 10;
    /** The siege's square, the meltdown's, and the blackout's field, west to east. */
    private static final int SIEGE = 700, MELT = 800, DARK = 900;
    private static final int GROUND = -60;
    private static boolean started;
    private static int ticks, age, photos;
    private static String pending;
    private static Villager turning, prey, second, glowing;
    private static Mob renegade;
    private static List<Mob> risen = List.of();

    private static boolean on() { return Boolean.getBoolean("heroes.preview.villageanswers"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { action.accept(server.getPlayerList().getPlayer(id)); }
            catch (RuntimeException error) { PreviewQuiet.report("ANSWERS_PREVIEW FAIL step at " + age + ": " + error); error.printStackTrace(); }
        });
    }

    private static void shot(String name) { pending = "answers-" + name + ".png"; }

    private static void move(ServerPlayer p, Vec3 at) {
        p.teleportTo(p.getServer().overworld(), at.x, at.y, at.z, 0, 0);
        p.setDeltaMovement(Vec3.ZERO);
    }

    private static void check(boolean ok, String what) {
        System.out.println("ANSWERS_PREVIEW " + (ok ? "ok " : "FAIL ") + what);
        if (!ok) PreviewQuiet.report("ANSWERS_PREVIEW FAIL " + what);
    }

    private static void set(ServerLevel level, int x, int y, int z, net.minecraft.world.level.block.state.BlockState state) {
        level.setBlockAndUpdate(new BlockPos(x, y, z), state);
    }

    private static void force(ServerLevel level, int x) {
        for (int cx = (x - 48) >> 4; cx <= (x + 48) >> 4; cx++)
            for (int cz = -3; cz <= 3; cz++) level.setChunkForced(cx, cz, true);
    }

    /** A villager standing still at {@code x, z}, facing {@code yaw}. */
    private static Villager villager(ServerLevel level, double x, double z, float yaw) {
        Villager v = Villagers.actor(level);
        v.moveTo(x, GROUND, z, yaw, 0);
        v.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        v.setNoAi(true);
        level.addFreshEntity(v);
        return v;
    }

    /** A village square: cobbles round a bell, and its people. */
    private static BlockPos square(ServerLevel level, int x) {
        force(level, x);
        for (int dx = -9; dx <= 9; dx++) for (int dz = -9; dz <= 9; dz++)
            set(level, x + dx, GROUND - 1, dz, ((Math.abs(dx) + Math.abs(dz)) % 3 == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE).defaultBlockState());
        set(level, x, GROUND, -6, Blocks.COBBLESTONE_WALL.defaultBlockState());
        set(level, x, GROUND + 1, -6, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR));
        return new BlockPos(x, GROUND + 1, -6);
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
            mc.createWorldOpenFlows().createFreshLevel("Answers-" + System.currentTimeMillis(),
                    new LevelSettings("Village answers preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(94L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        if (age == 110) {
            server(mc, p -> {
                CryoChamberService.release(p);
                p.setGameMode(GameType.SURVIVAL);
                p.removeAllEffects();
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 900, 4, false, false));
                p.getAbilities().invulnerable = true; p.getAbilities().mayfly = true; p.getAbilities().flying = false; p.onUpdateAbilities();
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.TELEPATHY_ID));
                PlayerPowerSyncService.sync(p);
                ServerLevel level = p.getServer().overworld();
                level.setDayTime(6_000);
                level.setWeatherParameters(24000, 0, false, false);
                square(level, SIEGE);
                square(level, MELT);
                force(level, DARK);
                move(p, new Vec3(SIEGE + 8.5, GROUND, 6.5));
            });
            return;
        }
        if (age < 170) return;
        script(mc, age - 170);
    }

    private static void script(Minecraft mc, int t) {
        if (t == 0) mc.options.hideGui = true;     // the photos show the scene, not the HUD
        Vec3 siegeEye = new Vec3(SIEGE + 0.5, GROUND + 2.6, 9.5), siegeLook = new Vec3(SIEGE + 0.5, GROUND + 0.8, -1.5);
        switch (t) {
            // ---- A renegade's siege: the Mark ----
            case 0 -> server(mc, p -> {
                ServerLevel level = p.serverLevel();
                villager(level, SIEGE - 6.5, -3.5, 90);
                villager(level, SIEGE + 7.5, -4.5, -90);
                prey = villager(level, SIEGE + 3.5, 1.5, 200);
                second = villager(level, SIEGE - 3.5, 1.5, 160);
                turning = Villagers.actor(level);
                turning.moveTo(SIEGE + 0.5, GROUND, -2.5, 180, 0);
                turning.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
                level.addFreshEntity(turning);
                GiftedVillagers.give(turning, ModAbilities.PYROKINESIS_ID);
                check(Renegades.turn(turning, ModAbilities.PYROKINESIS_ID, Rarity.RARE) != null, "a gift turns");
            });
            case 2 -> TempestCamera.fix(siegeEye, siegeLook);
            case 40 -> server(mc, p -> {
                renegade = Renegades.turnedFrom(turning.getUUID());
                check(renegade != null && Renegades.of(renegade) != null, "the renegade lays siege (" + renegade + ")");
                if (renegade == null) return;
                renegade.setNoAi(true);
                renegade.moveTo(SIEGE + 0.5, GROUND, -2.5, 180, 0);
                Renegades.mark(renegade, prey, 10);
            });
            case 52 -> shot("01-mark-opening");
            case 120 -> shot("02-mark-closing");
            case 160 -> {
                var terror = renegade == null ? null : Renegades.of(renegade);
                check(terror != null && terror.prey() == prey, "it hunts the one it marked");
                shot("03-mark-nearly-shut");
            }
            case 200 -> {
                var terror = renegade == null ? null : Renegades.of(renegade);
                check(terror != null && terror.markClosed(), "nobody answered: the ring has closed and its blow may land");
                shot("04-mark-closed");
            }
            // ---- Standing with the next one it marks ----
            case 210 -> server(mc, p -> {
                if (renegade == null) return;
                move(p, second.position().add(1.2, 0, 1.0));
                Renegades.mark(renegade, second, SiegeGeometry.MARK_TICKS - 30);
            });
            case 232 -> shot("05-standing-with-them");
            case 243 -> {
                var terror = renegade == null ? null : Renegades.of(renegade);
                check(terror != null && terror.saves() >= 1, "standing beside them breaks the ring");
                shot("06-ring-breaks");
            }
            case 252 -> shot("07-ring-thrown-off");
            // ---- Brought back ----
            case 270 -> server(mc, p -> {
                if (renegade == null) return;
                move(p, renegade.position().add(2.2, 0, 1.6));
                Mercy.bringBack(renegade, p);
            });
            case 276 -> shot("08-crown-shatters");
            case 270 + SiegeGeometry.RETURN_TICKS -> shot("09-the-flash");
            case 300 -> server(mc, p -> {
                boolean back = false;
                for (Villager v : p.serverLevel().getEntitiesOfClass(Villager.class, new AABB(new BlockPos(SIEGE, GROUND, -2)).inflate(3)))
                    if (GiftedMobs.isGood(v)) back = true;
                check(renegade != null && renegade.isRemoved() && back, "they are a villager again, their gift good");
            });
            case 302 -> shot("10-themselves-again");
            case 340 -> {
                System.out.println("ANSWERS_PREVIEW_RESULT " + (photos >= PHOTOS ? "PASS" : "FAIL") + ": " + photos + " photos");
                if (photos < PHOTOS) PreviewQuiet.report("ANSWERS_PREVIEW FAIL only " + photos + " photos");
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
            System.out.println("ANSWERS_CAPTURE " + pending);
        } catch (Exception ex) { PreviewQuiet.report("ANSWERS_PREVIEW FAIL capture " + pending + ": " + ex); }
        pending = null;
    }
}

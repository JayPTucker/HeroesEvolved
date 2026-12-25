package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.ClientMeteors;
import com.jayptucker.heroesevolved.client.effects.EffectDepth;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.electro.ElectroMoves;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.meteor.Meteor;
import com.jayptucker.heroesevolved.meteor.MeteorGeometry;
import com.jayptucker.heroesevolved.meteor.Meteors;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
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
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * What is nearer shows in front, against the clouds (Barry's report, December 2026): a meteor below the clouds' base
 * with cloud behind it, the same meteor up inside the clouds, a Chain Lightning bolt just under the base, and the same
 * bolt cast from inside the clouds, each from a camera on the ground side looking up. Run with
 * {@code ./gradlew runClient --init-script tools/cloud-order-preview.init.gradle}; add {@code -PcreateSky} for Create:
 * Sky's clouds, {@code -Pfabulous} for Fabulous graphics, and {@code --init-script tools/shaders.init.gradle} for a
 * shader pack. Shots land in the run's {@code screenshots/} folder.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class CloudOrderPreview {
    private static final String P = "CLOUD_ORDER_PREVIEW";
    private static final int PHOTOS = 8;
    private static boolean started;
    private static int ticks, age, photos;
    private static String pending;
    private static Meteor meteor;
    /** Where the caster hangs in the air while the bolt scenes run (the client moves its own player). */
    private static Vec3 hover;

    /** The meteor lands in the air over the stage, so it starts 190 up, inside Create: Sky's clouds and over vanilla's. */
    private static final Vec3 LAND = new Vec3(500.5, 100, 0.5);
    private static final Vec3 METEOR_CAM = new Vec3(470, 110, -80), METEOR_LOOK = new Vec3(590, 200, 0.5);
    /** Chain Lightning: the caster flies just under the clouds' base (192), then inside them. */
    private static final Vec3 BOLT_CAM = new Vec3(501, 170, 80);

    private static boolean on() { return Boolean.getBoolean("heroes.preview.cloudorder"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { action.accept(server.getPlayerList().getPlayer(id)); }
            catch (RuntimeException error) { PreviewQuiet.report(P + " FAIL step at " + age + ": " + error); error.printStackTrace(); }
        });
    }

    private static void camera(Minecraft mc, Vec3 at, Vec3 look) { mc.execute(() -> TempestCamera.fix(at, look)); }

    private static void shot(String name) { pending = "cloud-order-" + name + ".png"; }

    /** Two pillagers hanging in the air for the bolt to leap between, and the caster facing them. */
    private static void stage(ServerPlayer p, double y) {
        ServerLevel level = p.serverLevel();
        level.getEntities(EntityType.PILLAGER, e -> true).forEach(e -> e.discard());
        for (double[] at : new double[][]{{510, 100}, {515, 104}}) {
            var pillager = EntityType.PILLAGER.create(level);
            pillager.setNoAi(true);
            pillager.setNoGravity(true);
            pillager.setInvulnerable(true);
            pillager.setPersistenceRequired();
            pillager.moveTo(at[0] + .5, y, at[1] + .5, 90, 0);
            level.addFreshEntity(pillager);
        }
        p.teleportTo(level, 500.5, y, 100.5, -90, 0);
        p.setDeltaMovement(Vec3.ZERO);
        PlayerEnergyService.restore(p, 999);
    }

    @SubscribeEvent public static void hold(ClientTickEvent.Pre e) {
        var mc = Minecraft.getInstance();
        if (!on() || hover == null || mc.player == null) return;
        mc.player.getAbilities().flying = true;
        mc.player.setPos(hover);
        mc.player.setDeltaMovement(Vec3.ZERO);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.cloudStatus().set(CloudStatus.FANCY);
            mc.options.graphicsMode().set(Boolean.getBoolean("heroes.preview.cloudorder.fabulous") ? GraphicsStatus.FABULOUS : GraphicsStatus.FANCY);
            mc.options.renderDistance().set(16);
            mc.options.fov().set(80);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("CloudOrder-" + System.currentTimeMillis(),
                    new LevelSettings("Cloud order preview", GameType.SURVIVAL, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(221L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        if (age % 10 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        if (age == 104) { server(mc, PrologueService::skip); return; }
        if (age == 110) {
            server(mc, p -> {
                CryoChamberService.release(p);
                p.setGameMode(GameType.SURVIVAL);
                p.removeAllEffects();
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 900, 4, false, false));
                p.getAbilities().invulnerable = true; p.getAbilities().mayfly = true; p.getAbilities().flying = true; p.onUpdateAbilities();
                ServerLevel level = p.getServer().overworld();
                for (int cx = 26; cx <= 44; cx++) for (int cz = -6; cz <= 8; cz++) level.setChunkForced(cx, cz, true);
                level.setDayTime(13_200);
                level.setWeatherParameters(24000, 0, false, false);
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                        .assignDormant(ModAbilities.ELECTROKINESIS_ID).unlock(ModAbilities.ELECTROKINESIS_ID));
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY,
                        p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.ELECTROKINESIS_ID));
                PlayerProgressionService.setLevel(p, 5);
                p.teleportTo(level, 480.5, 120, -60.5, 0, 0);
            });
            return;
        }
        if (age < 200) return;
        script(mc, age - 200);
    }

    private static void script(Minecraft mc, int t) {
        switch (t) {
            // ---- A meteor: below the clouds' base with cloud behind it, then up inside the clouds ----
            case 0 -> {
                // The cut: a triangle wholly solid stays whole, one wholly faint is dropped, one with a single faint
                // corner becomes a quad (two triangles).
                float[] x = {0, 1, 0}, y = {0, 0, 1}, z = {0, 0, 0};
                EffectDepth.forget();
                EffectDepth.clip(x, y, z, new float[]{1, 1, 1});
                EffectDepth.clip(x, y, z, new float[]{0, .1F, .2F});
                EffectDepth.clip(x, y, z, new float[]{1, 1, 0});
                int corners = EffectDepth.kept();
                EffectDepth.forget();
                PreviewQuiet.check(P, corners == 9, "effect depth keeps only the solid part of each triangle (" + corners + " corners)");
                camera(mc, METEOR_CAM, METEOR_LOOK);
                server(mc, p -> {
                    meteor = Meteors.drop(p.serverLevel(), LAND, false, 900, 0, null);
                    Meteors.fallen(meteor, 0.33F);
                });
            }
            case 30 -> shot("meteor-before");
            case 34 -> server(mc, p -> Meteors.fallen(meteor, 0.33F));
            case 40 -> {
                for (ClientMeteors.View v : ClientMeteors.views()) System.out.println(P + " meteor in front at " + v.sky(0));
                shot("meteor-in-front");
            }
            case 42 -> server(mc, p -> {
                Meteors.cancelAll();
                meteor = Meteors.drop(p.serverLevel(), LAND, false, 900, 0, null);
                Meteors.fallen(meteor, 0.12F);
            });
            case 48 -> {
                for (ClientMeteors.View v : ClientMeteors.views()) System.out.println(P + " meteor behind at " + v.sky(0));
                shot("meteor-behind");
            }
            case 50 -> server(mc, p -> Meteors.cancelAll());
            // ---- Chain Lightning just under the clouds' base, cloud behind it ----
            case 60 -> {
                camera(mc, BOLT_CAM, new Vec3(512, 190, 102));
                hover = new Vec3(500.5, 184, 100.5);
                server(mc, p -> stage(p, 184));
            }
            case 90 -> shot("bolt-before");
            case 92 -> server(mc, p -> ElectroMoves.press(p, ElectroMoves.Move.CHAIN, com.jayptucker.heroesevolved.newpower.Press.TAP));
            case 96 -> server(mc, p -> ElectroMoves.release(p, ElectroMoves.Move.CHAIN));
            case 100 -> shot("bolt-in-front");
            case 103 -> shot("bolt-in-front-b");
            // ---- The same bolt cast from inside the clouds, cloud in front of it ----
            case 130 -> {
                hover = new Vec3(500.5, 214, 100.5);
                server(mc, p -> stage(p, 214));
            }
            case 160 -> server(mc, p -> ElectroMoves.press(p, ElectroMoves.Move.CHAIN, com.jayptucker.heroesevolved.newpower.Press.TAP));
            case 164 -> server(mc, p -> ElectroMoves.release(p, ElectroMoves.Move.CHAIN));
            case 168 -> shot("bolt-behind");
            case 171 -> shot("bolt-behind-b");
            case 200 -> {
                System.out.println(P + "_RESULT " + (photos >= PHOTOS ? "PASS" : "FAIL") + ": " + photos + " photos");
                if (photos < PHOTOS) PreviewQuiet.report(P + " FAIL only " + photos + " photos");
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
            System.out.println("CLOUD_ORDER_CAPTURE " + pending);
        } catch (Exception ex) { PreviewQuiet.report(P + " FAIL capture " + pending + ": " + ex); }
        pending = null;
    }
}

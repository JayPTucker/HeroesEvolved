package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.MorphClient;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftForm;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftService;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.CatVariant;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.WolfVariants;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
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
 * Morph keeps a creature's coat: a chestnut (brown) wolf beside the shapeshifter who copied it, then both sitting (the
 * shapeshifter on Sneak), then a calico cat the same way. Staged 1600 blocks out on a superflat overworld; checks the
 * worn form carries the look, the client's stand-in wears it, and Sneak sits it.
 *
 * <pre>./gradlew runClient --init-script tools/morph-variants-preview.init.gradle</pre>
 * Screenshots go to build/morph-variants-preview/screenshots.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class MorphVariantsPreview {
    private static final String TAG = "MORPH_VARIANTS";
    private static final int X = 1600, Y = -60, Z = 1600;
    private static boolean started;
    private static int ticks, worldTicks;
    private static String pending;
    private static Mob real;

    private static void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(mc.player.getUUID())));
    }

    private static void shot(String name) { pending = "morph-variants-" + name + ".png"; }

    private static void camera(double x, double y, double z, double lx, double ly, double lz) {
        TempestCamera.fix(new Vec3(X + x, Y + y, Z + z), new Vec3(X + lx, Y + ly, Z + lz));
    }

    private static void stage(ServerPlayer p) {
        ServerLevel level = p.getServer().overworld();
        for (int cx = (X - 16) >> 4; cx <= (X + 16) >> 4; cx++)
            for (int cz = (Z - 16) >> 4; cz <= (Z + 24) >> 4; cz++) level.setChunkForced(cx, cz, true);
        for (int dx = -6; dx <= 8; dx++)
            for (int dz = 0; dz <= 14; dz++) {
                level.setBlockAndUpdate(new BlockPos(X + dx, Y - 1, Z + dz), Blocks.GRASS_BLOCK.defaultBlockState());
                for (int dy = 0; dy <= 3; dy++) level.setBlockAndUpdate(new BlockPos(X + dx, Y + dy, Z + dz), Blocks.AIR.defaultBlockState());
            }
        System.out.println(TAG + " staged in " + level.dimension().location() + " on " + level.getBlockState(new BlockPos(X, Y - 1, Z)));
    }

    /** The real creature, standing beside the shapeshifter, still and silent. */
    private static <T extends Mob> T beside(ServerPlayer p, EntityType<T> type) {
        if (real != null) real.discard();
        ServerLevel level = p.getServer().overworld();
        T mob = type.create(level);
        mob.setNoAi(true);
        mob.setSilent(true);
        mob.setPersistenceRequired();
        mob.moveTo(X + 2.0, Y, Z + 6.5, -60, 0);
        mob.setYHeadRot(-60);
        mob.setYBodyRot(-60);
        level.addFreshEntity(mob);
        real = mob;
        return mob;
    }

    private static void copy(ServerPlayer p, Mob mob) {
        p.teleportTo(p.getServer().overworld(), X + .5, Y, Z + 6.5, -60, 0);
        p.setDeltaMovement(Vec3.ZERO);
        ShapeshiftForm form = ShapeshiftService.formOf(mob);
        PreviewQuiet.check(TAG, form.look().isPresent(), "the " + form.name() + "'s form keeps its coat: " + form.key());
        PreviewQuiet.check(TAG, ShapeshiftService.morph(p, form), "taking the " + form.name() + "'s shape");
    }

    private static void sit(boolean sit) {
        if (real instanceof TamableAnimal pet) {
            var server = Minecraft.getInstance().getSingleplayerServer();
            server.execute(() -> pet.setInSittingPose(sit));
        }
        Minecraft.getInstance().options.keyShift.setDown(sit);
    }

    private static void checkClient(Minecraft mc, String what, boolean sitting, java.util.function.Predicate<net.minecraft.world.entity.LivingEntity> coat) {
        ShapeshiftForm form = MorphClient.form(mc.player.getId());
        var standIn = MorphClient.seenAs(mc.player);
        PreviewQuiet.check(TAG, form != null && form.look().isPresent(), what + ": the client's form has the look (" + form + ")");
        PreviewQuiet.check(TAG, standIn != null && coat.test(standIn), what + ": the stand-in wears the coat (" + standIn + ")");
        PreviewQuiet.check(TAG, standIn instanceof TamableAnimal pet && pet.isInSittingPose() == sitting,
                what + ": sitting=" + sitting + " (crouching=" + mc.player.isCrouching() + ")");
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("heroes.preview.morphvariants")) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("MorphVariants-" + System.currentTimeMillis(),
                    new LevelSettings("Morph variants preview", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        mc.getToasts().clear();
        int t = ++worldTicks;
        switch (t) {
            case 150 -> onServer(mc, p -> {
                p.getServer().overworld().setDayTime(6000);
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                        .assignDormant(ModAbilities.SHAPESHIFTING_ID).unlock(ModAbilities.SHAPESHIFTING_ID));
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.SHAPESHIFTING_ID));
                PlayerProgressionService.setPowerLevel(p, 20);
                PlayerEnergyService.setUnlimitedEnergy(p, true);
                com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
                stage(p);
                p.teleportTo(p.getServer().overworld(), X + .5, Y, Z + 6.5, -60, 0);
            });
            case 175 -> onServer(mc, p -> { p.removeAllEffects(); p.getAbilities().flying = false; p.onUpdateAbilities(); });
            case 180 -> {
                mc.options.hideGui = true;
                mc.gui.getChat().clearMessages(false);
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                camera(1.25, 1.3, 9.8, 1.25, .35, 6.5);
            }
            // A chestnut wolf and its copy.
            case 186 -> onServer(mc, p -> {
                Wolf wolf = beside(p, EntityType.WOLF);
                wolf.setVariant(p.registryAccess().registryOrThrow(Registries.WOLF_VARIANT).getHolderOrThrow(WolfVariants.CHESTNUT));
                copy(p, wolf);
            });
            case 250 -> checkClient(mc, "the wolf", false, s -> s instanceof Wolf w && w.getVariant().is(WolfVariants.CHESTNUT));
            case 254 -> shot("01-brown-wolf-and-its-form");
            case 258 -> sit(true);
            case 272 -> checkClient(mc, "the wolf on Sneak", true, s -> s instanceof Wolf w && w.getVariant().is(WolfVariants.CHESTNUT));
            case 274 -> shot("02-both-sitting");
            case 276 -> camera(1.25, .45, 8.4, 1.25, .3, 6.5);
            case 280 -> shot("03-sitting-at-ground-level");
            case 284 -> { sit(false); camera(1.25, 1.3, 9.8, 1.25, .35, 6.5); }
            case 292 -> checkClient(mc, "the wolf after Sneak", false, s -> s instanceof Wolf);
            // A calico cat and its copy.
            case 296 -> onServer(mc, p -> {
                Cat cat = beside(p, EntityType.CAT);
                cat.setVariant(BuiltInRegistries.CAT_VARIANT.getHolderOrThrow(CatVariant.CALICO));
                copy(p, cat);
            });
            case 360 -> checkClient(mc, "the cat", false, s -> s instanceof Cat c && c.getVariant().is(CatVariant.CALICO));
            case 364 -> shot("04-calico-cat-and-its-form");
            case 368 -> sit(true);
            case 382 -> checkClient(mc, "the cat on Sneak", true, s -> s instanceof Cat c && c.getVariant().is(CatVariant.CALICO));
            case 384 -> shot("05-cat-sitting");
            case 388 -> { sit(false); onServer(mc, ShapeshiftService::forget); }
            case 396 -> PreviewQuiet.quit();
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
            System.out.println(TAG + "_CAPTURE " + pending);
        } catch (Exception ex) { throw new RuntimeException(ex); }
        pending = null;
    }
}

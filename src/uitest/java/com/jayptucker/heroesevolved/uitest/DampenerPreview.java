package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.dampener.AbilityDampenerBlockEntity;
import com.jayptucker.heroesevolved.dampener.DampenerGeometry;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.dampener.Nullifier;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.weapons.PowerWeapons;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.npc.Villager;
import com.jayptucker.heroesevolved.village.VillagerMeltdown;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * The Ability Dampener and the Nullifier: a projector spinning up and holding its field (from outside, by day and by
 * night, and from inside), a powered and an unpowered projector side by side, the Nullifier firing at a husk and the
 * hit and collar that follow, the gun drinking from a projector, the gun held in first person, and a Nullifier round
 * cooling a villager in a meltdown. Then the Longshot (the Nullifier as a sniper rifle): held, down its scope and fired
 * by the player at a husk 71 blocks off, a stand's long shot from the side, and the hit and collar at the far end.
 * Staged 1700 blocks from spawn. Screenshots go to build/dampener-preview/screenshots.
 *
 * <pre>./gradlew runClient --init-script tools/dampener-preview.init.gradle</pre>
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class DampenerPreview {
    private static final int X = 1700, Y = -60, Z = 0;
    private static boolean started;
    private static int ticks, worldTicks;
    private static String pending;
    private static ArmorStand shooter;
    private static Mob husk;
    /** The villager in a meltdown the last scene cools, and the tick he was cooled (0: not yet). */
    private static Villager hot;
    private static volatile int cooledAt;
    /** The Longshot scenes: the stand that fires it, its far husk, and the ticks its shots left the muzzle (0: not yet). */
    private static ArmorStand sniper;
    private static Mob far;
    private static volatile int longFired, longHitFired;

    private static void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(mc.player.getUUID())));
    }

    private static void shot(String name) { pending = "dampener-" + name + ".png"; }

    private static BlockPos pylon() { return new BlockPos(X, Y, Z + 10); }

    private static void stage(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        for (int dx = -14; dx <= 14; dx++)
            for (int dz = -8; dz <= 26; dz++)
                level.setBlockAndUpdate(new BlockPos(X + dx, Y - 1, Z + dz),
                        ((dx + dz) % 5 == 0 ? Blocks.LIGHT_GRAY_CONCRETE : Blocks.GRAY_CONCRETE).defaultBlockState());
        // A wall through the middle of the field: it reaches through walls.
        for (int dx = 3; dx <= 4; dx++) for (int dy = 0; dy < 3; dy++) for (int dz = 6; dz <= 14; dz++)
            level.setBlockAndUpdate(new BlockPos(X + dx, Y + dy, Z + dz), Blocks.STONE_BRICKS.defaultBlockState());
        level.setBlockAndUpdate(pylon(), ModBlocks.ABILITY_DAMPENER.get().defaultBlockState());
        if (level.getBlockEntity(pylon()) instanceof AbilityDampenerBlockEntity field) field.fill(DampenerGeometry.CAPACITY);
        // An unpowered one beside it, to compare the faces.
        level.setBlockAndUpdate(pylon().offset(-2, 0, 0), ModBlocks.ABILITY_DAMPENER.get().defaultBlockState());
    }

    private static void view(Minecraft mc, double x, double y, double z, float yaw, float pitch) {
        onServer(mc, p -> {
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            p.teleportTo(p.serverLevel(), x, y, z, yaw, pitch);
        });
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("heroes.preview.dampener")) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Dampener-" + System.currentTimeMillis(),
                    new LevelSettings("Dampener preview", GameType.CREATIVE, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        int t = ++worldTicks;
        if (t >= 510 && t <= 532 && t % 8 == 6 && cooledAt == 0) onServer(mc, p -> {
            if (PowerWeapons.rounds(shooter.getMainHandItem()) <= 1) PowerWeapons.reload(shooter.getMainHandItem());
            System.out.println("DAMPENER_FIRE_HOT " + PowerWeapons.fire(shooter, hot.getBoundingBox().getCenter()));
        });
        // The moment the round lands he cools: photograph the flash it leaves.
        if (t > 510 && cooledAt == 0 && hot != null) {
            int now = t;
            onServer(mc, p -> {
                if (!VillagerMeltdown.critical(hot) && cooledAt == 0) { cooledAt = now; System.out.println("DAMPENER_COOLED t=" + now); }
            });
        }
        if (cooledAt > 0 && (t == cooledAt + 1 || t == cooledAt + 4)) shot("14-cooled-" + (t == cooledAt + 1 ? "a" : "b"));
        longshot(mc, t);
        if (t >= 330 && t <= 372 && t % 8 == 2) onServer(mc, p -> {
            if (PowerWeapons.rounds(shooter.getMainHandItem()) <= 1) PowerWeapons.reload(shooter.getMainHandItem());
            System.out.println("DAMPENER_FIRE " + PowerWeapons.fire(shooter, husk.getBoundingBox().getCenter()));
        });
        switch (t) {
            case 150 -> onServer(mc, p -> {
                p.serverLevel().setDayTime(6000);
                p.getAbilities().invulnerable = true; p.getAbilities().mayfly = true; p.getAbilities().flying = true; p.onUpdateAbilities();
                p.teleportTo(p.serverLevel(), X + 0.5, Y + 6, Z - 8.5, 0, 22);
                stage(p);
            });
            case 160 -> { mc.options.hideGui = true; mc.gui.getChat().clearMessages(false); }
            case 166 -> shot("1-spin-up");
            case 190 -> shot("2-field-day");
            case 196 -> view(mc, X - 14.5, Y + 3, Z + 2.5, -45, 8);
            case 206 -> shot("3-field-side");
            case 210 -> onServer(mc, p -> p.serverLevel().setDayTime(18000));
            case 224 -> view(mc, X + 0.5, Y + 6, Z - 8.5, 0, 22);
            case 236 -> shot("4-field-night");
            // Inside, looking out (first person).
            case 240 -> view(mc, X + 0.5, Y, Z + 6.5, 160, 4);
            case 254 -> { shot("5-inside"); onServer(mc, p -> System.out.println("DAMPENER_INSIDE dampened=" + Dampening.dampened(p))); }
            // The two faces up close.
            case 258 -> { onServer(mc, p -> p.serverLevel().setDayTime(6000)); view(mc, X - 0.5, Y + 1.6, Z + 7.0, 0, 30); }
            case 270 -> shot("6-faces");
            // The Nullifier: a stand fires at a husk across the range.
            case 300 -> onServer(mc, p -> {
                ServerLevel level = p.serverLevel();
                level.getBlockEntity(pylon(), ModBlocks.ABILITY_DAMPENER_ENTITY.get()).ifPresent(f -> {
                    // Switch the field off so the shot is seen on its own.
                    if (f.enabled()) level.setBlockAndUpdate(pylon().above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
                });
                shooter = new ArmorStand(EntityType.ARMOR_STAND, level);
                shooter.moveTo(X - 9.5, Y, Z + 18.5, -90, 0);
                shooter.setShowArms(true);
                shooter.setItemSlot(EquipmentSlot.MAINHAND, PowerWeapons.gun(PowerWeapons.DAMPENER_GUN));
                level.addFreshEntity(shooter);
                PowerWeapons.draw(shooter);
                husk = EntityType.HUSK.create(level);
                husk.moveTo(X + 1.5, Y, Z + 18.5, 90, 0);
                husk.setNoAi(true);
                husk.setPersistenceRequired();
                level.addFreshEntity(husk);
            });
            case 310 -> view(mc, X - 4.5, Y + 3.5, Z + 12.5, 0, 22);
            // Down the sights: from the hip a pistol round scatters three degrees and can miss.
            case 320 -> onServer(mc, p -> PowerWeapons.aim(shooter, true));
            case 331 -> shot("7-shot-a");
            case 333 -> shot("7-shot-b");
            case 336 -> shot("8-hit");
            case 352 -> shot("9-collar");
            case 376 -> onServer(mc, p -> System.out.println("DAMPENER_HUSK struck=" + Dampening.struck(husk)));
            // Charging the gun from the projector, first person.
            case 380 -> onServer(mc, p -> {
                p.setItemInHand(InteractionHand.MAIN_HAND, PowerWeapons.gun(PowerWeapons.DAMPENER_GUN));
                p.teleportTo(p.serverLevel(), X + 0.5, Y, Z + 7.5, 0, 25);
            });
            case 392 -> { mc.options.hideGui = false; onServer(mc, p -> System.out.println("DAMPENER_CHARGE moved="
                    + Nullifier.charge(p, p.getMainHandItem(), pylon()) + " rounds=" + Nullifier.rounds(p.getMainHandItem()))); }
            case 396 -> shot("10-charge-a");
            case 402 -> shot("10-charge-b");
            case 420 -> { mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); onServer(mc, p -> Nullifier.charge(p, p.getMainHandItem(), pylon())); }
            case 426 -> shot("11-charge-front");
            case 440 -> { mc.options.setCameraType(CameraType.FIRST_PERSON); onServer(mc, p -> p.teleportTo(p.serverLevel(), X + 0.5, Y, Z - 4.5, 0, 4)); }
            case 470 -> shot("12-held");
            // A villager in a meltdown, and a Nullifier round that cools him.
            case 480 -> onServer(mc, p -> {
                ServerLevel level = p.serverLevel();
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                shooter.moveTo(X - 9.5, Y, Z + 24.5, -90, 0);
                hot = EntityType.VILLAGER.create(level);
                hot.moveTo(X + 1.5, Y, Z + 24.5, 90, 0);
                hot.setNoAi(true);
                hot.setPersistenceRequired();
                level.addFreshEntity(hot);
                System.out.println("DAMPENER_MELTDOWN started=" + (VillagerMeltdown.start(hot, 6000) != null));
            });
            case 486 -> { mc.options.setCameraType(CameraType.FIRST_PERSON); view(mc, X - 3.5, Y + 3.0, Z + 14.0, 0, 14); }
            case 506 -> shot("13-meltdown");
            case 540 -> {
                shot("15-cooled-after");
                PreviewQuiet.check("DAMPENER", cooledAt > 0 && hot != null && hot.isAlive(), "a Nullifier round cools a villager in a meltdown (cooled at " + cooledAt + ")");
            }
            case 712 -> PreviewQuiet.quit();
            default -> { }
        }
    }

    /** Fires the Longshot stand at its husk until TaCZ takes the shot, working the bolt when it asks, and notes the tick. */
    private static void fireLong(Minecraft mc, int t, boolean second) {
        onServer(mc, p -> {
            if ((second ? longHitFired : longFired) > 0) return;
            if (PowerWeapons.rounds(sniper.getMainHandItem()) <= 1) PowerWeapons.reload(sniper.getMainHandItem());
            String result = PowerWeapons.fire(sniper, far.getBoundingBox().getCenter());
            System.out.println("DAMPENER_LONGSHOT_FIRE " + result);
            if ("NEED_BOLT".equals(result)) PowerWeapons.bolt(sniper);
            if ("SUCCESS".equals(result)) { if (second) longHitFired = t; else longFired = t; }
        });
    }

    private static void longshot(Minecraft mc, int t) {
        if (t >= 636 && t <= 650 && longFired == 0) fireLong(mc, t, false);
        if (longFired > 0 && (t == longFired + 1 || t == longFired + 3)) shot("19-longshot-side-" + (t == longFired + 1 ? "a" : "b"));
        if (t >= 664 && t <= 690 && longHitFired == 0) fireLong(mc, t, true);
        if (longHitFired > 0 && t == longHitFired + 3) shot("20-longshot-hit");
        if (longHitFired > 0 && t == longHitFired + 16) shot("21-longshot-collar");
        switch (t) {
            // The player holds the Longshot 71 blocks from a husk, looks down the scope and fires.
            case 550 -> onServer(mc, p -> {
                ServerLevel level = p.serverLevel();
                if (hot != null) { VillagerMeltdown.cancel(hot); hot.discard(); }
                if (shooter != null) shooter.discard();
                if (husk != null) husk.discard();
                far = EntityType.HUSK.create(level);
                far.moveTo(X + 50.5, Y, Z + 34.5, 90, 0);
                far.setNoAi(true);
                far.setPersistenceRequired();
                level.addFreshEntity(far);
                p.setItemInHand(InteractionHand.MAIN_HAND, Nullifier.longshot());
                // Eye to the husk's middle: 71 blocks along +x, 0.6 down.
                p.teleportTo(level, X - 20.5, Y, Z + 34.5, -90, (float) Math.toDegrees(Math.atan2(0.62, 71)));
            });
            case 552 -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.options.hideGui = false;
                mc.gui.getChat().clearMessages(false);
                mc.getToasts().clear();
            }
            case 566 -> shot("16-longshot-held");
            // TaCZ reads its aim key every tick (hold to aim), so hold the key down.
            case 568 -> com.tacz.guns.client.input.AimKey.AIM_KEY.setDown(true);
            case 590 -> shot("17-longshot-scope");
            case 592 -> System.out.println("DAMPENER_LONGSHOT_PLAYER " + com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator.fromLocalPlayer(mc.player).shoot());
            case 593 -> shot("18-longshot-fired");
            case 606 -> onServer(mc, p -> System.out.println("DAMPENER_LONGSHOT_PLAYER_HIT struck=" + Dampening.struck(far)));
            // A stand fires it from the side, so the whole 71-block shot is in frame; then the far end up close.
            case 610 -> {
                com.tacz.guns.client.input.AimKey.AIM_KEY.setDown(false);
                mc.options.hideGui = true;
                onServer(mc, p -> {
                    ServerLevel level = p.serverLevel();
                    p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    far.removeAllEffects();
                    sniper = new ArmorStand(EntityType.ARMOR_STAND, level);
                    sniper.moveTo(X - 20.5, Y, Z + 34.5, -90, 0);
                    sniper.setShowArms(true);
                    sniper.setItemSlot(EquipmentSlot.MAINHAND, Nullifier.longshot());
                    level.addFreshEntity(sniper);
                    PowerWeapons.draw(sniper);
                    // Setting down for the scoped shot ended the flight: fly again, or the camera falls.
                    p.getAbilities().flying = true;
                    p.onUpdateAbilities();
                    p.teleportTo(level, X + 15.5, Y + 16, Z + 4.5, 0, 26);
                });
            }
            case 626 -> onServer(mc, p -> PowerWeapons.aim(sniper, true));
            case 656 -> view(mc, X + 44.5, Y + 2.5, Z + 28.5, -45, 12);
            case 700 -> onServer(mc, p -> {
                boolean struck = Dampening.struck(far);
                System.out.println("DAMPENER_LONGSHOT_HUSK struck=" + struck);
                PreviewQuiet.check("DAMPENER", struck && longFired > 0 && longHitFired > 0, "a Longshot round dampens a husk 71 blocks away");
            });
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
            System.out.println("DAMPENER_CAPTURE " + pending);
        } catch (Exception ex) { throw new RuntimeException(ex); }
        pending = null;
    }
}

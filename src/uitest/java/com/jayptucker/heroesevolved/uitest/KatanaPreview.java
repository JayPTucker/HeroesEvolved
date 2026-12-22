package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.sword.Katana;
import net.minecraft.Util;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Hiro's sword drawn, swung and put away (sword/KatanaMotion). Three parts, one after another: the sheath on the back over
 * each kind of gear; every move stepped through exact ages on a clock of the preview's own, from two sides and in first
 * person, the cuts chained; then played for real with the attack key and the number keys, checking which move each gives
 * and that the blow still lands. {@code -Ponly=worn,third,first,live} runs some of them. Screenshots go to
 * build/katana-preview/screenshots; {@code tools/katana-sheet.py} lays the strips out on one sheet each.
 *
 * <pre>./gradlew runClient --init-script tools/katana-preview.init.gradle</pre>
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class KatanaPreview {
    private static final int X = 1900, Y = -60, Z = 0;
    private static final Vec3 P = new Vec3(X + .5, Y, Z + .5);
    private static final float[] CUT = {.35F, .75F, 1.25F, 1.75F, 2, 2.25F, 2.5F, 3, 4.25F, 7, 11},
            DRAW = {1, 2, 2.75F, 3.5F, 4, 4.5F, 5.25F, 6, 6.75F, 8, 10}, SHEATHE = {1, 2, 3, 3.75F, 5, 5.5F, 6, 7, 8.5F, 10, 12};

    /** One thing done on one frame; {@code until} holds the next back until it is true (or two seconds pass). */
    private record Step(Runnable run, BooleanSupplier until) {}

    private static final ArrayDeque<Step> STEPS = new ArrayDeque<>();
    private static boolean started, staged;
    private static int ticks, worldTicks;
    private static long clock, waited;
    private static Step current;
    private static String pending;

    private static Minecraft mc() { return Minecraft.getInstance(); }
    private static boolean only(String part) {
        String parts = System.getProperty("heroes.preview.katana.only", "");
        return parts.isEmpty() || List.of(parts.split(",")).contains(part);
    }

    private static void server(Consumer<ServerPlayer> action) {
        var server = mc().getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(mc().player.getUUID())));
    }

    private static void step(Runnable run) { STEPS.add(new Step(run, () -> true)); }
    private static void step(Runnable run, BooleanSupplier until) { STEPS.add(new Step(run, until)); }
    private static void ticks(int n) {
        int[] end = {0};
        STEPS.add(new Step(() -> end[0] = worldTicks + n, () -> worldTicks >= end[0]));
    }
    private static void shot(String name) { step(() -> pending = name + ".png", () -> pending == null); }

    private static void camera(Vec3 at, Vec3 look) {
        mc().options.setCameraType(CameraType.THIRD_PERSON_BACK);
        mc().options.hideGui = true;
        TempestCamera.fix(at, look);
    }

    private static void eyes() {
        TempestCamera.fix(null, null);
        mc().options.setCameraType(CameraType.FIRST_PERSON);
        mc().options.hideGui = false;       // F1 hides the hand too
        mc().gui.getChat().clearMessages(false);
        mc().getToasts().clear();
    }

    private static void slot(int slot) { step(() -> mc().player.getInventory().selected = slot); }

    /** Plays moves on the preview's clock, a quarter tick a frame, photographing each age asked for. */
    private static void strip(String name, float[] ages, ArmPose... moves) {
        step(() -> { clock = Util.getMillis(); ClientArmPoseState.clock(() -> clock); });
        for (int i = 0; i < 4; i++) step(() -> clock += 100);
        for (ArmPose move : moves) {
            boolean last = move == moves[moves.length - 1];
            step(() -> ClientArmPoseState.set(mc().player.getId(), move, Katana.length(move)));
            for (float age = 0; age <= (last ? 12.75F : 9); age += .25F) {
                for (float want : ages) if (last && want < age && want > age - .25F) {
                    // An age between two quarters: there and back.
                    float ahead = age - want;
                    step(() -> clock -= (long) (ahead * 50));
                    shot(String.format("%s-%05.2f", name, want));
                    step(() -> clock += (long) (ahead * 50));
                }
                for (float want : ages) if (last && want == age) shot(String.format("%s-%05.2f", name, want));
                step(() -> clock += 12);
                if (Math.round(age * 4) % 2 == 1) step(() -> clock += 1);
            }
        }
        step(() -> ClientArmPoseState.clock(null));
    }

    private static void wear(ItemStack chest) { server(p -> p.setItemSlot(EquipmentSlot.CHEST, chest)); }

    private static void plan() {
        Vec3 back = P.add(-1.0, 1.75, 2.3), side = P.add(2.3, 1.5, 1.0), front = P.add(.9, 1.55, -2.4), chest = P.add(0, 1.05, 0);
        slot(1);
        if (only("worn")) {
            String[] names = {"plain", "netherite", "elytra", "suit"};
            ItemStack[] gear = {ItemStack.EMPTY, new ItemStack(Items.NETHERITE_CHESTPLATE), new ItemStack(Items.ELYTRA),
                    new ItemStack(com.jayptucker.heroesevolved.hazard.SuitItems.RADIATION_COAT.get())};
            for (int i = 0; i < names.length; i++) {
                ItemStack on = gear[i];
                String name = "worn-" + names[i];
                step(() -> wear(on));
                ticks(6);
                step(() -> camera(back, chest)); ticks(4); shot(name + "-1back");
                step(() -> camera(side, chest)); ticks(2); shot(name + "-2side");
                step(() -> camera(front, chest)); ticks(2); shot(name + "-3front");
            }
            step(() -> wear(ItemStack.EMPTY));
            slot(0); ticks(20);
            step(() -> camera(back, chest)); ticks(3); shot("worn-held-1back");
            step(() -> camera(P.add(-.55, 2.1, 1.0), P.add(.15, 1.35, .1))); ticks(3); shot("worn-held-2mouth");
            slot(1); ticks(20);
            step(() -> camera(P.add(-.6, 1.5, 1.35), P.add(0, 1.1, 0))); ticks(3); shot("worn-close-1back");
            step(() -> camera(P.add(.25, 1.35, -1.35), P.add(0, 1.15, 0))); ticks(3); shot("worn-close-2front");
            step(() -> { eyes(); mc().options.hideGui = false; mc().getToasts().clear(); mc().setScreen(new InventoryScreen(mc().player)); });
            ticks(6); shot("worn-inventory");
            step(() -> { mc().setScreen(null); mc().options.hideGui = true; });
            step(() -> mc().options.mainHand().set(HumanoidArm.LEFT)); step(() -> mc().options.broadcastOptions()); ticks(8);
            step(() -> camera(back.add(2, 0, 0), chest)); ticks(3); shot("worn-left-1back");
            slot(0); ticks(20);
            step(KatanaPreview::eyes); ticks(3); shot("worn-left-2eyes");
            step(() -> mc().options.mainHand().set(HumanoidArm.RIGHT)); step(() -> mc().options.broadcastOptions()); ticks(8);
        }
        ArmPose kesa = ArmPose.KATANA_KESA, kiri = ArmPose.KATANA_KIRIAGE, yoko = ArmPose.KATANA_YOKO, kara = ArmPose.KATANA_KARATAKE;
        for (int view = 0; view < 3; view++) {
            if (!only(view == 2 ? "first" : "third")) continue;
            String at = new String[]{"a-front", "b-back", "c-eyes"}[view];
            int v = view;
            slot(0); ticks(24);
            step(() -> { if (v == 0) camera(P.add(1.9, 1.7, -2.6), P.add(0, 1.0, -.2)); else if (v == 1) camera(P.add(1.5, 1.9, 2.9), P.add(0, 1.0, 0)); else eyes(); });
            ticks(4);
            strip("1kesa-" + at, CUT, kesa);
            strip("2kiriage-" + at, CUT, kesa, kiri);
            strip("3yoko-" + at, CUT, kiri, yoko);
            strip("4karatake-" + at, CUT, yoko, kara);
            strip("5tsuki-" + at, CUT, ArmPose.KATANA_TSUKI);
            strip("6draw-" + at, DRAW, ArmPose.KATANA_DRAW);
            slot(1); ticks(30);
            strip("7sheathe-" + at, SHEATHE, ArmPose.KATANA_SHEATHE);
        }
        if (only("live")) live();
        ticks(5);
        step(PreviewQuiet::quit, () -> false);
    }

    private static final List<ArmPose> SEEN = new ArrayList<>();
    private static float health;

    private static void press() { KeyMapping.click(mc().options.keyAttack.getKey()); }

    private static void saw(String what, ArmPose want) {
        step(() -> {
            ArmPose got = ClientArmPoseState.get(mc().player.getId());
            PreviewQuiet.check("KATANA", got == want, what + ": " + got);
            server(p -> SEEN.add(ArmPosePayload.playing(p)));
        });
    }

    private static void live() {
        step(() -> { eyes(); mc().player.setXRot(-20); });
        slot(1); ticks(30);
        slot(0); ticks(2); saw("taking it in hand draws it", ArmPose.KATANA_DRAW); ticks(20);
        ArmPose[] chain = {ArmPose.KATANA_KESA, ArmPose.KATANA_KIRIAGE, ArmPose.KATANA_YOKO, ArmPose.KATANA_KARATAKE, ArmPose.KATANA_KESA};
        for (int i = 0; i < chain.length; i++) { step(KatanaPreview::press); ticks(2); saw("click " + (i + 1), chain[i]); ticks(10); }
        ticks(24); step(KatanaPreview::press); ticks(2); saw("after a rest it starts again", ArmPose.KATANA_KESA); ticks(12);
        slot(1); ticks(2); saw("changing to something else puts it away", ArmPose.KATANA_SHEATHE); ticks(24);
        slot(0); ticks(2); slot(1); ticks(2); saw("scrolled past, it stays in the sheath", null); ticks(10);
        step(() -> server(p -> PreviewQuiet.check("KATANA", SEEN.size() == 9 && SEEN.get(0) == ArmPose.KATANA_DRAW && SEEN.get(1) == ArmPose.KATANA_KESA
                && SEEN.get(4) == ArmPose.KATANA_KARATAKE && SEEN.get(7) == ArmPose.KATANA_SHEATHE, "the server passed them on: " + SEEN)));
        // A blow on something, seen from outside.
        slot(0); ticks(20);
        step(() -> server(p -> {
            Zombie z = EntityType.ZOMBIE.create(p.serverLevel());
            z.moveTo(P.x, P.y, P.z - 2.1, 0, 0);
            z.setNoAi(true); z.setPersistenceRequired(); z.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
            p.serverLevel().addFreshEntity(z);
        }));
        ticks(8);
        step(() -> { mc().player.setXRot(8); mc().player.setYRot(180); });
        ticks(3);
        step(() -> server(p -> health = p.serverLevel().getEntitiesOfClass(Zombie.class, p.getBoundingBox().inflate(5)).getFirst().getHealth()));
        step(() -> camera(P.add(2.9, 1.6, -.9), P.add(0, 1.0, -1.0)));
        ticks(3);
        step(KatanaPreview::press); ticks(2); shot("8live-1"); ticks(1); shot("8live-2"); ticks(9);
        step(() -> server(p -> {
            float now = p.serverLevel().getEntitiesOfClass(Zombie.class, p.getBoundingBox().inflate(5)).stream().findFirst().map(Zombie::getHealth).orElse(0F);
            PreviewQuiet.check("KATANA", health - now >= 7, "the blow lands as before: " + health + " to " + now);
        }));
        ticks(3);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("heroes.preview.katana")) return;
        var mc = mc();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Katana-" + System.currentTimeMillis(),
                    new LevelSettings("Katana preview", GameType.SURVIVAL, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(78L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (++worldTicks == 120) server(p -> {
            ServerLevel level = p.serverLevel();
            level.setDayTime(6000);
            for (int dx = -6; dx <= 6; dx++) for (int dz = -8; dz <= 6; dz++)
                level.setBlockAndUpdate(new BlockPos(X + dx, Y - 1, Z + dz), Blocks.SMOOTH_STONE.defaultBlockState());
            p.getAbilities().invulnerable = true;
            p.onUpdateAbilities();
            p.teleportTo(level, P.x, P.y, P.z, 180, 5);
            p.getInventory().clearContent();
            p.getInventory().setItem(0, new ItemStack(ModItems.HIRO_SWORD.get()));
        });
        if (worldTicks == 160) {
            mc.options.hideGui = true;
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            plan();
            staged = true;
        }
    }

    /** First person needs the hand, which F1 hides: so the hand and the crosshair without the rest of the HUD. */
    @SubscribeEvent public static void hud(net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre e) {
        if (staged && mc().screen == null && !e.getName().equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.CROSSHAIR)) e.setCanceled(true);
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (!staged) return;
        var mc = mc();
        if (pending != null) {
            try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
                Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
                Files.createDirectories(out.getParent());
                image.writeToFile(out);
            } catch (Exception ex) { throw new RuntimeException(ex); }
            pending = null;
        }
        if (current != null && !current.until.getAsBoolean() && Util.getMillis() - waited < 4000) return;
        current = STEPS.poll();
        waited = Util.getMillis();
        if (current != null) current.run.run();
    }
}

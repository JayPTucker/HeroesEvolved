package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.item.LighthouseLensItem;
import com.jayptucker.heroesevolved.item.RelicsWorn;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.relic.RelicMoves;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.Util;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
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
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Every relic as a thing: in the hand (others' eyes and your own), on the ground, in a slot, and on the body from the front, the side and
 * behind, bare and over armour, standing and walking, at noon and at night. {@code -Ponly=held,worn,close,mark,hud,night,lens,needle,apart} runs some of them.
 * And what each does for whoever hasn't got its power (relic/RelicMoves): {@code -Ponly=lens,needle,apart}.
 * Screenshots go to build/relics-preview/screenshots.
 *
 * <pre>py -3 tools/preview.py relics</pre>
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class RelicsPreview {
    private static final int X = 1900, Y = -60, Z = 0;
    private static final Vec3 P = new Vec3(X + .5, Y, Z + .5), BODY = P.add(0, 1.05, 0);
    private static final Vec3 BACK = P.add(-1.0, 1.6, 2.2), SIDE = P.add(2.3, 1.3, -.7), OTHER = P.add(-2.1, 1.3, -1.1), FRONT = P.add(.5, 1.35, -2.4);

    private record Step(Runnable run, BooleanSupplier until) {}
    private static final ArrayDeque<Step> STEPS = new ArrayDeque<>();
    private static boolean started, staged;
    private static int ticks, worldTicks;
    private static long waited;
    private static Step current;
    private static String pending;
    /** The ability HUD in the picture, for the relic's own ring. */
    private static boolean ownHud;

    private static Minecraft mc() { return Minecraft.getInstance(); }
    private static boolean only(String part) {
        String parts = System.getProperty("heroes.preview.relics.only", "");
        return parts.isEmpty() || List.of(parts.split(",")).contains(part);
    }
    private static void server(Consumer<ServerPlayer> action) {
        var server = mc().getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(mc().player.getUUID())));
    }
    private static void step(Runnable run) { STEPS.add(new Step(run, () -> true)); }
    private static void ticks(int n) {
        int[] end = {0};
        STEPS.add(new Step(() -> end[0] = worldTicks + n, () -> worldTicks >= end[0]));
    }
    private static void shot(String name) { STEPS.add(new Step(() -> pending = name + ".png", () -> pending == null)); }
    private static void camera(Vec3 at, Vec3 look) {
        mc().options.setCameraType(CameraType.THIRD_PERSON_BACK);
        mc().options.hideGui = true;
        TempestCamera.fix(at, look);
    }
    private static void eyes() {
        TempestCamera.fix(null, null);
        mc().options.setCameraType(CameraType.FIRST_PERSON);
        mc().options.hideGui = false;
        mc().gui.getChat().clearMessages(false);
        mc().getToasts().clear();
    }
    private static void look(String name, Vec3 at, Vec3 what) { step(() -> camera(at, what)); ticks(3); shot(name); }

    private static ItemStack relic(String name) {
        Item item = switch (name) {
            case "compass" -> ModItems.SHIPS_COMPASS.get();
            case "hilt" -> ModItems.HIRO_SWORD_SHARDS.get();
            case "necklace" -> ModItems.HAITIAN_NECKLACE.get();
            case "sword" -> ModItems.HIRO_SWORD.get();
            case "lamp" -> ModItems.RED_SIGNAL_LAMP.get();
            default -> ModItems.LIGHTHOUSE_LENS.get();
        };
        ItemStack stack = new ItemStack(item);
        if (name.startsWith("lens-")) LighthouseLensItem.light(stack, Integer.parseInt(name.substring(5)) / 3F);
        return stack;
    }

    /** These and nothing else, put on by using them, as a player would, and then out of the hand into the pack. */
    private static void wear(String... names) {
        step(() -> server(p -> {
            p.getInventory().clearContent();
            for (int i = 0; i < names.length; i++) {
                ItemStack stack = relic(names[i]);
                p.setItemInHand(InteractionHand.MAIN_HAND, stack);
                if (stack.is(ModItems.HAITIAN_NECKLACE.get())) ModItems.HAITIAN_NECKLACE.get().use(p.serverLevel(), p, InteractionHand.MAIN_HAND);
                else if (!stack.is(ModItems.HIRO_SWORD_SHARDS.get()) && !stack.is(ModItems.HIRO_SWORD.get())) RelicsWorn.toggle(p, stack);
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                p.getInventory().setItem(20 + i, stack);
            }
        }));
        ticks(12);
        step(() -> { mc().gui.getChat().clearMessages(false); mc().gui.setOverlayMessage(net.minecraft.network.chat.Component.empty(), false); });
    }
    private static void gear(EquipmentSlot slot, Item item) { step(() -> server(p -> p.setItemSlot(slot, new ItemStack(item)))); }
    private static void time(int t) { step(() -> server(p -> p.serverLevel().setDayTime(t))); }

    private static void plan() {
        if (only("held")) {
            for (String name : new String[] {"compass", "lens-0", "lens-3", "necklace", "hilt"}) {
                step(() -> server(p -> { p.getInventory().clearContent(); p.setItemInHand(InteractionHand.MAIN_HAND, relic(name)); }));
                ticks(16);
                look("held-" + name + "-1front", FRONT.add(.6, 0, .4), BODY);
                look("held-" + name + "-2side", P.add(2.1, 1.3, -.3), BODY.add(0, -.1, -.2));
                step(RelicsPreview::eyes); ticks(4); shot("held-" + name + "-3eyes");
            }
            step(() -> server(p -> {
                p.getInventory().clearContent();
                String[] all = {"compass", "lens-0", "lens-1", "lens-2", "lens-3", "necklace", "hilt"};
                for (int i = 0; i < all.length; i++) {
                    p.getInventory().setItem(9 + i, relic(all[i]));
                    ItemEntity on = new ItemEntity(p.serverLevel(), P.x - 2.1 + .7 * i, P.y + .1, P.z - 2, relic(all[i]), 0, 0, 0);
                    on.setNeverPickUp();
                    p.serverLevel().addFreshEntity(on);
                }
                p.getInventory().setItem(17, new ItemStack(ModItems.HIRO_SWORD.get()));
            }));
            ticks(10);
            look("ground", P.add(0, 1.3, -.2), P.add(0, .25, -2));
            step(() -> { eyes(); mc().setScreen(new InventoryScreen(mc().player)); });
            ticks(6); shot("pack");
            step(() -> { mc().setScreen(null); server(p -> p.serverLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(8)).forEach(net.minecraft.world.entity.Entity::discard)); });
        }
        if (only("worn")) {
            for (String[] set : new String[][] {{"compass"}, {"lens-3"}, {"compass", "hilt"}, {"lens-1", "hilt"}, {"necklace"}}) {
                wear(set);
                String name = "worn-" + String.join("+", set);
                look(name + "-1front", FRONT, BODY);
                look(name + "-2side", SIDE, BODY);
                look(name + "-3other", OTHER, BODY);
                look(name + "-4back", BACK, BODY);
            }
            step(() -> mc().options.keyUp.setDown(true));
            wear("compass", "hilt");
            step(() -> camera(mc().player.position().add(-.8, 1.4, 1.6), mc().player.position().add(0, .9, -.8))); ticks(1); shot("walking-behind");
            for (int i = 0; i < 4; i++) {
                step(() -> camera(mc().player.position().add(.5, 1.2, -3.2), mc().player.position().add(0, .9, -.6)));
                ticks(i == 0 ? 1 : 2); shot("walking-" + i);
            }
            step(() -> { mc().options.keyUp.setDown(false); server(p -> p.teleportTo(p.serverLevel(), P.x, P.y, P.z, 180, 5)); });
            ticks(12);
            gear(EquipmentSlot.CHEST, Items.IRON_CHESTPLATE); gear(EquipmentSlot.LEGS, Items.IRON_LEGGINGS);
            for (String[] set : new String[][] {{"lens-2", "hilt"}, {"compass", "hilt"}}) {
                wear(set);
                gear(EquipmentSlot.CHEST, Items.IRON_CHESTPLATE); gear(EquipmentSlot.LEGS, Items.IRON_LEGGINGS);
                ticks(5);
                look("armour-" + set[0] + "-1front", FRONT, BODY);
                look("armour-" + set[0] + "-2other", OTHER, BODY);
                look("armour-" + set[0] + "-3back", BACK, BODY);
            }
            gear(EquipmentSlot.CHEST, Items.AIR); gear(EquipmentSlot.LEGS, Items.AIR);
        }
        if (only("close")) {
            wear("compass", "hilt");
            look("close-compass", P.add(-.35, .95, -1.15), P.add(-.15, .75, 0));
            look("close-hilt", P.add(-.45, 1.05, 1.35), P.add(0, .8, 0));
            look("close-hilt-blade", P.add(-.9, 1.0, 1.0), P.add(-.1, .75, .1));
            look("close-hilt-under", P.add(-.35, 1.7, .95), P.add(-.1, .75, .15));
            look("close-hilt-side", P.add(1.5, 1.05, .5), P.add(0, .8, 0));
            wear("lens-3");
            look("close-lens", P.add(.1, 1.35, -1.2), P.add(0, 1.15, 0));
        }
        if (only("belt")) {
            // Somebody with no Worldwalking picks the hilt up and puts it by: it is in the belt from then on, not for a blink.
            powerless();
            step(() -> server(p -> { p.getInventory().clearContent(); p.setItemInHand(InteractionHand.MAIN_HAND, relic("hilt")); })); ticks(12);
            look("belt-1-in-hand", BACK, BODY);
            step(() -> mc().player.getInventory().selected = 4);
            shot("belt-2-put-by"); ticks(3); shot("belt-3"); ticks(20); shot("belt-4-a-second-later");
            step(() -> mc().player.getInventory().selected = 0); ticks(6);
        }
        if (only("mark")) {
            // The one shape on all three (tools/hiro_mark.py). With no power: a Worldwalker's cracks would lie over it.
            powerless();
            wear("necklace");
            look("mark-necklace", P.add(.1, 1.3, -.95), P.add(-.02, 1.12, 0));
            look("mark-necklace-far", FRONT, BODY);
            wear("hilt");
            step(() -> server(p -> RelicsWorn.toggle(p, p.getInventory().getItem(20)))); ticks(8);
            look("mark-hilt", P.add(-.25, .95, .9), P.add(.03, .8, .1));
            wear("sword");
            look("mark-sword-back", P.add(-1.0, 1.9, .75), P.add(-.2, 1.5, .15));
            step(() -> server(p -> {
                p.getInventory().clearContent();
                var frame = new net.minecraft.world.entity.decoration.ItemFrame(p.serverLevel(), new BlockPos(X, Y + 1, Z - 3), net.minecraft.core.Direction.NORTH);
                p.serverLevel().setBlockAndUpdate(new BlockPos(X, Y + 1, Z - 2), Blocks.QUARTZ_BLOCK.defaultBlockState());
                frame.setItem(relic("sword"), false);
                p.serverLevel().addFreshEntity(frame);
            }));
            ticks(8);
            look("mark-sword-frame", P.add(.35, 1.35, -3.5), P.add(.15, 1.35, -2.5));
            step(() -> server(p -> { p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.decoration.ItemFrame.class, p.getBoundingBox().inflate(8)).forEach(net.minecraft.world.entity.Entity::discard); p.serverLevel().setBlockAndUpdate(new BlockPos(X, Y + 1, Z - 2), Blocks.AIR.defaultBlockState()); }));
            for (String name : new String[] {"sword", "hilt", "necklace"}) {
                step(() -> server(p -> { p.getInventory().clearContent(); p.setItemInHand(InteractionHand.MAIN_HAND, relic(name)); }));
                ticks(16);
                look("mark-held-" + name, P.add(1.35, 1.0, -.75), P.add(.3, .8, -.25));
                step(RelicsPreview::eyes); ticks(4); shot("mark-eyes-" + name);
            }
            step(() -> server(p -> { p.getInventory().clearContent(); String[] all = {"sword", "hilt", "necklace"}; for (int i = 0; i < 3; i++) p.getInventory().setItem(9 + i, relic(all[i])); }));
            ticks(10);
            step(() -> { eyes(); mc().setScreen(new InventoryScreen(mc().player)); });
            ticks(6); shot("mark-pack");
            step(() -> mc().setScreen(null));
        }
        if (only("hud")) {
            powerless();
            for (String name : new String[] {"compass", "lens-2", "hilt"}) {
                wear(name);
                if (name.equals("hilt")) step(() -> server(p -> RelicsWorn.toggle(p, p.getInventory().getItem(20))));
                step(() -> { eyes(); ownHud = true; }); ticks(8);
                shot("hud-" + name + "-1ready");
                // (Nobody to be pulled to: the compass says so, and doesn't rest.)
                press(); ticks(30);
                shot("hud-" + name + "-2used");
                step(() -> ownHud = false); ticks(name.equals("compass") ? 10 : 210);
            }
            for (String name : new String[] {"compass", "lens-2", "hilt", "necklace"}) {
                step(() -> mc().setScreen(new net.minecraft.client.gui.screens.Screen(net.minecraft.network.chat.Component.empty()) {
                    @Override public void render(net.minecraft.client.gui.GuiGraphics g, int x, int y, float partial) {
                        g.fill(0, 0, width, height, 0xFF20242C);
                        ItemStack stack = relic(name);
                        g.renderTooltip(font, stack, 4, 24);
                        com.jayptucker.heroesevolved.client.PlayerGuidance.draw(g, com.jayptucker.heroesevolved.guidance.GuidanceData.Hint.RELIC);
                    }
                }));
                ticks(3); shot("hud-tip-" + name);
            }
            step(() -> mc().setScreen(null));
        }
        if (only("night")) {
            time(18000);
            wear("lens-3", "hilt");
            look("night-lens", FRONT, BODY);
            wear("compass", "hilt");
            look("night-compass", FRONT, BODY);
            time(6000);
        }
        lamp();
        moves();
        ticks(5);
        STEPS.add(new Step(PreviewQuiet::quit, () -> false));
    }

    // ------------------------------------------------------------------ what each does for whoever its power isn't

    private static ServerPlayer friend;
    private static final List<net.minecraft.world.entity.Entity> FOES = new java.util.ArrayList<>();

    /** The key, by somebody with no power at all and nothing in their hands. Rested first, so it answers each time. */
    private static void press() { step(() -> server(p -> { RelicMoves.rested(p); RelicMoves.press(p); })); }
    /** A photograph once {@code piece} is {@code age} ticks old, from {@code at} and to {@code what} off wherever they are then. */
    private static void when(Piece piece, float age, String name, Vec3 at, Vec3 what) {
        STEPS.add(new Step(() -> { if (at != null) camera(mc().player.position().add(at), mc().player.position().add(what)); },
                () -> SetPieceClient.boundTo(piece, mc().player.getId()) instanceof SetPieceClient.Active a && a.age(0) >= age));
        // (Aimed again where they are by now, on the frame that is taken.)
        STEPS.add(new Step(() -> { if (at != null) camera(mc().player.position().add(at), mc().player.position().add(what)); }, () -> true));
        shot(name);
    }
    private static void mob(net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.Mob> type, double x, double z) {
        step(() -> server(p -> {
            var mob = type.create(p.serverLevel());
            mob.moveTo(P.x + x, P.y, P.z + z, (float) (net.minecraft.util.Mth.atan2(-z, -x) * 57.3) - 90, 0);
            mob.setYBodyRot(mob.getYRot()); mob.setYHeadRot(mob.getYRot());
            mob.setNoAi(true);
            mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
            p.serverLevel().addFreshEntity(mob);
            FOES.add(mob);
        }));
    }
    private static void tidy() {
        step(() -> server(p -> {
            FOES.forEach(net.minecraft.world.entity.Entity::discard); FOES.clear();
            if (friend != null) { com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink.alone(); friend = null; }
            p.teleportTo(p.serverLevel(), P.x, P.y, P.z, 180, 5);
            for (BlockPos at : BlockPos.betweenClosed(X - 6, Y, Z - 20, X + 6, Y + 8, Z - 2)) p.serverLevel().setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
        }));
        ticks(6);
    }
    /** The arms go by real time, everything else by the world's: slowed, the arms go by the world's too, or they would be done before what they do. */
    private static void pace(float rate) {
        step(() -> {
            mc().getSingleplayerServer().tickRateManager().setTickRate(rate);
            com.jayptucker.heroesevolved.network.ClientArmPoseState.clock(rate == 20 ? null
                    : () -> (long) ((mc().level.getGameTime() % 24000 + mc().getTimer().getGameTimeDeltaPartialTick(true)) * 50));
        });
    }

    private static void powerless() {
        step(() -> server(p -> {
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
            com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
            p.setGameMode(GameType.SURVIVAL);
        }));
        ticks(20);
    }

    /** The Red Signal Lamp: held, on the ground, worn, over armour, at a run, and what it does for anybody and for a runner. */
    private static void lamp() {
        if (!only("lamp")) return;
        powerless();
        step(() -> server(p -> { p.getInventory().clearContent(); p.setItemInHand(InteractionHand.MAIN_HAND, relic("lamp")); })); ticks(12);
        look("lamp-held", P.add(1.6, 1.2, -1.6), P.add(.1, .9, 0));
        step(RelicsPreview::eyes); ticks(6); shot("lamp-held-eyes");
        step(() -> server(p -> { ItemEntity it = new ItemEntity(p.serverLevel(), P.x, P.y + .3, P.z - 2, relic("lamp"), 0, 0, 0); it.setNeverPickUp(); p.serverLevel().addFreshEntity(it); p.getInventory().clearContent(); })); ticks(10);
        look("lamp-ground", P.add(0, 1.0, -.6), P.add(0, .25, -2));
        step(() -> server(p -> p.serverLevel().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(8)).forEach(net.minecraft.world.entity.Entity::discard)));
        for (String[] set : new String[][] {{"lamp"}, {"lamp", "hilt"}}) {
            wear(set);
            String name = "lamp-worn-" + set.length;
            look(name + "-1front", FRONT, BODY); look(name + "-2side", SIDE, BODY); look(name + "-3other", OTHER, BODY); look(name + "-4back", BACK, BODY);
        }
        look("lamp-close", P.add(.9, 1.0, 1.1), P.add(.2, .65, .2));
        gear(EquipmentSlot.CHEST, Items.IRON_CHESTPLATE); gear(EquipmentSlot.LEGS, Items.IRON_LEGGINGS); ticks(5);
        look("lamp-armour", P.add(1.2, 1.2, 1.8), BODY);
        gear(EquipmentSlot.CHEST, Items.AIR); gear(EquipmentSlot.LEGS, Items.AIR);
        step(() -> { mc().options.keyUp.setDown(true); mc().options.keySprint.setDown(true); }); ticks(14);
        for (int i = 0; i < 4; i++) { step(() -> camera(mc().player.position().add(2.3, 1.2, .9), mc().player.position().add(0, .8, -.5))); ticks(2); shot("lamp-run-" + i); }
        step(() -> { mc().options.keyUp.setDown(false); mc().options.keySprint.setDown(false); server(p -> p.teleportTo(p.serverLevel(), P.x, P.y, P.z, 180, 5)); });
        ticks(12);
        for (int time : new int[] {6000, 18000}) {
            String name = "lamp-red-" + (time == 6000 ? "day" : "night");
            time(time);
            wear("lamp");
            mob(net.minecraft.world.entity.EntityType.ZOMBIE, 0, -7); mob(net.minecraft.world.entity.EntityType.HUSK, 6, 1);
            mob(net.minecraft.world.entity.EntityType.PILLAGER, -5, -3); mob(net.minecraft.world.entity.EntityType.SKELETON, -1, 6);
            ticks(5);
            pace(5);
            press();
            for (int t : new int[] {3, 6, 8, 11, 16, 24, 40, 98, 103}) when(Piece.RELIC_LAMP, t, name + "-near-" + (t < 10 ? "0" : "") + t, new Vec3(2.4, 1.7, -3), new Vec3(0, 1, 0));
            pace(20); ticks(10); pace(5);
            press();
            for (int t : new int[] {8, 12, 30, 100}) when(Piece.RELIC_LAMP, t, name + "-far-" + t, new Vec3(7, 7, -13), new Vec3(0, .8, 0));
            pace(20); ticks(10); pace(5);
            step(RelicsPreview::eyes); ticks(2);
            press();
            for (int t : new int[] {4, 9, 14, 30}) when(Piece.RELIC_LAMP, t, name + "-eyes-" + t, null, null);
            step(() -> ownHud = true); ticks(2); shot(name + "-hud"); step(() -> ownHud = false);
            pace(20); ticks(100);
            tidy();
        }
        time(6000);
        step(() -> mc().setScreen(new net.minecraft.client.gui.screens.Screen(net.minecraft.network.chat.Component.empty()) {
            @Override public void render(net.minecraft.client.gui.GuiGraphics g, int x, int y, float partial) { g.fill(0, 0, width, height, 0xFF20242C); g.renderTooltip(font, relic("lamp"), 4, 24); }
        }));
        ticks(3); shot("lamp-tip"); step(() -> mc().setScreen(null));
    }

    private static void moves() {
        if (!only("lens") && !only("needle") && !only("apart")) return;
        powerless();
        if (only("lens")) for (int time : new int[] {6000, 18000}) {
            String name = "does-lens-" + (time == 6000 ? "day" : "night");
            time(time);
            wear("lens-3");
            mob(net.minecraft.world.entity.EntityType.ZOMBIE, 0, -7); mob(net.minecraft.world.entity.EntityType.HUSK, 6, 1);
            mob(net.minecraft.world.entity.EntityType.PILLAGER, -5, -3); mob(net.minecraft.world.entity.EntityType.SKELETON, -1, 6);
            ticks(5);
            pace(5);
            press();
            for (int t : new int[] {4, 8, 11, 14, 17, 20, 24}) when(Piece.RELIC_LENS, t, name + "-far-" + t, new Vec3(5, 6, -13), new Vec3(0, .8, 0));
            step(() -> { }); ticks(14);
            press();
            for (int t : new int[] {3, 7, 13, 19, 28}) when(Piece.RELIC_LENS, t, name + "-near-" + t, new Vec3(1.4, 1.5, -3.4), new Vec3(0, 1.35, 0));
            ticks(14);
            step(RelicsPreview::eyes); ticks(2);
            press();
            for (int t : new int[] {3, 7, 11, 15, 22}) when(Piece.RELIC_LENS, t, name + "-eyes-" + t, null, null);
            ticks(14);
            pace(20);
            tidy();
        }
        time(6000);
        if (only("needle")) {
            wear("compass");
            step(() -> server(p -> {
                friend = com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink.other(p.serverLevel(), P.add(1, 0, -24), 0, "Friend", NewPowers.AURORA);
                var board = p.getServer().getScoreboard();
                var team = board.getPlayerTeam("relics") == null ? board.addPlayerTeam("relics") : board.getPlayerTeam("relics");
                board.addPlayerToTeam(friend.getScoreboardName(), team); board.addPlayerToTeam(p.getScoreboardName(), team);
                for (int x = -3; x <= 3; x++) for (int y = 0; y < 3; y++) p.serverLevel().setBlockAndUpdate(new BlockPos(X + x, Y + y, Z - 12), Blocks.STONE_BRICKS.defaultBlockState());
            }));
            ticks(25);
            pace(5);
            press();
            for (int t : new int[] {3, 7}) when(Piece.RELIC_NEEDLE, t, "does-needle-near-0" + t, new Vec3(1.7, 1.7, -2.2), new Vec3(0, 1, 0));
            for (int t : new int[] {10, 12, 15, 18, 21, 24}) when(Piece.RELIC_NEEDLE, t, "does-needle-side-" + t, new Vec3(4.4, 1.7, -1.6), new Vec3(0, .9, -1.2));
            ticks(30);
            step(() -> server(p -> p.teleportTo(p.serverLevel(), P.x, P.y, P.z, 180, 5)));
            step(RelicsPreview::eyes); ticks(6);
            press();
            for (int t : new int[] {4, 8, 10, 13, 17, 22}) when(Piece.RELIC_NEEDLE, t, "does-needle-eyes-" + t, null, null);
            ticks(30);
            pace(20);
            tidy();
        }
        if (only("apart")) {
            step(() -> server(p -> { p.getInventory().clearContent(); ItemStack hilt = relic("hilt"); p.getInventory().setItem(20, hilt); RelicsWorn.toggle(p, hilt); }));
            mob(net.minecraft.world.entity.EntityType.ZOMBIE, 0, -1.6);
            ticks(12);
            pace(5);
            press();
            ticks(3);
            look("does-apart-reach-back", P.add(-1.1, 1.5, 2), BODY);
            for (int t : new int[] {1, 4, 9}) when(Piece.RELIC_APART, t, "does-apart-back-" + t, new Vec3(-1.1, 1.5, 2), new Vec3(0, 1, 0));
            for (int t : new int[] {14, 20}) when(Piece.RELIC_APART, t, "does-apart-side-" + t, new Vec3(2.3, 1.4, -1.1), new Vec3(0, 1, 0));
            step(RelicsPreview::eyes); ticks(2); shot("does-apart-eyes");
            step(() -> server(p -> { p.getAbilities().invulnerable = false; p.invulnerableTime = 0; p.hurt(p.damageSources().mobAttack((net.minecraft.world.entity.LivingEntity) FOES.getFirst()), 4); }));
            for (int t : new int[] {0, 2, 4, 6, 8, 10, 12}) when(Piece.RELIC_THROUGH, t, "does-apart-through-" + t, new Vec3(2.6, 1.6, -1.6), new Vec3(0, 1, 0));
            step(() -> server(p -> { System.out.println("RELICS health after the blow " + p.getHealth()); p.getAbilities().invulnerable = true; }));
            ticks(10);
            pace(20);
            tidy();
        }
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("heroes.preview.relics")) return;
        var mc = mc();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Relics-" + System.currentTimeMillis(),
                    new LevelSettings("Relics preview", GameType.SURVIVAL, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(78L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (++worldTicks == 120) server(p -> {
            ServerLevel level = p.serverLevel();
            level.setDayTime(6000);
            for (int dx = -6; dx <= 6; dx++) for (int dz = -12; dz <= 6; dz++)
                level.setBlockAndUpdate(new BlockPos(X + dx, Y - 1, Z + dz), Blocks.SMOOTH_STONE.defaultBlockState());
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(NewPowers.WORLDWALKING).unlock(NewPowers.WORLDWALKING));
            p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(NewPowers.WORLDWALKING));
            com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
            p.getAbilities().invulnerable = true;
            p.onUpdateAbilities();
            p.teleportTo(level, P.x, P.y, P.z, 180, 5);
            p.getInventory().clearContent();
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
        if (staged && mc().screen == null && !e.getName().equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.CROSSHAIR)
                && !(ownHud && (e.getName().getPath().equals("ability_slots") || e.getName().equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.OVERLAY_MESSAGE)))) e.setCanceled(true);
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
        if (current != null && !current.until.getAsBoolean() && Util.getMillis() - waited < 8000) return;
        current = STEPS.poll();
        waited = Util.getMillis();
        if (current != null) current.run.run();
    }
}

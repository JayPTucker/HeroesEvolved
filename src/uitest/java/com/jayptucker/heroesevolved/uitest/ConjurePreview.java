package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.conjure.ConjuredArmor;
import com.jayptucker.heroesevolved.conjure.Element;
import com.jayptucker.heroesevolved.conjure.Imbue;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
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
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.util.function.Consumer;

/**
 * Coats and conjured armour, photographed in the Overworld at noon beside a pillager: each element's coat being laid
 * (the stroke, the coat closing, the coat on) in third person and first person, a coated blow, Rime Mail forming from
 * the feet up, cracked, a piece shattering, in first person, Bedrock Mail, and Rime Mail beside a real helmet.
 * Flag {@code heroes.preview.conjure}; shots in {@code build/conjure-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class ConjurePreview {
    private static boolean started, cleanHud;
    private static int ticks, world, photos;
    private static String pending;
    private static Mob foe;
    private static final double X = 2000.5, Y = -60, Z = .5;
    private static final int SHOTS = 57;

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try {
                ServerPlayer player = server.getPlayerList().getPlayer(mc.player.getUUID());
                if (player != null) action.accept(player);
            } catch (Throwable t) { PreviewQuiet.report("CONJURE FAIL " + t); }
        });
    }
    private static void check(String name, boolean ok) { PreviewQuiet.report("CONJURE " + (ok ? "PASS " : "FAIL ") + name); }
    private static void photo(String name) { pending = "conjure-" + name + ".png"; }

    /** Gives the player a power (ending whatever coat or armour the last one had) and an item in hand. */
    private static void become(ServerPlayer p, ResourceLocation power, Item item) {
        Imbue.end(p, true); ConjuredArmor.end(p, true);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power));
        PlayerProgressionService.setLevel(p, 5); PlayerPowerSyncService.sync(p);
        p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200); p.setHealth(200); PlayerEnergyService.restore(p, 999);
        p.setItemInHand(InteractionHand.MAIN_HAND, item == null ? ItemStack.EMPTY : new ItemStack(item));
    }
    private static void place(ServerPlayer p, double dx, float pitch) {
        p.teleportTo(p.server.overworld(), X + dx, Y, Z, 0, pitch);
        p.setDeltaMovement(Vec3.ZERO);
    }
    /** Three-quarters from the front, on the side of the free hand, so both hands show. */
    private static void front(double dx) {
        Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
        TempestCamera.fix(new Vec3(X + dx + 1.2, Y + 1.65, Z + 2.5), new Vec3(X + dx - .15, Y + 1.15, Z));
    }
    /** Close on the tool hand's side, where a tool held at rest hangs. */
    private static void toolSide(double dx) {
        Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
        TempestCamera.fix(new Vec3(X + dx - 1.9, Y + 1.35, Z + 1.7), new Vec3(X + dx - .35, Y + .8, Z + .05));
    }
    /** From the side, the player and the foe in front of them both in frame. */
    private static void side(double dx) {
        Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
        TempestCamera.fix(new Vec3(X + dx - 4.6, Y + 1.8, Z + 1.3), new Vec3(X + dx, Y + 1, Z + 1.2));
    }
    /** Close on the tool in the right hand, held at rest. */
    private static void toolClose(double dx) {
        Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
        TempestCamera.fix(new Vec3(X + dx - 1.25, Y + 1.15, Z + 1.15), new Vec3(X + dx - .4, Y + .75, Z + .15));
    }
    /** Close on the player at X + dx, from (dx + ox, height, oz) round them, aimed at the given height on them. */
    private static void look(double dx, double ox, double height, double oz, double at) {
        Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
        TempestCamera.fix(new Vec3(X + dx + ox, Y + height, Z + oz), new Vec3(X + dx, Y + at, Z));
    }
    private static void first() {
        TempestCamera.fix(null, null);
        Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON);
    }
    private static void coat(ServerPlayer p, Element e) {
        Imbue.end(p, true); PlayerEnergyService.restore(p, 999);
        check(e + " coat starts", Imbue.start(p, e));
    }
    private static void armour(ServerPlayer p, Element e) {
        ConjuredArmor.end(p, true); PlayerEnergyService.restore(p, 999);
        check(e + " armour starts", ConjuredArmor.start(p, e));
    }
    /** Close on a fresh holder of the power, the tool in hand coated. */
    private static void coatClose(Minecraft mc, ResourceLocation power, Element e, Item item) {
        toolClose(56);
        server(mc, p -> { become(p, power, item); place(p, 56, 8); coat(p, e); });
    }
    private static void recoat(ServerPlayer p, Element e, Item item) {
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item)); coat(p, e);
    }
    /** The foe stands at the player's tool-hand side, facing them, beside the player in frame and out of the camera's way. */
    private static void foeBeside(double dx) {
        foe.moveTo(X + dx - 1.5, Y, Z + .9, -90, 0); foe.setYHeadRot(-90); foe.setYBodyRot(-90);
    }
    private static void hit(ServerPlayer p, float amount) {
        p.invulnerableTime = 0;
        p.hurt(p.damageSources().mobAttack(foe), amount);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.conjure")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true; mc.options.pauseOnLostFocus = false; mc.options.guiScale().set(2); mc.options.fov().set(80); mc.options.damageTiltStrength().set(0.0);
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Conjure-" + System.currentTimeMillis(),
                    new LevelSettings("Conjure preview", GameType.SURVIVAL, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        mc.getToasts().clear();
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        switch (++world) {
            case 160 -> server(mc, p -> {
                // Out of the Last Day (its own dimension) and the bunker, into the Overworld, well away from spawn.
                PrologueService.skip(p); CryoChamberService.release(p);
                for (int cx = 122; cx <= 128; cx++) for (int cz = -2; cz <= 3; cz++) p.server.overworld().setChunkForced(cx, cz, true);
                p.server.overworld().setDayTime(6000);
                become(p, ModAbilities.CRYOKINESIS_ID, Items.IRON_SWORD);
                place(p, 0, 8);
                foe = EntityType.PILLAGER.create(p.serverLevel());
                foe.moveTo(X - 2.5, Y, Z - 3.5, 0, 0); foe.setYHeadRot(0); foe.setNoAi(true); foe.setPersistenceRequired();
                foe.getPersistentData().putBoolean(com.jayptucker.heroesevolved.gifted.GiftedMobs.ROLLED, true);
                foe.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400); foe.setHealth(400);
                p.serverLevel().addFreshEntity(foe);
            });
            case 200 -> { cleanHud = true; front(0); }

            // Frost Edge, third person: the palm's stroke, the coat closing, the coat on.
            case 210 -> server(mc, p -> coat(p, Element.FROST));
            case 213 -> photo("01-frost-stroke");
            case 218 -> photo("02-frost-closing");
            case 231 -> toolSide(0);
            case 235 -> photo("03-frost-on");
            // And in first person, the tool kept in the hand through the gesture.
            case 240 -> { first(); server(mc, p -> place(p, 0, 18)); }
            case 242 -> photo("03b-plain-first");
            case 244 -> server(mc, p -> coat(p, Element.FROST));
            case 248 -> photo("04-frost-first-stroke");
            case 253 -> photo("05-frost-first-closing");
            case 268 -> photo("06-frost-first-on");

            // Flame Edge on an axe.
            case 275 -> { front(0); server(mc, p -> { become(p, ModAbilities.PYROKINESIS_ID, Items.IRON_AXE); place(p, 0, 8); }); }
            case 280 -> server(mc, p -> coat(p, Element.FLAME));
            case 284 -> photo("07-flame-stroke");
            case 296 -> toolSide(0);
            case 300 -> photo("08-flame-on");
            case 305 -> { first(); server(mc, p -> place(p, 0, 18)); }
            case 315 -> photo("09-flame-first");

            // Charged Edge on a pickaxe.
            case 320 -> { front(0); server(mc, p -> { become(p, ModAbilities.ELECTROKINESIS_ID, Items.DIAMOND_PICKAXE); place(p, 0, 8); }); }
            case 325 -> server(mc, p -> coat(p, Element.CHARGE));
            case 341 -> toolSide(0);
            case 345 -> photo("10-charge-on");
            case 350 -> { first(); server(mc, p -> place(p, 0, 18)); }
            case 360 -> photo("11-charge-first");

            // Stone Edge on a pickaxe.
            case 365 -> { front(0); server(mc, p -> { become(p, ModAbilities.PHASING_ID, Items.IRON_PICKAXE); place(p, 0, 8); }); }
            case 370 -> server(mc, p -> coat(p, Element.STONE));
            case 386 -> toolSide(0);
            case 390 -> photo("12-stone-on");
            case 395 -> { first(); server(mc, p -> place(p, 0, 18)); }
            case 405 -> photo("13-stone-first");

            // A Frost blow landing on the pillager, from the side.
            case 410 -> { side(0); server(mc, p -> { become(p, ModAbilities.CRYOKINESIS_ID, Items.IRON_SWORD); place(p, 0, 8);
                foe.moveTo(X, Y, Z + 2.1, 180, 0); foe.setYHeadRot(180); }); }
            case 412 -> server(mc, p -> coat(p, Element.FROST));
            case 430 -> server(mc, p -> {
                float before = foe.getHealth();
                p.resetAttackStrengthTicker(); p.attack(foe); p.swing(InteractionHand.MAIN_HAND, true);
                check("the coated blow lands (" + (before - foe.getHealth()) + ")", foe.getHealth() < before);
            });
            case 431 -> photo("14-frost-strike");
            case 434 -> photo("14b-frost-strike");

            // Rime Mail forming from the feet up, seen three-quarters from the front.
            case 445 -> { front(8); server(mc, p -> { Imbue.end(p, true); p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); place(p, 8, 8); foeBeside(8); }); }
            case 450 -> server(mc, p -> armour(p, Element.FROST));
            case 453 -> photo("15-rime-crossed");
            case 457 -> photo("16-rime-fling");
            case 462 -> photo("17-rime-legs");
            case 466 -> photo("18-rime-chest");
            case 471 -> photo("19-rime-helmet");
            case 485 -> { photo("20-rime-on"); server(mc, p -> check("rime mail whole", ConjuredArmor.suit(p).pieces() == 4)); }
            // Blows from the pillager crack the chest, then shatter it.
            case 488 -> server(mc, p -> { foeBeside(8); hit(p, 8); hit(p, 6); place(p, 8, 8);
                PreviewQuiet.report("CONJURE STATUS " + com.jayptucker.heroesevolved.conjure.ConjureCommands.describe(p)); });
            case 505 -> photo("21-rime-cracked");
            case 508 -> server(mc, p -> { for (int i = 0; i < 6 && ConjuredArmor.suit(p).worn(2); i++) hit(p, 8); place(p, 8, 8);
                check("the chest shattered", !ConjuredArmor.suit(p).worn(2)); });
            case 510 -> photo("22-rime-shatter");
            case 525 -> photo("23-rime-broken");
            // In first person: the arms crossed, then flung down and out.
            case 530 -> { first(); server(mc, p -> { ConjuredArmor.end(p, true); place(p, 8, 30); }); }
            case 535 -> server(mc, p -> armour(p, Element.FROST));
            case 538 -> photo("24-rime-first-crossed");
            case 543 -> photo("25-rime-first-fling");

            // Bedrock Mail: the stamp, the stone climbing, whole, cracked.
            case 550 -> { front(16); server(mc, p -> { become(p, ModAbilities.PHASING_ID, null); place(p, 16, 8); foeBeside(16); }); }
            case 555 -> server(mc, p -> armour(p, Element.STONE));
            case 563 -> photo("26-bedrock-stamp");
            case 570 -> photo("27-bedrock-chest");
            case 590 -> { photo("28-bedrock-on"); server(mc, p -> check("bedrock mail whole", ConjuredArmor.suit(p).pieces() == 4)); }
            case 592 -> server(mc, p -> { hit(p, 8); hit(p, 8); hit(p, 6); place(p, 16, 8);
                PreviewQuiet.report("CONJURE STATUS " + com.jayptucker.heroesevolved.conjure.ConjureCommands.describe(p)); });
            case 610 -> photo("29-bedrock-cracked");

            // Rime Mail beside a real iron helmet: no ice forms over it.
            case 615 -> { front(24); server(mc, p -> { become(p, ModAbilities.CRYOKINESIS_ID, Items.IRON_SWORD);
                p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET)); place(p, 24, 8); foeBeside(24); }); }
            case 620 -> server(mc, p -> armour(p, Element.FROST));
            case 645 -> { photo("30-rime-with-helmet"); server(mc, p -> check("no ice under the helmet", !ConjuredArmor.suit(p).has(3) && ConjuredArmor.suit(p).pieces() == 3)); }
            case 650 -> server(mc, p -> coat(p, Element.FROST));
            case 672 -> photo("31-rime-and-frost-edge");

            // Rime Mail up close, all round: the helm and its glowing eyes, the back's shards, the profile's horns.
            case 676 -> { look(32, 1.0, 1.55, 2.0, 1.15); server(mc, p -> { become(p, ModAbilities.CRYOKINESIS_ID, null); p.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY); place(p, 32, 4);
                foe.moveTo(X + 32, Y, Z - 12, 0, 0); }); }
            case 680 -> server(mc, p -> armour(p, Element.FROST));
            case 705 -> photo("32-rime-close-front");
            case 708 -> look(32, -.9, 1.75, -2.3, 1.15);
            case 711 -> photo("33-rime-back");
            case 714 -> look(32, 2.5, 1.35, .35, 1.1);
            case 717 -> photo("34-rime-side");
            // Over real iron leggings: the boots stop at the shin, the leggings stay iron.
            case 720 -> { front(32); server(mc, p -> { ConjuredArmor.end(p, true); p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
                armour(p, Element.FROST); }); }
            case 745 -> { photo("35-rime-over-iron-legs"); server(mc, p -> check("no ice over the iron leggings", !ConjuredArmor.suit(p).has(1) && ConjuredArmor.suit(p).pieces() == 3)); }

            // Frost Edge up close on other tools: the ice follows each sprite, the handle stays bare (a wooden sword's ridge
            // is stick-coloured but apart from its handle, so it is blade).
            case 760 -> { toolClose(40); server(mc, p -> { ConjuredArmor.end(p, true); p.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
                become(p, ModAbilities.CRYOKINESIS_ID, Items.DIAMOND_SWORD); place(p, 40, 8); coat(p, Element.FROST); }); }
            case 782 -> photo("36-frost-diamond-sword");
            case 785 -> server(mc, p -> { p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE)); coat(p, Element.FROST); });
            case 807 -> photo("37-frost-axe");
            case 810 -> server(mc, p -> { p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_PICKAXE)); coat(p, Element.FROST); });
            case 832 -> photo("38-frost-pickaxe");
            case 835 -> server(mc, p -> { p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WOODEN_SWORD)); coat(p, Element.FROST); });
            case 857 -> photo("39-frost-wooden-sword");
            case 860 -> { first(); server(mc, p -> { p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD)); place(p, 40, 10); coat(p, Element.FROST); }); }
            case 885 -> photo("40-frost-first-sword");

            // Bedrock Mail up close, all round: the crested helm and its jade slit, the backplate's seam, the boulders.
            case 890 -> { look(48, 1.0, 1.55, 2.0, 1.15); server(mc, p -> { become(p, ModAbilities.PHASING_ID, null); place(p, 48, 4);
                foe.moveTo(X + 48, Y, Z - 12, 0, 0); }); }
            case 894 -> server(mc, p -> armour(p, Element.STONE));
            case 920 -> photo("41-bedrock-close-front");
            case 923 -> look(48, -.9, 1.75, -2.3, 1.15);
            case 926 -> photo("42-bedrock-back");
            case 929 -> look(48, 2.5, 1.35, .35, 1.1);
            case 932 -> photo("43-bedrock-side");

            // Flame, Charged and Stone Edge up close on a sword, an axe or a wooden sword, and a pickaxe, then in first person.
            case 940 -> coatClose(mc, ModAbilities.PYROKINESIS_ID, Element.FLAME, Items.DIAMOND_SWORD);
            case 962 -> photo("44-flame-sword");
            case 965 -> server(mc, p -> recoat(p, Element.FLAME, Items.IRON_AXE));
            case 987 -> photo("45-flame-axe");
            case 990 -> server(mc, p -> recoat(p, Element.FLAME, Items.DIAMOND_PICKAXE));
            case 1012 -> photo("46-flame-pickaxe");
            case 1015 -> { first(); server(mc, p -> { place(p, 56, 10); recoat(p, Element.FLAME, Items.DIAMOND_SWORD); }); }
            case 1040 -> photo("47-flame-first");
            case 1045 -> coatClose(mc, ModAbilities.ELECTROKINESIS_ID, Element.CHARGE, Items.DIAMOND_SWORD);
            case 1067 -> photo("48-charge-sword");
            case 1070 -> server(mc, p -> recoat(p, Element.CHARGE, Items.IRON_AXE));
            case 1092 -> photo("49-charge-axe");
            case 1095 -> server(mc, p -> recoat(p, Element.CHARGE, Items.WOODEN_SWORD));
            case 1117 -> photo("50-charge-wooden-sword");
            case 1120 -> { first(); server(mc, p -> { place(p, 56, 10); recoat(p, Element.CHARGE, Items.DIAMOND_SWORD); }); }
            case 1145 -> photo("51-charge-first");
            case 1150 -> coatClose(mc, ModAbilities.PHASING_ID, Element.STONE, Items.DIAMOND_SWORD);
            case 1172 -> photo("52-stone-sword");
            case 1175 -> server(mc, p -> recoat(p, Element.STONE, Items.IRON_AXE));
            case 1197 -> photo("53-stone-axe");
            case 1200 -> server(mc, p -> recoat(p, Element.STONE, Items.DIAMOND_PICKAXE));
            case 1222 -> photo("54-stone-pickaxe");
            case 1225 -> { first(); server(mc, p -> { place(p, 56, 10); recoat(p, Element.STONE, Items.DIAMOND_SWORD); }); }
            case 1250 -> photo("55-stone-first");
            case 1260 -> { TempestCamera.fix(null, null); check("all " + SHOTS + " photographs", photos == SHOTS); PreviewQuiet.quit(); }
            default -> { }
        }
    }

    @SubscribeEvent public static void hud(net.neoforged.neoforge.client.event.RenderGuiEvent.Pre event) {
        if (cleanHud && Boolean.getBoolean("heroes.preview.conjure")) event.setCanceled(true);
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post event) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var path = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(path.getParent()); image.writeToFile(path); photos++;
            System.out.println("CONJURE_CAPTURE " + pending);
        } catch (Exception ex) { PreviewQuiet.report("CONJURE FAIL screenshot " + ex); }
        pending = null;
    }
}

package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Renegades;
import com.jayptucker.heroesevolved.meteor.Meteors;
import com.jayptucker.heroesevolved.radio.EmergencyBand;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.village.VillageIncidents;
import com.jayptucker.heroesevolved.village.VillagerMeltdown;
import com.jayptucker.heroesevolved.village.overload.Overloads;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Village events in villages nobody is near (Trello card 168), in a normal world. The player stands at spawn holding a
 * radio, and each kind of village event (a renegade, a meltdown, an overload, a great meteor) is started in a village 250
 * to 640 blocks away that no player has loaded. Each is checked: it starts, it is still going fifteen seconds later, and
 * its distress call reached the radio. Then, beside a village with no radio, a renegade and a meltdown start and nothing
 * about them comes up in chat, until a radio is picked up and the call comes through. Flag
 * {@code heroes.preview.remoteevents}; run with {@code ./gradlew runClient --init-script tools/remote-events-preview.init.gradle};
 * shots land in {@code build/remote-events-preview/screenshots/} and every check prints a {@code REMOTE_EVENTS} line.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class RemoteEventsPreview {
    private static final long SEED = 20261121L;
    /** A step that is not ready yet is tried again every 10 ticks, this many times (100 seconds). */
    private static final int RETRIES = 200;
    /** How far from the player a village counts as far off, and how far an event may be looked for. */
    private static final int FAR = 250, RANGE = 640;
    private static final String PREFIX = "REMOTE_EVENTS";
    /** Lines in chat that tell of a village's trouble. */
    private static final String[] TROUBLE = {"turned on their own village", "started to glow", "Distress call", "coming down on a village"};

    private interface Step { boolean run(Minecraft mc, ServerPlayer p); }
    private interface ClientStep { void run(Minecraft mc); }
    private record Shot(String name) {}

    private static final List<Object> SCRIPT = new ArrayList<>();
    private static final AtomicInteger STATE = new AtomicInteger();   // 0 idle, 1 running, 2 done, 3 not yet
    private static final List<String> CHAT = new CopyOnWriteArrayList<>();
    private static final List<BlockPos> VILLAGES = new ArrayList<>();
    private static boolean started, built;
    private static int ticks, age, index, waitUntil, retries, photos, expected, failures;
    private static String pending;
    /** The event under way: what, where, and when it was asked for. */
    private static VillageIncidents.Kind kind;
    private static BlockPos at;
    private static long since;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.remoteevents"); }

    private static void check(boolean ok, String what) {
        if (!ok) failures++;
        PreviewQuiet.check(PREFIX, ok, what);
    }

    @SubscribeEvent public static void chat(ClientChatReceivedEvent e) {
        if (!on() || e instanceof ClientChatReceivedEvent.System s && s.isOverlay()) return;
        String line = e.getMessage().getString();
        CHAT.add(line);
        System.out.println(PREFIX + "_CHAT " + line);
    }

    // ------------------------------------------------------------------
    // The script
    // ------------------------------------------------------------------

    private static void build() {
        SCRIPT.add((Step) (mc, p) -> setUp(p));
        SCRIPT.add(40);
        SCRIPT.add((Step) (mc, p) -> stepAway(p));
        SCRIPT.add((Step) (mc, p) -> landed(p));
        SCRIPT.add(40);
        SCRIPT.add((Step) (mc, p) -> findVillages(p));
        VillageIncidents.Kind[] far = {VillageIncidents.Kind.RENEGADE, VillageIncidents.Kind.MELTDOWN,
                VillageIncidents.Kind.OVERLOAD, VillageIncidents.Kind.METEOR};
        for (int i = 0; i < far.length; i++) {
            int n = i;
            VillageIncidents.Kind k = far[i];
            SCRIPT.add((ClientStep) mc -> mc.gui.getChat().clearMessages(false));
            SCRIPT.add((Step) (mc, p) -> begin(p, k, VILLAGES.isEmpty() ? null : VILLAGES.get(n % VILLAGES.size())));
            SCRIPT.add((Step) (mc, p) -> started(p));
            SCRIPT.add((Step) (mc, p) -> face(p));
            SCRIPT.add(30);
            SCRIPT.add(new Shot((n + 1) + "-far-" + k.name().toLowerCase()));
            SCRIPT.add(300);
            SCRIPT.add((Step) (mc, p) -> lasts(p, true));
            SCRIPT.add((Step) (mc, p) -> end(p));
            // Its village unloads again before the next one.
            SCRIPT.add(200);
            expected++;
        }
        // Beside a village with no radio: nothing in chat, until a radio is picked up.
        SCRIPT.add((Step) (mc, p) -> goTo(p));
        SCRIPT.add((Step) (mc, p) -> arrived(p));
        SCRIPT.add(60);
        VillageIncidents.Kind[] near = {VillageIncidents.Kind.RENEGADE, VillageIncidents.Kind.MELTDOWN};
        for (int i = 0; i < near.length; i++) {
            VillageIncidents.Kind k = near[i];
            boolean last = i == near.length - 1;
            SCRIPT.add((ClientStep) mc -> mc.gui.getChat().clearMessages(false));
            SCRIPT.add((Step) (mc, p) -> begin(p, k, VILLAGES.isEmpty() ? null : VILLAGES.getFirst()));
            SCRIPT.add((Step) (mc, p) -> started(p));
            SCRIPT.add(120);
            SCRIPT.add((Step) (mc, p) -> silent(p));
            SCRIPT.add(new Shot((5 + i) + "-near-no-radio-" + k.name().toLowerCase()));
            expected++;
            if (last) {
                SCRIPT.add((Step) (mc, p) -> radio(p, true));
                SCRIPT.add(140);
                SCRIPT.add((Step) (mc, p) -> heard(p));
                SCRIPT.add(new Shot((6 + near.length - 1) + "-near-radio-picked-up"));
                expected++;
            }
            SCRIPT.add((Step) (mc, p) -> end(p));
            SCRIPT.add(60);
        }
    }

    /** Out of the prologue, at spawn, standing on the ground, with a radio. */
    private static boolean setUp(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        CryoChamberService.release(p);
        p.setGameMode(GameType.CREATIVE);
        p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 20 * 3000, 0, false, false));
        level.setDayTime(6_000);
        level.setWeatherParameters(24000, 0, false, false);
        BlockPos spawn = level.getSharedSpawnPos();
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, spawn.getX(), spawn.getZ());
        p.teleportTo(level, spawn.getX() + .5, top + 1, spawn.getZ() + .5, 0, 0);
        radio(p, true);
        return true;
    }

    /** The nearest village to spawn, wherever it is, and the player off to stand 400 blocks from it. */
    private static boolean stepAway(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos first = level.findNearestMapStructure(StructureTags.VILLAGE, p.blockPosition(), 100, false);
        if (first == null) { check(false, "a village in this world"); return true; }
        VILLAGES.add(first);
        p.teleportTo(level, first.getX() + 400.5, 200, first.getZ() + .5, 90, 0);
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        return true;
    }

    /** Hovering over the trees once the ground has loaded, so the view toward the village is clear. */
    private static boolean landed(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        if (!level.isPositionEntityTicking(p.blockPosition())) return false;
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getBlockX(), p.getBlockZ());
        p.teleportTo(level, p.getX(), top + 14, p.getZ(), 90, 0);
        return true;
    }

    /** Villages between {@link #FAR} and {@link #RANGE} blocks from the player that no player has loaded. */
    private static boolean findVillages(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos home = p.blockPosition();
        List<BlockPos> first = List.copyOf(VILLAGES);
        VILLAGES.clear();
        for (BlockPos v : first) {
            double d = Math.sqrt(v.atY(home.getY()).distSqr(home));
            VILLAGES.add(v);
            PreviewQuiet.report(PREFIX + " village at " + v.toShortString() + ", " + Math.round(d) + " blocks away, loaded "
                    + level.isPositionEntityTicking(v));
        }
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI * 2 / 12;
            BlockPos from = home.offset((int) (Math.cos(a) * 450), 0, (int) (Math.sin(a) * 450));
            BlockPos v = level.findNearestMapStructure(StructureTags.VILLAGE, from, 10, false);
            if (v == null) continue;
            double d = Math.sqrt(v.atY(home.getY()).distSqr(home));
            if (d < FAR || d > RANGE || VILLAGES.stream().anyMatch(o -> o.distSqr(v) < 96 * 96)) continue;
            VILLAGES.add(v);
            PreviewQuiet.report(PREFIX + " village at " + v.toShortString() + ", " + Math.round(d) + " blocks away, loaded "
                    + level.isPositionEntityTicking(v));
        }
        check(!VILLAGES.isEmpty(), "a village " + FAR + " to " + RANGE + " blocks from spawn");
        return true;
    }

    private static boolean begin(ServerPlayer p, VillageIncidents.Kind k, BlockPos village) {
        kind = k;
        at = village;
        CHAT.clear();
        if (village == null) return true;
        ServerLevel level = p.serverLevel();
        since = level.getGameTime();
        PreviewQuiet.report(PREFIX + " " + k + " asked for at " + village.toShortString() + ", "
                + Math.round(Math.sqrt(village.atY(p.getBlockY()).distSqr(p.blockPosition()))) + " blocks away, loaded "
                + level.isPositionEntityTicking(village));
        VillageIncidents.requestAt(level, village, k);
        return true;
    }

    private static boolean active(VillageIncidents.Kind k) {
        return switch (k) {
            case RENEGADE -> !Renegades.all().isEmpty();
            case MELTDOWN -> !VillagerMeltdown.all().isEmpty();
            case OVERLOAD -> !Overloads.all().isEmpty();
            case METEOR -> !Meteors.all().isEmpty();
            default -> false;
        };
    }

    /** Waits for the event to begin; fails if its start was dropped (the village never loaded, or the villager went). */
    private static boolean started(ServerPlayer p) {
        if (at == null) return true;
        long took = p.serverLevel().getGameTime() - since;
        if (active(kind)) {
            check(true, kind + " started " + Math.round(Math.sqrt(at.atY(p.getBlockY()).distSqr(p.blockPosition())))
                    + " blocks away, " + took / 20 + " s after it was asked for");
            return true;
        }
        if (VillageIncidents.pending() == 0 && Renegades.turningCount() == 0 && took > 40) {
            check(false, kind + " started at " + at.toShortString() + " (it was dropped after " + took / 20 + " s)");
            return true;
        }
        return false;
    }

    /** Turns the player to look toward the event. */
    private static boolean face(ServerPlayer p) {
        if (at == null) return true;
        double dx = at.getX() + .5 - p.getX(), dz = at.getZ() + .5 - p.getZ();
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90);
        p.teleportTo(p.serverLevel(), p.getX(), p.getY(), p.getZ(), yaw, -6);
        return true;
    }

    /** Still going a while later, its village still loaded, and its call heard on the radio. */
    private static boolean lasts(ServerPlayer p, boolean radio) {
        if (at == null) return true;
        ServerLevel level = p.serverLevel();
        check(active(kind), kind + " is still going " + (level.getGameTime() - since) / 20 + " s after it was asked for");
        check(level.isPositionEntityTicking(at), kind + "'s village is still loaded");
        var call = EmergencyBand.all().stream().filter(c -> c.at().atY(0).distSqr(at.atY(0)) <= 160 * 160).findFirst().orElse(null);
        check(call != null, kind + " is calling for help on the band");
        if (radio && call != null) {
            check(EmergencyBand.told(call, p), kind + "'s call reached the player's radio");
            check(CHAT.stream().anyMatch(l -> l.contains("Distress call")), kind + "'s distress call came up in chat");
        }
        return true;
    }

    /** Ends every event, and sends away the renegades they leave behind. */
    private static boolean end(ServerPlayer p) {
        Renegades.cancelAll();
        VillagerMeltdown.cancelAll();
        Overloads.cancelAll();
        Meteors.cancelAll();
        VillageIncidents.cancel(VillageIncidents.Kind.values());
        if (at != null)
            for (Mob m : p.serverLevel().getEntitiesOfClass(Mob.class, new AABB(at).inflate(200, 400, 200),
                    m -> m instanceof Raider && GiftedMobs.isGifted(m))) m.discard();
        return true;
    }

    /** No radio, and over to a village's edge. */
    private static boolean goTo(ServerPlayer p) {
        radio(p, false);
        if (VILLAGES.isEmpty()) return true;
        BlockPos v = VILLAGES.getFirst();
        p.teleportTo(p.serverLevel(), v.getX() + 48.5, 200, v.getZ() + .5, 90, 30);
        return true;
    }

    private static boolean arrived(ServerPlayer p) {
        if (VILLAGES.isEmpty()) return true;
        ServerLevel level = p.serverLevel();
        if (!level.isPositionEntityTicking(p.blockPosition())) return false;
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, p.getBlockX(), p.getBlockZ());
        p.teleportTo(level, p.getX(), top + 8, p.getZ(), 90, 20);
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        return true;
    }

    /** Beside the village with no radio: nothing about its trouble in chat. */
    private static boolean silent(ServerPlayer p) {
        if (at == null) return true;
        check(!EmergencyBand.hasRadio(p), "the player has no radio");
        check(active(kind), kind + " is going beside the player");
        List<String> told = CHAT.stream().filter(RemoteEventsPreview::trouble).toList();
        check(told.isEmpty(), "no line about the " + kind + " in chat without a radio" + (told.isEmpty() ? "" : " (got " + told + ")"));
        return true;
    }

    /** A radio just picked up: the call comes through. */
    private static boolean heard(ServerPlayer p) {
        check(EmergencyBand.hasRadio(p), "the player has picked up a radio");
        check(CHAT.stream().anyMatch(l -> l.contains("Distress call")), "the " + kind + "'s call came up once a radio was picked up");
        return true;
    }

    private static boolean trouble(String line) {
        for (String t : TROUBLE) if (line.contains(t)) return true;
        return false;
    }

    /** Gives the player a walkie-talkie (not tuned to the band), or takes every radio away. */
    private static boolean radio(ServerPlayer p, boolean give) {
        var inventory = p.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++)
            if ("simpleradio".equals(BuiltInRegistries.ITEM.getKey(inventory.getItem(i).getItem()).getNamespace()))
                inventory.setItem(i, ItemStack.EMPTY);
        if (give) {
            var item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("simpleradio", "walkie_talkie"));
            inventory.setItem(8, new ItemStack(item));
        }
        p.inventoryMenu.broadcastChanges();
        return true;
    }

    // ------------------------------------------------------------------
    // Running it
    // ------------------------------------------------------------------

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
            mc.createWorldOpenFlows().createFreshLevel("RemoteEvents-" + System.currentTimeMillis(),
                    new LevelSettings("Remote events preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(SEED, true, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        if (age == 104) { server.execute(() -> PrologueService.skip(server.getPlayerList().getPlayer(id))); return; }
        if (age < 160) return;
        if (!built) { build(); built = true; }
        if (age < waitUntil || pending != null) return;
        if (index >= SCRIPT.size()) {
            check(photos >= expected, "every photograph taken (" + photos + " of " + expected + ")");
            System.out.println(PREFIX + "_RESULT " + (failures == 0 ? "PASS" : "FAIL") + ": " + photos + " photos, " + failures + " failures");
            PreviewQuiet.quit();
            index = Integer.MAX_VALUE;
            return;
        }
        if (index == Integer.MAX_VALUE) return;
        Object item = SCRIPT.get(index);
        if (item instanceof Integer n) { waitUntil = age + n; index++; return; }
        if (item instanceof Shot s) { pending = "remote-" + s.name() + ".png"; index++; return; }
        if (item instanceof ClientStep c) { c.run(mc); index++; return; }
        Step step = (Step) item;
        switch (STATE.get()) {
            case 0 -> {
                STATE.set(1);
                server.execute(() -> {
                    try { STATE.set(step.run(mc, server.getPlayerList().getPlayer(id)) ? 2 : 3); }
                    catch (RuntimeException error) { error.printStackTrace(); check(false, "step " + index + " threw " + error); STATE.set(2); }
                });
            }
            case 2 -> { STATE.set(0); retries = 0; index++; }
            case 3 -> {
                STATE.set(0);
                waitUntil = age + 10;
                if (++retries > RETRIES) { check(false, "step " + index + " timed out"); retries = 0; index++; }
            }
            default -> { }
        }
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (!on() || pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path dir = mc.gameDirectory.toPath().resolve("screenshots");
            Files.createDirectories(dir);
            image.writeToFile(dir.resolve(pending));
            System.out.println(PREFIX + "_CAPTURE " + pending);
            photos++;
        } catch (Exception error) {
            System.out.println(PREFIX + " capture failed: " + error);
        }
        pending = null;
        waitUntil = age + 4;
    }
}

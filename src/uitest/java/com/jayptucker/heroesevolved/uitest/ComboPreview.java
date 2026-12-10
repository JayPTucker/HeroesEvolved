package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Photographs the power combos into {@code build/combo-preview/screenshots/}, then closes. Flag
 * {@code heroes.preview.combo}; {@code heroes.preview.combo.only} (comma-separated combo ids) keeps some;
 * {@code heroes.preview.combo.foe} ({@code warden}, {@code wither} for the Rift Wither, {@code vanilla_wither},
 * {@code dragon}, or {@code creeper} for Worst Fear's cat) plays them on that foe instead of a pillager.
 *
 * <p>The player holds the combo's first power and a stand-in player (seen by the client as an ordinary player) holds the
 * second, across the foe. Each combo is played twice by the real presses: once shot from the player's own combo camera,
 * once from a still camera to the side. The first shot of each is the open window (the gold glow, the closing ring at the
 * foe's feet and the prompt), HUD on.</p>
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class ComboPreview {
    private static final int STAGE = 150, FIRST = 140, SCENE = 120, GO = 34, JOIN = GO + 14;
    private static final double FOE_Z = 4, PARTNER_X = 3, PARTNER_Z = 7;

    private record Scene(PowerCombos.Combo combo, String name, int[] beats, boolean side) {}

    private static final List<Scene> SCENES = new ArrayList<>();
    private static final List<ServerPlayer> STANDINS = new ArrayList<>();
    private static final String FOE = System.getProperty("heroes.preview.combo.foe", "pillager");
    /** How much taller than a person the staged foe's combo frame is: the side shot pulls back for it. */
    private static volatile double tall;
    private static boolean started;
    private static int startup, age, beat;
    private static String capture;

    static {
        String only = System.getProperty("heroes.preview.combo.only", "");
        for (PowerCombos.Combo c : PowerCombos.all()) {
            if (!only.isEmpty() && !List.of(only.split(",")).contains(c.id())) continue;
            int land = c.landAt();
            int[] beats = {3, Math.max(4, land / 3), Math.max(5, 2 * land / 3), land - 2, land + 1, Math.min(c.ticks() - 1, land + 6)};
            for (boolean side : new boolean[]{false, true}) SCENES.add(new Scene(c, c.id().replace('_', '-'), beats, side));
        }
    }

    private static boolean on() { return Boolean.getBoolean("heroes.preview.combo"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(id)));
    }

    private static Vec3 foeAt() { return new Vec3(STAGE + .5, -60, STAGE + .5 + FOE_Z); }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(5);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            // A staged Ender Dragon keeps its mind, and with griefing on it digs out the ground it touches.
            rules.getRule(GameRules.RULE_MOBGRIEFING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Combos-" + System.currentTimeMillis(),
                    new LevelSettings("Combo Preview", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(91L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        if (age == 104) { server(mc, com.jayptucker.heroesevolved.story.prologue.PrologueService::skip); return; }
        if (age == 110) {
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
            server(mc, p -> {
                CryoChamberService.release(p);
                p.setGameMode(GameType.SURVIVAL);
                // Partners are players who aren't each other's foes: with PvP off, anyone.
                p.getServer().setPvpAllowed(false);
                var world = p.getServer().overworld();
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                    world.setChunkForced((STAGE >> 4) + dx, (STAGE >> 4) + dz, true);
                world.setDayTime(6000);
                world.setWeatherParameters(12000, 0, false, false);
                p.teleportTo(world, STAGE + .5, -60, STAGE + .5, 0, 10);
                System.out.println("COMBO_PREVIEW staged in " + p.level().dimension().location() + " on "
                        + world.getBlockState(p.blockPosition().below()));
            });
            return;
        }
        if (age % 20 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        if (FOE.equals("dragon") && age > 110) server(mc, ComboPreview::calm);
        if (age < FIRST) return;
        int index = (age - FIRST) / SCENE, local = (age - FIRST) % SCENE;
        if (index >= SCENES.size()) {
            if (local == 5) { TempestCamera.fix(null, null); server(mc, p -> dropAll()); }
            if (local == 10) PreviewQuiet.quit();
            return;
        }
        Scene scene = SCENES.get(index);
        String shot = "combo-" + scene.name + "-" + (scene.side ? "side" : "camera");
        if (local == 0) {
            mc.options.hideGui = true;
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            TempestCamera.fix(null, null);
            beat = 0;
            server(mc, p -> stage(p, scene));
        }
        if (local == 6 && scene.side) {
            // To the side of the line from the player to the foe, high enough to see all three and the ground.
            Vec3 foe = foeAt();
            double rise = scene.combo.rise() + tall;
            TempestCamera.fix(new Vec3(foe.x - 8.5 - rise * .9 - tall * .6, foe.y + 3.4 + rise * .5, foe.z - 1.2), foe.add(.6, 1.6 + rise * .5, .6));
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
        if (local == GO) server(mc, p -> {
            Mob foe = foe(p);
            boolean ok = foe != null && PowerCombos.press(p, foe.getId());
            System.out.println("COMBO_PREVIEW " + scene.name + " first press " + ok + " on " + (foe == null ? "none" : foe.getName().getString()));
        });
        if (local == GO + 7) mc.options.hideGui = false;
        if (local == GO + 8) capture = shot + "-0-window.png";
        if (local == GO + 9) mc.options.hideGui = true;
        if (local == JOIN) server(mc, p -> {
            Mob foe = foe(p);
            ServerPlayer partner = STANDINS.isEmpty() ? null : STANDINS.get(0);
            boolean ok = foe != null && partner != null && PowerCombos.press(partner, foe.getId());
            PowerCombos.Run run = PowerCombos.run(p);
            System.out.println("COMBO_PREVIEW " + scene.name + " joined " + ok + " playing "
                    + (run == null ? "nothing" : run.combo.id() + " held " + run.held));
        });
        // Shoot on the server's own clock for the move: an integrated server that is catching up runs ahead of the
        // client's ticks, so counting client ticks drifts.
        if (local > JOIN && beat < scene.beats.length) {
            var sp = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
            PowerCombos.Run run = sp == null ? null : PowerCombos.run(sp);
            if (run != null && run.age() >= scene.beats[beat]) {
                capture = shot + "-" + (beat + 1) + "-t" + scene.beats[beat] + ".png";
                beat++;
            }
        }
        if (local == SCENE - 4) server(mc, p -> {
            Mob foe = foe(p);
            System.out.println("COMBO_PREVIEW " + scene.name + " foe " + (foe == null ? "gone" : foe.getHealth() + "/" + foe.getMaxHealth())
                    + " shots " + beat + "/" + scene.beats.length);
        });
    }

    private static Mob foe(ServerPlayer p) {
        return p.serverLevel().getEntitiesOfClass(Mob.class, new AABB(p.blockPosition()).inflate(14),
                m -> m.getTags().contains("combo_preview_foe") && m.isAlive()).stream().findFirst().orElse(null);
    }

    /** The player with the first power, the stand-in across the foe with the second, the foe and one beside it. */
    private static void stage(ServerPlayer p, Scene scene) {
        ServerLevel world = p.serverLevel();
        AABB area = new AABB(STAGE - 24, -70, STAGE - 24, STAGE + 24, -30, STAGE + 24);
        for (Mob old : world.getEntitiesOfClass(Mob.class, area)) old.discard();
        for (StoryActorEntity actor : world.getEntitiesOfClass(StoryActorEntity.class, area)) actor.discard();
        dropAll();
        ResourceLocation power = scene.combo.first();
        give(p, power);
        // The last power's drawn state (Hydrokinesis's water round the waist) goes with it, as a real power change does.
        com.jayptucker.heroesevolved.hydro.HydroService.powerChanged(p);
        p.teleportTo(world, STAGE + .5, -60, STAGE + .5, 0, 10);
        p.setHealth(p.getMaxHealth());
        com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
        PlayerEnergyService.sendNow(p);
        Vec3 foeAt = foeAt();
        ServerPlayer partner = standIn(p, scene.combo.second(), foeAt.x + PARTNER_X, foeAt.z + PARTNER_Z - FOE_Z, "Partner");
        Mob foe = FOE.equals("pillager") ? pillager(world, foeAt, 80) : boss(world, foeAt);
        foe.addTag("combo_preview_foe");
        float wide = foe.getType() == EntityType.ENDER_DRAGON ? 4 : foe.getBbWidth() * .5F;
        pillager(world, foeAt.add(2.2 + wide, 0, 1.4), 80);
        tall = Math.max(0, PowerCombos.height(foe) - 2);
        System.out.println("COMBO_PREVIEW foe " + foe.getType().getDescriptionId() + " reach " + PowerCombos.reach(p, foe)
                + " partner reach " + PowerCombos.reach(partner, foe) + " body " + PowerCombos.body(foe).getClass().getSimpleName()
                + " feet " + PowerCombos.feet(foe, 1) + " ground " + PowerCombos.rooted(world, PowerCombos.feet(foe, 1))
                + " size " + PowerCombos.width(foe) + "x" + PowerCombos.height(foe));
        PowerCombos.sync(p, true);
        System.out.println("COMBO_PREVIEW staged " + scene.name + (scene.side ? " (side)" : "") + " match "
                + (PowerCombos.match(p, partner) == null ? "none" : PowerCombos.match(p, partner).combo().id()));
    }

    private static void give(ServerPlayer p, ResourceLocation power) {
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power));
        PlayerProgressionService.setPowerLevel(p, 10);
        PlayerEnergyService.restore(p, 999);
        PowerCombos.resetCooldown(p);
    }

    /**
     * The boss {@link #FOE} names, its AI off, facing the player. The Dragon keeps its mind (with it off it never puts its
     * wings, neck and chest on its body): it hovers where it is put, its head away and its chest on the foe's spot, kept
     * from swatting the players with its wings or biting (see {@link #calm}).
     */
    private static Mob boss(ServerLevel world, Vec3 at) {
        Mob mob = switch (FOE) {
            case "warden" -> EntityType.WARDEN.create(world);
            case "vanilla_wither" -> EntityType.WITHER.create(world);
            case "wither" -> com.jayptucker.heroesevolved.registry.ModEntities.RIFT_WITHER.get().create(world);
            case "dragon" -> EntityType.ENDER_DRAGON.create(world);
            case "creeper" -> EntityType.CREEPER.create(world); // Worst Fear: what it fears (a cat) is easy to read
            default -> throw new IllegalArgumentException("heroes.preview.combo.foe: " + FOE);
        };
        boolean dragon = mob instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon;
        mob.setNoAi(!dragon);
        mob.refreshDimensions(); // the Rift Wither is made at its summoning size; this is its fighting size
        mob.setPersistenceRequired();
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
        mob.setHealth(400);
        // Facing the player; the Dragon's yaw runs the other way round (its head is toward -z at 0), so it faces away.
        float yaw = 180;
        mob.moveTo(at.x, at.y + (dragon ? 1 : 0), at.z, yaw, 0);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        world.addFreshEntity(mob);
        return mob;
    }

    /** Keeps a staged Dragon from swatting and biting: vanilla's wings and head only strike while its hurt time is 0. */
    private static void calm(ServerPlayer p) {
        for (var dragon : p.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.boss.enderdragon.EnderDragon.class,
                new AABB(p.blockPosition()).inflate(32))) dragon.hurtTime = Math.max(dragon.hurtTime, 2);
    }

    private static Mob pillager(ServerLevel world, Vec3 at, float health) {
        Mob mob = EntityType.PILLAGER.create(world);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        mob.setHealth(health);
        mob.moveTo(at.x, at.y, at.z, 180, 0);
        mob.setYHeadRot(180);
        mob.setYBodyRot(180);
        world.addFreshEntity(mob);
        return mob;
    }

    /** A stand-in player holding {@code power}, seen by the client as an ordinary player, facing the foe. */
    private static ServerPlayer standIn(ServerPlayer you, ResourceLocation power, double x, double z, String name) {
        ServerPlayer standIn = new FakePlayer(you.serverLevel(), new GameProfile(UUID.randomUUID(), name)) {
            @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource damage) { return false; }
        };
        try {
            var connection = standIn.connection.getConnection();
            Field channel = net.minecraft.network.Connection.class.getDeclaredField("channel");
            channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new io.netty.channel.embedded.EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        Vec3 foe = foeAt();
        float yaw = (float) Math.toDegrees(Math.atan2(-(foe.x - x), foe.z - z));
        standIn.moveTo(x, -60, z, yaw, 10);
        standIn.setYHeadRot(yaw);
        standIn.setGameMode(GameType.SURVIVAL);
        give(standIn, power);
        PlayerList list = you.getServer().getPlayerList();
        ComboPreview.<List<ServerPlayer>>field(list, "players").add(standIn);
        ComboPreview.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").put(standIn.getUUID(), standIn);
        you.connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(standIn)));
        you.serverLevel().addNewPlayer(standIn);
        STANDINS.add(standIn);
        return standIn;
    }

    private static void dropAll() {
        for (ServerPlayer p : STANDINS) {
            PowerCombos.Run run = PowerCombos.run(p);
            if (run != null) PowerCombos.end(run, true);
            PlayerList list = p.getServer().getPlayerList();
            ComboPreview.<List<ServerPlayer>>field(list, "players").remove(p);
            ComboPreview.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").remove(p.getUUID());
            if (!p.isRemoved()) p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        }
        STANDINS.clear();
    }

    @SuppressWarnings("unchecked") private static <T> T field(PlayerList list, String name) {
        try {
            Field f = PlayerList.class.getDeclaredField(name);
            f.setAccessible(true);
            return (T) f.get(list);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if (capture == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            System.out.println("COMBO_CAPTURE " + capture);
        } catch (Exception ex) { throw new RuntimeException(ex); }
        capture = null;
    }
}

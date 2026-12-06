package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.ClientTimeFlow;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.expansion.AdvancedTechniques;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.time.TimeBlasts;
import com.jayptucker.heroesevolved.time.TimeSlowService;
import com.jayptucker.heroesevolved.time.TimeStopService;
import com.jayptucker.heroesevolved.time.TimeVeil;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.CameraType;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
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
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Time fields kept to an area (Trello 195): Between Seconds seen from above with its edge laid over the land, its edge
 * from just inside and from outside, a small Still World watched from outside (the traveller seen as they are) and then
 * walked into (frozen on where you last saw them), a speedster's Perception, a blast held in Still World and the same
 * blast spreading slowly in Between Seconds beside a wall and two zombies, and rain hanging inside a Still World's edge
 * while it falls outside (two frames compared). You have no power, so you see what everyone else sees. {@code ./gradlew runClient --init-script tools/areafield-preview.init.gradle}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class AreaFieldPreview {
    private static boolean started;
    private static int ticks, worldTicks, step, waited;
    private static String pending;
    private static ServerPlayer caster;
    private static Zombie held;
    /** The field's centre, chosen on dry land on the server; NaN until then. */
    private static volatile double cx = Double.NaN, cy, cz;
    /** Where the running field really began (the caster's feet), read on the server. */
    private static volatile Vec3 fieldCenter;

    /** A server step still to run: the server lags far behind while new land generates, so the client waits for it. */
    private static volatile boolean busy;
    private static int fieldWaits;

    private static void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        busy = true;
        server.execute(() -> {
            try { PreviewQuiet.guard("AREA", () -> action.accept(server.getPlayerList().getPlayer(mc.player.getUUID()))); }
            finally { busy = false; }
        });
    }

    /**
     * How many held ribbon strokes the client is drawing that begin on the edge of a field of radius {@code r} round
     * {@link #fieldCenter} (the edge is redrawn every tick as a held set), read by reflection.
     */
    private static int edgeStrokes(double r) {
        try {
            Field f = com.jayptucker.heroesevolved.client.effects.LightningRenderer.class.getDeclaredField("HELD");
            f.setAccessible(true);
            List<Object> strokes = new java.util.ArrayList<>();
            for (Object set : ((java.util.Map<?, ?>) f.get(null)).values()) strokes.addAll((List<?>) set);
            int count = 0;
            for (Object stroke : strokes) {
                var points = stroke.getClass().getDeclaredMethod("points");
                points.setAccessible(true);
                Vec3 first = ((Vec3[]) points.invoke(stroke))[0];
                if (Math.abs(Math.hypot(first.x - fieldCenter.x, first.z - fieldCenter.z) - r) < 1.5) count++;
            }
            return count;
        } catch (ReflectiveOperationException e) { return -1; }
    }

    /** Holds the driver until the client knows the field begun at {@link #fieldCenter}, then long enough for its edge. */
    private static void awaitField() {
        if (fieldCenter != null && ClientTimeFlow.radiusAt(fieldCenter, -1) > 0) { fieldWaits = 0; waited = 40; return; }
        if (++fieldWaits > 200) { PreviewQuiet.report("AREA FAIL the field never reached the client"); fieldWaits = 0; return; }
        step--;
        waited = 5;
    }

    @SuppressWarnings("unchecked") private static <T> T field(PlayerList list, String name) {
        try { Field f = PlayerList.class.getDeclaredField(name); f.setAccessible(true); return (T) f.get(list); }
        catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    /** A second player holding {@code power}, seen by the client as an ordinary player. */
    private static ServerPlayer second(ServerPlayer you, net.minecraft.resources.ResourceLocation power, Vec3 at, float yaw, String name) {
        ServerPlayer other = new FakePlayer(you.serverLevel(), new GameProfile(UUID.randomUUID(), name));
        try {
            var connection = other.connection.getConnection();
            Field channel = net.minecraft.network.Connection.class.getDeclaredField("channel");
            channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new io.netty.channel.embedded.EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        other.moveTo(at.x, at.y, at.z, yaw, 0);
        other.setYHeadRot(yaw); other.yBodyRot = yaw;
        other.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
        PlayerProgressionService.setLevel(other, 10);
        PlayerEnergyService.restore(other, 999);
        PlayerList list = you.getServer().getPlayerList();
        AreaFieldPreview.<List<ServerPlayer>>field(list, "players").add(other);
        AreaFieldPreview.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").put(other.getUUID(), other);
        you.connection.send(ClientboundPlayerInfoUpdatePacket.createPlayerInitializing(List.of(other)));
        you.serverLevel().addNewPlayer(other);
        return other;
    }

    private static void drop() {
        if (caster == null) return;
        TimeSlowService.stop(caster); TimeStopService.stop(caster); AdvancedTechniques.endPerception(caster); TimeVeil.forget(caster);
        PlayerList list = caster.getServer().getPlayerList();
        AreaFieldPreview.<List<ServerPlayer>>field(list, "players").remove(caster);
        AreaFieldPreview.<Map<UUID, ServerPlayer>>field(list, "playersByUUID").remove(caster.getUUID());
        caster.serverLevel().removePlayerImmediately(caster, Entity.RemovalReason.DISCARDED);
        caster = null;
    }

    /** The ground at {@code dx, dz} from the centre, standing height. */
    private static Vec3 ground(ServerLevel level, double dx, double dz) {
        int x = (int) Math.floor(cx + dx), z = (int) Math.floor(cz + dz);
        return new Vec3(x + 0.5, surface(level, x, z), z + 0.5);
    }

    /** The ground's height, generating the chunk first: an unloaded chunk's heightmap reads as the bottom of the world. */
    private static int surface(ServerLevel level, int x, int z) {
        level.getChunk(x >> 4, z >> 4);
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    /** Stand the real player at {@code dx, dz} from the centre, looking along {@code yaw} (0 = south, 180 = north). */
    private static void stand(ServerPlayer you, double dx, double dz, float yaw, float pitch) {
        Vec3 at = ground(you.serverLevel(), dx, dz);
        you.teleportTo(you.serverLevel(), at.x, at.y, at.z, yaw, pitch);
    }

    private static void radius(double blocks) {
        HeroesEvolvedConfig.COMMON.timeFieldRadius.set(blocks);
        HeroesEvolvedConfig.COMMON.timeFieldPerceptionRadius.set(blocks);
    }

    private static void camera(Vec3 at, Vec3 look) {
        Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
        TempestCamera.fix(at, look);
    }

    /**
     * The ground under {@code dx, dz} from the centre, on the client (its chunk is loaded). Clients are sent only the
     * {@code WORLD_SURFACE} and {@code MOTION_BLOCKING} heightmaps, so this steps down from the latter through leaves,
     * as the edge's own {@code TimeEffects.surface} does.
     */
    private static Vec3 seen(Minecraft mc, double dx, double dz) {
        int x = (int) Math.floor(cx + dx), z = (int) Math.floor(cz + dz);
        return new Vec3(x + 0.5, clientSurface(mc, x, z), z + 0.5);
    }

    private static int clientSurface(Minecraft mc, int x, int z) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z);
        int floor = Math.max(mc.level.getMinBuildHeight(), at.getY() - 40);
        while (at.getY() > floor) {
            var state = mc.level.getBlockState(at);
            if (!state.getFluidState().isEmpty() || (state.blocksMotion() && !state.is(net.minecraft.tags.BlockTags.LEAVES))) break;
            at.move(0, -1, 0);
        }
        return at.getY() + 1;
    }

    /** A side view of the edge where it crosses south of the centre, {@code r} out: from inside or outside, a little up. */
    private static void edgeView(Minecraft mc, double r, boolean inside) {
        Vec3 edge = seen(mc, 0, r);
        Vec3 at = inside ? seen(mc, -7, r - 13) : seen(mc, 7, r + 13);
        camera(at.add(0, 3.2, 0), edge.add(inside ? 5 : -5, 1.3, 0));
    }

    private static void firstPerson() {
        TempestCamera.fix(null, null);
        Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON);
    }

    private static void shot(String name) { pending = "area-" + name + ".png"; }

    /** Whether the client has the chunks under the ring's eight compass points (the edge is drawn only over loaded land). */
    private static boolean ringLoaded(Minecraft mc, double r) {
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            if (!mc.level.hasChunk((int) Math.floor(cx + Math.cos(a) * r) >> 4, (int) Math.floor(cz + Math.sin(a) * r) >> 4)) return false;
        }
        return true;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("heroes.preview.areafield")) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(16);
            mc.options.cloudStatus().set(CloudStatus.OFF);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Area-" + System.currentTimeMillis(),
                    new LevelSettings("Area field preview", GameType.SURVIVAL, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(195L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        worldTicks++;
        if (worldTicks < 150) return;
        if (busy) return;
        if (waited > 0) { waited--; return; }
        switch (step++) {
            // ---- Stage: dry land well away from spawn, every chunk of the ring loaded.
            case 0 -> onServer(mc, p -> {
                p.serverLevel().setDayTime(6000);
                p.getAbilities().invulnerable = true; p.getAbilities().mayfly = true; p.onUpdateAbilities();
                ServerLevel level = p.serverLevel();
                for (int[] spot : new int[][]{{1400, 300}, {1800, -600}, {-1500, 900}, {2400, 1200}, {-2200, -1700}}) {
                    BlockPos top = new BlockPos(spot[0], surface(level, spot[0], spot[1]), spot[1]);
                    if (level.getFluidState(top.below()).isEmpty() && top.getY() > level.getSeaLevel()) {
                        cx = spot[0] + 0.5; cz = spot[1] + 0.5; cy = top.getY();
                        break;
                    }
                }
                if (Double.isNaN(cx)) { cx = 1400.5; cz = 300.5; cy = surface(level, 1400, 300); }
                PreviewQuiet.report("AREA field centre " + Math.round(cx) + " " + Math.round(cy) + " " + Math.round(cz));
                radius(128);
                p.teleportTo(level, cx, cy, cz, 0, 0);
            });
            case 1 -> {
                if (Double.isNaN(cx) || !ringLoaded(mc, 128)) { step--; waited = 20; if (worldTicks > 150 + 2400) { PreviewQuiet.report("AREA FAIL the ring's land never loaded"); PreviewQuiet.quit(); } }
                else { mc.options.hideGui = true; waited = 100; }
            }
            // ---- Between Seconds, from above: the clock at the centre and the edge laid over the land, 128 blocks out.
            case 2 -> onServer(mc, p -> {
                caster = second(p, ModAbilities.TIME_MANIPULATION_ID, ground(p.serverLevel(), 0, 0), 0, "Traveller");
                TimeSlowService.hold(caster, 5);
                fieldCenter = caster.position();
            });
            case 3 -> awaitField();
            case 4 -> PreviewQuiet.check("AREA", ClientTimeFlow.radiusAt(fieldCenter, -1) > 100,
                    "the client knows the field's full radius (" + ClientTimeFlow.radiusAt(fieldCenter, -1) + ")");
            case 5 -> { camera(new Vec3(cx, cy + 60, cz + 200), new Vec3(cx, cy, cz + 60)); onServer(mc, p -> stand(p, 0, 204, 180, 0)); waited = 100; }
            case 6 -> {
                if (!mc.levelRenderer.hasRenderedAllSections() && ++fieldWaits < 60) { step--; waited = 5; return; }
                fieldWaits = 0;
                PreviewQuiet.check("AREA", edgeStrokes(128) > 0, "the edge is drawn for someone 76 blocks outside it (" + edgeStrokes(128) + " strokes)");
                shot("1-slow-arc-from-above");
                waited = 10;
            }
            // ---- Just inside the edge, looking out at it: the amber cast, the ring and its wall.
            case 7 -> { edgeView(mc, 128, true); onServer(mc, p -> stand(p, -8, 113, 0, 12)); }
            case 8 -> { waited = 100; }
            case 9 -> PreviewQuiet.check("AREA", ClientTimeFlow.rate(mc.player.getX(), mc.player.getY(), mc.player.getZ()) < 1,
                    "inside the field, time is slowed where you stand");
            case 10 -> { shot("2-slow-edge-from-inside"); waited = 10; }
            // ---- Outside, looking in: nothing slowed here, the edge plain to see.
            case 11 -> { edgeView(mc, 128, false); onServer(mc, p -> stand(p, 8, 143, 180, 10)); }
            case 12 -> { waited = 60; }
            case 13 -> PreviewQuiet.check("AREA", ClientTimeFlow.rate(mc.player.getX(), mc.player.getY(), mc.player.getZ()) == 1,
                    "outside the field, time runs as usual");
            case 14 -> { shot("3-slow-edge-from-outside"); waited = 10; }
            case 15 -> { firstPerson(); onServer(mc, p -> drop()); waited = 30; }
            // ---- A small Still World (fieldRadius 24): from outside you watch the traveller move...
            case 16 -> onServer(mc, p -> {
                radius(24);
                ServerLevel level = p.serverLevel();
                caster = second(p, ModAbilities.TIME_MANIPULATION_ID, ground(level, 0, 0), 0, "Traveller");
                held = EntityType.ZOMBIE.create(level);
                Vec3 z = ground(level, -4, 10);
                held.moveTo(z.x, z.y, z.z, 0, 0);
                held.setNoAi(true); held.setPersistenceRequired();
                level.addFreshEntity(held);
                stand(p, 0, 34, 180, 8);
            });
            case 17 -> { waited = 30; }
            case 18 -> onServer(mc, p -> { PlayerEnergyService.restore(caster, 999); TimeStopService.hold(caster, 5, false); fieldCenter = caster.position(); });
            case 19 -> awaitField();
            case 20 -> onServer(mc, p -> { Vec3 at = ground(p.serverLevel(), 3, 16); caster.moveTo(at.x, at.y, at.z, 0, 0); caster.setYHeadRot(0); });
            case 21 -> { waited = 30; }
            case 22 -> {
                PreviewQuiet.check("AREA", !TimeVeilSees.frozen(mc), "outside Still World you are not held");
                PreviewQuiet.check("AREA", edgeStrokes(24) > 20, "the edge's wall stands where you can see it (" + edgeStrokes(24) + " strokes)");
            }
            case 23 -> { shot("4-stop-outsider-sees-traveller"); waited = 6; }
            // ---- ...then walk in: you freeze on where you last saw them, wherever they go.
            case 24 -> onServer(mc, p -> stand(p, 0, 20, 180, 8));
            case 25 -> { waited = 20; }
            case 26 -> onServer(mc, p -> { Vec3 at = ground(p.serverLevel(), -8, 4); caster.moveTo(at.x, at.y, at.z, 90, 0); caster.setYHeadRot(90); });
            case 27 -> { waited = 30; }
            case 28 -> PreviewQuiet.check("AREA", TimeVeilSees.frozen(mc), "walking in, time holds you");
            case 29 -> { shot("5-stop-walked-in-stand-in"); waited = 6; }
            case 30 -> { onServer(mc, p -> { drop(); if (held != null) held.discard(); held = null; radius(128); }); waited = 40; }
            // ---- A speedster's Perception: the same edge in gold.
            case 31 -> onServer(mc, p -> {
                caster = second(p, ModAbilities.SUPERSPEED_ID, ground(p.serverLevel(), 0, 0), 0, "Runner");
                AdvancedTechniques.startPerception(caster);
                fieldCenter = caster.position();
                stand(p, -8, 113, 0, 12);
            });
            case 32 -> awaitField();
            case 33 -> { edgeView(mc, 128, true); waited = 100; }
            case 34 -> { shot("6-perception-edge"); waited = 10; }
            case 35 -> { camera(new Vec3(cx, cy + 60, cz + 200), new Vec3(cx, cy, cz + 60)); onServer(mc, p -> stand(p, 0, 204, 180, 0)); waited = 100; }
            case 36 -> {
                if (!mc.levelRenderer.hasRenderedAllSections() && ++fieldWaits < 60) { step--; waited = 5; return; }
                fieldWaits = 0;
                PreviewQuiet.check("AREA", edgeStrokes(128) > 0, "Perception's edge is drawn for someone 76 blocks outside it (" + edgeStrokes(128) + " strokes)");
                shot("7-perception-arc-from-above");
                waited = 10;
            }
            case 37 -> { firstPerson(); onServer(mc, p -> drop()); waited = 20; }
            // ---- A blast in a small Still World: it hangs as a fireball, a wall behind it and two husks beside it untouched.
            case 38 -> onServer(mc, p -> {
                radius(24);
                ServerLevel level = p.serverLevel();
                caster = second(p, ModAbilities.TIME_MANIPULATION_ID, ground(level, 0, 0), 0, "Traveller");
                stage(level, 8, 6);
                PlayerEnergyService.restore(caster, 999);
                TimeStopService.hold(caster, 5, false);
                fieldCenter = caster.position();
                stand(p, 6, 31, 180, 8);
            });
            case 39 -> awaitField();
            case 40 -> onServer(mc, p -> blast(p.serverLevel()));
            case 41 -> { blastView(mc, 8, 6); waited = 30; }
            case 42 -> {
                PreviewQuiet.check("AREA", TimeBlasts.held() == 1, "a blast set off in stopped time hangs (" + TimeBlasts.held() + " held)");
                PreviewQuiet.check("AREA", foesUnhurt(), "nothing near it is struck while it hangs");
                shot("8-stop-blast-held");
                waited = 10;
            }
            case 43 -> { onServer(mc, p -> TimeStopService.stop(caster)); waited = 40; }
            case 44 -> PreviewQuiet.check("AREA", TimeBlasts.held() == 0, "time runs and the held blast goes off");
            // ---- Another blast, in Between Seconds (one tick in seven) on fresh ground: its front spreads, the near husk struck,
            // the wall and the far husk not yet.
            case 45 -> onServer(mc, p -> {
                stage(p.serverLevel(), -9, -7);
                PlayerEnergyService.restore(caster, 999);
                TimeSlowService.hold(caster, 1);
                fieldCenter = caster.position();
            });
            case 46 -> awaitField();
            case 47 -> { blastView(mc, -9, -7); waited = 20; }
            case 48 -> { onServer(mc, p -> blast(p.serverLevel())); waited = 9; }
            case 49 -> {
                PreviewQuiet.check("AREA", TimeBlasts.going() == 1, "a blast set off in slowed time goes off slowly (" + TimeBlasts.going() + " going)");
                PreviewQuiet.check("AREA", nearFoe != null && nearFoe.getHealth() < nearFoe.getMaxHealth(), "its front has struck the near husk");
                PreviewQuiet.check("AREA", farFoe != null && farFoe.isAlive() && farFoe.getHealth() == farFoe.getMaxHealth(),
                        "and hasn't reached the far husk yet");
                shot("9-slow-blast-spreading");
                waited = 10;
            }
            case 50 -> { firstPerson(); onServer(mc, p -> { drop(); clearFoes(); }); waited = 40; }
            // ---- Rain at the edge of a Still World, somewhere it rains: inside it hangs, outside it falls (two frames compared).
            case 51 -> onServer(mc, p -> {
                ServerLevel level = p.serverLevel();
                BlockPos wet = rainy(level);
                cx = wet.getX() + 0.5; cz = wet.getZ() + 0.5; cy = surface(level, wet.getX(), wet.getZ());
                PreviewQuiet.report("AREA rain stage " + wet.getX() + " " + wet.getZ() + " in "
                        + level.getBiome(wet).unwrapKey().map(k -> k.location().getPath()).orElse("?"));
                stand(p, 0, 27, 90, 10);
            });
            case 52 -> {
                if (!mc.level.hasChunk((int) Math.floor(cx) >> 4, (int) Math.floor(cz) >> 4)
                        || !mc.levelRenderer.hasRenderedAllSections() && ++fieldWaits < 80) { step--; waited = 10; return; }
                fieldWaits = 0;
                waited = 40;
            }
            case 53 -> onServer(mc, p -> {
                radius(24);
                ServerLevel level = p.serverLevel();
                caster = second(p, ModAbilities.TIME_MANIPULATION_ID, ground(level, 0, 0), 0, "Traveller");
                level.setWeatherParameters(0, 12000, true, false);
                PlayerEnergyService.restore(caster, 999);
                TimeStopService.hold(caster, 5, false);
                fieldCenter = caster.position();
            });
            case 54 -> awaitField();
            case 55 -> {
                // Just outside the edge's south point (0.6 of a block), looking west along it: rain is drawn ten blocks round
                // the camera, so the columns to the left are outside the field and those to the right, past the first block,
                // inside it.
                Vec3 eye = new Vec3(cx, clientSurface(mc, (int) Math.floor(cx), (int) Math.floor(cz + 24.6)) + 2.0, cz + 24.6);
                camera(eye, eye.add(-12, -1.0, 0));
                waited = 160;
            }
            case 56 -> { grab = "a"; waited = 6; }
            case 57 -> { grab = "b"; shot("10-rain-edge"); waited = 4; }
            case 58 -> {
                double outside = change(0, 0.25), inside = change(0.8, 1);
                PreviewQuiet.check("AREA", outside > 0.4 && inside < outside * 0.35,
                        "rain outside the edge falls and rain inside hangs (change between frames: outside " + String.format("%.2f", outside)
                                + ", inside " + String.format("%.2f", inside) + ")");
            }
            case 59 -> { firstPerson(); onServer(mc, p -> { drop(); p.serverLevel().setWeatherParameters(12000, 0, false, false); }); waited = 20; }
            case 60 -> PreviewQuiet.quit();
            default -> { }
        }
    }

    /** Where the blast goes off: a block and a half over the ground, between the wall and the two zombies. */
    private static volatile Vec3 heart = Vec3.ZERO;
    private static net.minecraft.world.entity.monster.Husk nearFoe, farFoe;
    /** Two frames grabbed a few ticks apart, to see what moved. */
    private static String grab;
    private static final Map<String, com.mojang.blaze3d.platform.NativeImage> FRAMES = new java.util.HashMap<>();

    /**
     * A blast's stage at {@code ox, oz} from the centre: the heart a block and a half over the ground, a stone-brick wall
     * four blocks south of it, a husk two blocks east (husks don't burn in daylight) and one six blocks west.
     */
    private static void stage(ServerLevel level, double ox, double oz) {
        clearFoes();
        heart = ground(level, ox, oz).add(0, 1.5, 0);
        for (int dx = -2; dx <= 2; dx++) {
            Vec3 foot = ground(level, ox + dx, oz + 4);
            for (int dy = 0; dy < 3; dy++)
                level.setBlockAndUpdate(BlockPos.containing(foot.x, foot.y + dy, foot.z), net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState());
        }
        nearFoe = foe(level, ground(level, ox + 2, oz));
        farFoe = foe(level, ground(level, ox - 6, oz - 1));
    }

    /** From the north, a little above, the blast's heart in the middle and its wall behind it. */
    private static void blastView(Minecraft mc, double ox, double oz) {
        camera(seen(mc, ox + 2, oz - 11).add(0, 3.5, 0), heart.add(0, -0.3, 0));
    }

    private static net.minecraft.world.entity.monster.Husk foe(ServerLevel level, Vec3 at) {
        var husk = EntityType.HUSK.create(level);
        husk.moveTo(at.x, at.y, at.z, 90, 0);
        husk.setNoAi(true); husk.setPersistenceRequired();
        level.addFreshEntity(husk);
        return husk;
    }

    /** Dry land where it rains (not too cold, not a desert or savanna), nearest the stage first. */
    private static BlockPos rainy(ServerLevel level) {
        for (int ring = 1; ring <= 24; ring++)
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI / 8;
                int x = (int) Math.floor(cx + Math.cos(a) * ring * 96), z = (int) Math.floor(cz + Math.sin(a) * ring * 96);
                // Rain is drawn ten blocks round the camera, which stands at the edge's south point: it must rain all round
                // there, inside and out (the first stage found sat on a savanna border, dry outside the edge).
                boolean wet = true;
                for (int[] o : new int[][]{{0, 0}, {0, 24}, {-10, 24}, {10, 24}, {-10, 32}, {10, 32}, {0, 36}, {-10, 16}, {10, 16}}) {
                    BlockPos at = new BlockPos(x + o[0], 90, z + o[1]);
                    var biome = level.getBiome(at);
                    if (biome.is(net.minecraft.tags.BiomeTags.IS_OCEAN) || biome.is(net.minecraft.tags.BiomeTags.IS_RIVER)
                            || biome.value().getPrecipitationAt(at) != net.minecraft.world.level.biome.Biome.Precipitation.RAIN) { wet = false; break; }
                }
                if (!wet) continue;
                int y = surface(level, x, z);
                if (level.getFluidState(new BlockPos(x, y - 1, z)).isEmpty() && y > level.getSeaLevel()) return new BlockPos(x, y, z);
            }
        PreviewQuiet.report("AREA FAIL no rainy land near the stage");
        return BlockPos.containing(cx, cy, cz);
    }

    private static void clearFoes() {
        if (nearFoe != null) nearFoe.discard();
        if (farFoe != null) farFoe.discard();
        nearFoe = farFoe = null;
    }

    private static boolean foesUnhurt() {
        return nearFoe != null && farFoe != null && nearFoe.getHealth() == nearFoe.getMaxHealth() && farFoe.getHealth() == farFoe.getMaxHealth();
    }

    private static void blast(ServerLevel level) {
        level.explode(null, heart.x, heart.y, heart.z, 4.0F, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
    }

    /** The mean change in brightness between the two grabbed frames, across a band of the picture's width (0 to 1). */
    private static double change(double from, double to) {
        var a = FRAMES.get("a");
        var b = FRAMES.get("b");
        if (a == null || b == null) return -1;
        long sum = 0, count = 0;
        int x0 = (int) (a.getWidth() * from), x1 = (int) (a.getWidth() * to);
        for (int y = 0; y < a.getHeight(); y += 2)
            for (int x = x0; x < x1; x += 2) {
                sum += Math.abs(luma(a.getPixelRGBA(x, y)) - luma(b.getPixelRGBA(x, y)));
                count++;
            }
        return count == 0 ? -1 : (double) sum / count;
    }

    private static int luma(int abgr) { return ((abgr & 255) * 3 + ((abgr >> 8) & 255) * 6 + ((abgr >> 16) & 255)) / 10; }

    /** What the client knows of being held: the note that time holds you (2 stopped, 1 slowed, 0 free). */
    private static final class TimeVeilSees {
        static boolean frozen(Minecraft mc) { return com.jayptucker.heroesevolved.client.TimeHeldClient.state() == 2; }
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (grab != null) {
            var old = FRAMES.put(grab, Screenshot.takeScreenshot(Minecraft.getInstance().getMainRenderTarget()));
            if (old != null) old.close();
            grab = null;
        }
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent()); image.writeToFile(out);
            System.out.println("AREA_CAPTURE " + pending);
        } catch (Exception ex) { throw new RuntimeException(ex); }
        pending = null;
    }
}

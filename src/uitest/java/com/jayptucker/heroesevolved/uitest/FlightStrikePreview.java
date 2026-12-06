package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.flight.CruiseStrikes;
import com.jayptucker.heroesevolved.flight.FlightDynamicsService;
import com.jayptucker.heroesevolved.flight.FlightService;
import com.jayptucker.heroesevolved.flight.SoundBarrier;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Husk;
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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Flight's cruise strikes (December 2026, {@code flight/CruiseStrikes}), each flown for real past husks on flat ground
 * and photographed from a fixed camera off to the side: the collar of a boom to come and the barrier's shockwave
 * throwing the husks aside, a ram through a line of them, a steep dive with its mark on the ground and the strike, and a
 * hard low turn leaving wingtip vortices that draw husks in and throw them. Run with
 * {@code ./gradlew runClient --init-script tools/flight-strike-preview.init.gradle}; photographs land in
 * {@code build/flight-strike-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class FlightStrikePreview {
    private static final String TAG = "FLIGHT_STRIKE_PREVIEW";
    /** The staging area: force-loaded flat ground well away from spawn. Feet stand at y -60. */
    private static final int X = 200, Z = 200;
    private static final double FLOOR = -60;
    private static boolean started;
    private static int startup, age;
    private static String pending;
    /** A fixed camera (absolute), or null for the player's own view. */
    private static Vec3 seat, aim;
    private static final List<UUID> FOES = new ArrayList<>();
    /** Whether the last husk placed (in the dive, the far one) has been hurt. */
    private static volatile boolean farHurt;
    private static volatile int booms, hurt, slowed, vortices, standing, flying, slowedMost, clock;
    private static volatile double serverSpeed, pulled;
    private static int collarAt = -1, boomAt = -1, ramAt = -1, diveAt = -1, wakeAt = -1;
    private static volatile Vec3 firstVortex;

    private static final int START = 330;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.flightstrike"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> PreviewQuiet.guard(TAG, () -> action.accept(server.getPlayerList().getPlayer(id))));
    }

    private static ServerLevel world(ServerPlayer p) { return p.getServer().overworld(); }

    private static void stage(ServerPlayer p) {
        var world = world(p);
        for (int cx = (X - 32) >> 4; cx <= (X + 96) >> 4; cx++)
            for (int cz = (Z - 48) >> 4; cz <= (Z + 96) >> 4; cz++)
                world.setChunkForced(cx, cz, true);
        p.teleportTo(world, X + .5, FLOOR, Z + .5, -90, 0);
        System.out.println(TAG + " staged at " + p.blockPosition() + " on " + world.getBlockState(p.blockPosition().below()));
    }

    /** A flyer in the air at {@code (x, y, z)} facing {@code yaw}, {@code pitch}, flight on, at the wheel step asked for. */
    private static void fly(ServerPlayer p, double x, double y, double z, float yaw, float pitch, int step) {
        FlightDynamicsService.forget(p);
        FlightService.stopForPowerRemoval(p);
        SoundBarrier.forget(p);
        CruiseStrikes.forget(p);
        CooldownService.clearAll(p);
        PlayerEnergyService.restore(p, 999);
        p.removeAllEffects();
        p.teleportTo(world(p), x, y, z, yaw, pitch);
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
        p.setOnGround(false);
        FlightService.toggleFlight(p);
        FlightService.setForwardInput(p, true);
        for (int i = 0; i < step; i++) FlightService.changeSpeed(p, 1);
    }

    /** Husks standing on the ground: real foes, which keep their footing in the sun and ignore a creative player. */
    private static void foes(ServerPlayer p, Vec3... at) {
        clearFoes(p);
        for (Vec3 spot : at) {
            Husk husk = EntityType.HUSK.create(world(p));
            husk.moveTo(spot.x, FLOOR, spot.z, 90, 0);
            husk.setPersistenceRequired();
            husk.setSilent(true);
            // Rooted where they stand, so each shot shows who was in reach (they walked a few blocks toward the flyer in
            // the 17 ticks of a dive), but still thrown by a blow.
            husk.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            world(p).addFreshEntity(husk);
            FOES.add(husk.getUUID());
        }
    }

    private static void clearFoes(ServerPlayer p) {
        for (UUID id : FOES) if (world(p).getEntity(id) != null) world(p).getEntity(id).discard();
        FOES.clear();
    }

    /** Watches the flight, the barrier, the foes and the vortices on the server, for the shots to be timed by. */
    private static void watch(Minecraft mc) {
        server(mc, p -> {
            PlayerEnergyService.restore(p, 999);
            booms = SoundBarrier.booms(p);
            serverSpeed = p.getDeltaMovement().length();
            flying = p.getData(ModDataAttachments.PLAYER_FLIGHT.get()).flightEnabled() ? 1 : 0;
            int h = 0, s = 0;
            double in = 0;
            List<Vec3> wakes = CruiseStrikes.vortices(p);
            for (UUID id : FOES) {
                if (!(world(p).getEntity(id) instanceof LivingEntity foe)) continue;
                if (foe.getHealth() < foe.getMaxHealth()) h++;
                if (foe.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)) s++;
                for (Vec3 wake : wakes) {
                    Vec3 toward = wake.subtract(foe.position()).multiply(1, 0, 1);
                    if (toward.length() < CruiseStrikes.WAKE_PULL + .5 && toward.lengthSqr() > 1e-4)
                        in = Math.max(in, foe.getDeltaMovement().multiply(1, 0, 1).dot(toward.normalize()));
                }
            }
            hurt = h;
            boolean wasFar = farHurt;
            farHurt = !FOES.isEmpty() && world(p).getEntity(FOES.get(FOES.size() - 1)) instanceof LivingEntity far
                    && far.getHealth() < far.getMaxHealth();
            if (farHurt && !wasFar && world(p).getEntity(FOES.get(FOES.size() - 1)) instanceof LivingEntity far)
                System.out.println(String.format(java.util.Locale.ROOT, "%s FAR-HURT t=%d by %s at %s health %.1f flyer %s",
                        TAG, clock, far.getLastDamageSource() == null ? "?" : far.getLastDamageSource().getMsgId(),
                        far.position(), far.getHealth(), p.position()));
            slowed = s;
            slowedMost = Math.max(slowedMost, s);
            if (wakes.size() > standing) System.out.println(String.format(java.util.Locale.ROOT,
                    "%s VORTEX t=%d at %s flyer %.1f %.1f %.1f yaw %.0f pitch %.0f v %s", TAG, clock, wakes.get(wakes.size() - 1),
                    p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot(), p.getDeltaMovement()));
            if (clock >= 130 && clock < 180 && flying == 1) System.out.println(String.format(java.util.Locale.ROOT,
                    "%s DIVE t=%d at %.2f %.2f %.2f yaw %.0f pitch %.0f v %s", TAG, clock, p.getX(), p.getY(), p.getZ(),
                    p.getYRot(), p.getXRot(), p.getDeltaMovement()));
            pulled = Math.max(pulled, in);
            standing = wakes.size();
            vortices = Math.max(vortices, wakes.size());
            if (firstVortex == null && !wakes.isEmpty()) firstVortex = wakes.get(0);
        });
    }

    @SubscribeEvent public static void camera(RenderFrameEvent.Pre event) {
        if (!on() || seat == null || Minecraft.getInstance().player == null) return;
        TempestCamera.fix(seat, aim);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(8);
            mc.options.fov().set(70);
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("FlightStrike-" + System.currentTimeMillis(),
                    new LevelSettings("Flight strike preview", GameType.CREATIVE, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(91L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        if (age == 104) { server(mc, com.jayptucker.heroesevolved.story.prologue.PrologueService::skip); return; }
        if (age == 110) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
            server(mc, p -> {
                CryoChamberService.release(p);
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                        .assignDormant(ModAbilities.FLIGHT_ID).unlock(ModAbilities.FLIGHT_ID));
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.FLIGHT_ID));
                PlayerProgressionService.setLevel(p, 5);
                PlayerPowerSyncService.sync(p);
                stage(p);
                world(p).setDayTime(5000);
            });
            return;
        }
        if (age < START) return;
        if (age % 20 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        script(mc, age - START);
    }

    private static void turn(Minecraft mc, float yaw, float pitch) {
        mc.player.setYRot(yaw);
        mc.player.setXRot(pitch);
        server(mc, p -> { p.setYRot(yaw); p.setXRot(pitch); });
    }

    private static void script(Minecraft mc, int t) {
        clock = t;
        watch(mc);
        double z = Z + .5;

        // 1. Speeding up past husks: the collar tightens ahead of the flyer, then the boom throws them aside.
        if (t == 0) {
            mc.options.keyUp.setDown(true);
            seat = new Vec3(X + 15, FLOOR + 5, z + 15);
            aim = new Vec3(X + 15, FLOOR + 1.5, z);
            server(mc, p -> {
                foes(p, new Vec3(X + 11, 0, z + 3), new Vec3(X + 14, 0, z - 3), new Vec3(X + 17, 0, z + 3.5),
                        new Vec3(X + 20, 0, z - 3), new Vec3(X + 23, 0, z + 3), new Vec3(X + 26, 0, z - 3.5));
                fly(p, X + .5, FLOOR + 2.5, z, -90, 0, 4);
            });
        }
        if (t > 2 && t < 50 && collarAt < 0 && booms == 0 && serverSpeed > 1.85) { collarAt = t; pending = "flight-strike-1-collar-a.png"; }
        if (collarAt > 0 && t == collarAt + 2 && booms == 0) pending = "flight-strike-1-collar-b.png";
        if (t > 2 && t < 50 && boomAt < 0 && booms > 0) boomAt = t;
        if (boomAt > 0) {
            if (t == boomAt + 1) pending = "flight-strike-1-shock-a.png";
            if (t == boomAt + 4) pending = "flight-strike-1-shock-b.png";
            if (t == boomAt + 9) pending = "flight-strike-1-shock-c.png";
        }
        if (t == 60) {
            PreviewQuiet.check(TAG, booms == 1, "speeding up past the husks breaks the barrier once (" + booms + ")");
            PreviewQuiet.check(TAG, collarAt > 0, "the collar showed before the boom (speed passed 2 before it broke)");
            PreviewQuiet.check(TAG, slowedMost >= 2 && hurt == 0,
                    "the boom staggered the husks beside the path (" + slowedMost + ") and hurt none (" + hurt + ")");
        }

        // 2. A ram through a line of husks at the third speed, a block over the ground.
        if (t == 70) {
            seat = new Vec3(X + 28, FLOOR + 3, z + 12);
            aim = new Vec3(X + 29, FLOOR + 1, z);
            server(mc, p -> {
                foes(p, new Vec3(X + 22.5, 0, z), new Vec3(X + 30.5, 0, z), new Vec3(X + 38.5, 0, z));
                fly(p, X + .5, FLOOR + 1, z, -90, 0, 3);
            });
        }
        if (t > 72 && t < 120 && ramAt < 0 && hurt > 0) ramAt = t;
        if (ramAt > 0) {
            if (t == ramAt + 1) pending = "flight-strike-2-ram-a.png";
            if (t == ramAt + 3) pending = "flight-strike-2-ram-b.png";
            if (t == ramAt + 8) pending = "flight-strike-2-ram-c.png";
        }
        if (t == 120) {
            PreviewQuiet.check(TAG, hurt >= 2, "the flyer rammed the husks in the line (" + hurt + " of 3)");
            PreviewQuiet.check(TAG, vortices == 0, "a straight flight leaves no vortex, rams or not (" + vortices + ")");
        }

        // 3. A steep dive from 30 blocks up onto a ring of husks: the mark on the ground, then the strike.
        if (t == 130) {
            // Cruise steers along the look, 30 down at 55 degrees, but between the server's packets the client coasts a
            // little shallower, so the dive really lands 23 to 25 on (logged over four runs), not 21.
            double land = X + .5 + 24;
            seat = new Vec3(land - 4, FLOOR + 6, z + 17);
            aim = new Vec3(land, FLOOR + 3, z);
            server(mc, p -> {
                FlightDynamicsService.forget(p);
                foes(p, new Vec3(land + 2.5, 0, z), new Vec3(land - 2.5, 0, z + 1), new Vec3(land, 0, z - 2.8),
                        new Vec3(land + 1, 0, z + 3), new Vec3(land + 9, 0, z));
                fly(p, X + .5, FLOOR + 30, z, -90, 55, 4);
                FlightDynamicsService.addMomentum(p, 60);
            });
        }
        if (t > 130 && t < 175 && diveAt < 0) turn(mc, -90, 55);
        if (t > 130 && t < 150 && diveAt < 0 && mc.player != null) {
            // The client's own path and velocity, which the dive mark is drawn from.
            var me = mc.player;
            Vec3 step = me.position().subtract(me.xOld, me.yOld, me.zOld);
            System.out.println(String.format(java.util.Locale.ROOT, "%s DIVE-CLIENT t=%d at %.2f %.2f step %s (%.0f deg) v %s (%.0f deg)",
                    TAG, t, me.getX(), me.getY(), step, Math.toDegrees(Math.atan2(-step.y, step.horizontalDistance())),
                    me.getDeltaMovement(), Math.toDegrees(Math.atan2(-me.getDeltaMovement().y, me.getDeltaMovement().horizontalDistance()))));
        }
        if (t == 139) pending = "flight-strike-3-dive-mark-a.png";
        if (t == 142) pending = "flight-strike-3-dive-mark-b.png";
        if (t > 132 && t < 175 && diveAt < 0 && flying == 0) diveAt = t;
        if (diveAt > 0) {
            if (t == diveAt + 1) pending = "flight-strike-3-dive-strike-a.png";
            if (t == diveAt + 4) pending = "flight-strike-3-dive-strike-b.png";
            if (t == diveAt + 10) pending = "flight-strike-3-dive-strike-c.png";
        }
        if (t == 180) {
            PreviewQuiet.check(TAG, diveAt > 0, "the dive landed and ended the flight");
            PreviewQuiet.check(TAG, hurt >= 3 && !farHurt, "the strike hurt the husks round the landing (" + hurt
                    + "), not the far one (" + (farHurt ? "hurt" : "untouched") + ")");
        }

        // 4. A hard turn low over the ground at the third speed: vortices on the outside draw husks in.
        if (t == 190) {
            firstVortex = null;
            vortices = 0;
            pulled = 0;
            seat = null;
            TempestCamera.fix(null, null);
            server(mc, p -> { clearFoes(p); fly(p, X + .5, FLOOR + 4, z + 50, -90, 0, 3); });
        }
        if (t >= 205 && t < 232) turn(mc, -90 - (t - 204) * 9, 0);
        if (t > 206 && wakeAt < 0 && firstVortex != null) {
            wakeAt = t;
            Vec3 at = firstVortex;
            seat = at.add(-9, 6, 12);
            aim = at.add(0, 2, 0);
            // Husks round the first vortex, inside its reach and out of it.
            server(mc, p -> foes(p, at.add(3, 0, 0), at.add(-2.5, 0, 2), at.add(.5, 0, -3.2), at.add(7, 0, 0)));
        }
        if (wakeAt > 0) {
            if (t == wakeAt + 3) pending = "flight-strike-4-vortex-forming.png";
            if (t == wakeAt + 14) pending = "flight-strike-4-vortex-pulling.png";
            if (t == wakeAt + 22) pending = "flight-strike-4-vortex-throw.png";
            if (t == wakeAt + 32) pending = "flight-strike-4-vortex-late.png";
        }
        if (t == 300) {
            PreviewQuiet.check(TAG, vortices >= 2 && vortices <= CruiseStrikes.WAKE_ALIVE,
                    "the hard turn left vortices behind (" + vortices + " at once at most)");
            PreviewQuiet.check(TAG, pulled > .1, String.format(java.util.Locale.ROOT, "a vortex drew a husk in (%.2f)", pulled));
            PreviewQuiet.check(TAG, hurt == 0, "the vortices hurt no one directly (" + hurt + ")");
        }
        if (t == 305) {
            mc.options.keyUp.setDown(false);
            seat = null;
            TempestCamera.fix(null, null);
            server(mc, FlightStrikePreview::clearFoes);
        }
        if (t == 310) PreviewQuiet.quit();
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post event) {
        if (pending == null || !on()) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            System.out.println(TAG + " CAPTURE " + pending);
        } catch (Exception ex) {
            PreviewQuiet.report(TAG + " FAIL could not save " + pending + ": " + ex);
        }
        pending = null;
    }
}

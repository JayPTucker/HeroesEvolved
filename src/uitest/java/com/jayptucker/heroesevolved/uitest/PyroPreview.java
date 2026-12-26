package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.network.ClientFlightVisualState;
import com.jayptucker.heroesevolved.network.FlightSpeedInputPayload;
import net.neoforged.neoforge.network.PacketDistributor;
import com.jayptucker.heroesevolved.input.ModKeyMappings;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.pyro.PyroFlightService;
import com.jayptucker.heroesevolved.pyro.PyroService;
import com.jayptucker.heroesevolved.pyro.PhoenixService;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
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

/** Uses the real survival client for cruise/hover checks, then photographs actual fire casts. */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class PyroPreview {
    private static boolean started;
    private static int ticks, world;
    private static String pending;
    private static Vec3 cruiseStart, hoverStart, noviceHoverStart, lastTickAt;
    /** How far the client really flew on each tick of the afterburner run, from tick 239 on. */
    private static final java.util.List<Double> flownEachTick = new java.util.ArrayList<>();
    private static Mob spearTarget, meteorTarget, skillTarget;

    private static void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            var p = server.getPlayerList().getPlayer(mc.player.getUUID());
            if (p != null) action.accept(p);
        });
    }

    private static void place(ServerPlayer p, double y, float pitch) {
        PyroFlightService.stop(p, false);
        p.connection.teleport(300.5, y, 0.5, 0, pitch);
        p.setDeltaMovement(Vec3.ZERO);
        p.resetFallDistance();
        PlayerEnergyService.restore(p, 999);
    }

    private static Mob target(ServerPlayer p, double x, double z) {
        var target = EntityType.PILLAGER.create(p.serverLevel());
        target.setNoAi(true);
        target.setPersistenceRequired();
        target.moveTo(x, -60, z, 180, 0);
        p.serverLevel().addFreshEntity(target);
        return target;
    }

    private static void skillScene(ServerPlayer p, double x, float pitch) {
        com.jayptucker.heroesevolved.pyro.PyroPreviewLink.reset(p);
        place(p, -60, pitch);
        p.connection.teleport(x, -60, 0.5, 0, pitch);
        p.setHealth(p.getMaxHealth());
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.pyro")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.guiScale().set(2);
            mc.options.hideGui = false;
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Pyro-" + System.currentTimeMillis(),
                    new LevelSettings("Pyrokinesis preview", GameType.SURVIVAL, false, Difficulty.EASY,
                            true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT)
                            .createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        ++world;
        if (world == 211 && Boolean.getBoolean("heroes.preview.pyro.skillsOnly")) world = 544;
        // A gradual real view turn exercises Flight's bank while the camera remains level.
        if (world >= 252 && world <= 262) mc.player.setYRot(mc.player.getYRot() + 5);
        if (world >= 238 && world <= 252) {
            Vec3 now = mc.player.position();
            if (lastTickAt != null) flownEachTick.add(now.distanceTo(lastTickAt));
            lastTickAt = now;
        }
        switch (world) {
            case 180 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                onServer(mc, p -> {
                    com.jayptucker.heroesevolved.story.bunker.CryoChamberService.release(p);
                    p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                            .assignDormant(ModAbilities.PYROKINESIS_ID).unlock(ModAbilities.PYROKINESIS_ID));
                    p.setData(ModDataAttachments.POWER_INTRO_HISTORY,
                            p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.PYROKINESIS_ID));
                    PlayerProgressionService.setLevel(p, 5);
                    PlayerPowerSyncService.sync(p);
                    p.serverLevel().setDayTime(12000);
                    p.serverLevel().setWeatherParameters(6000, 0, false, false);
                    place(p, -45, 0);
                });
            }
            // Start flight through the same key transition as a real player.
            case 190 -> ModKeyMappings.ABILITY_4.setDown(true);
            case 191 -> ModKeyMappings.ABILITY_4.setDown(false);
            case 210 -> onServer(mc, p -> {
                if (!PyroFlightService.isFlying(p)) throw new AssertionError("X did not start survival flame flight");
                System.out.println("PYRO_CLIENT_TOGGLE PASS");
            });
            case 220 -> {
                mc.options.hideGui = true;
                mc.gui.getChat().clearMessages(true);
                mc.getToasts().clear();
                pending = "pyro-1-hover-jets.png";
            }
            case 225 -> {
                PacketDistributor.sendToServer(new FlightSpeedInputPayload(1));
                PacketDistributor.sendToServer(new FlightSpeedInputPayload(1));
                PacketDistributor.sendToServer(new FlightSpeedInputPayload(1));
            }
            case 230 -> {
                onServer(mc, p -> cruiseStart = p.position());
                mc.options.keyUp.setDown(true);
            }
            case 237 -> pending = "pyro-2-flame-cruise.png";
            case 238 -> mc.options.keySprint.setDown(true);
            case 240 -> {
                mc.player.setXRot(-12);
                mc.options.keyRight.setDown(true);
            }
            case 250 -> {
                if (!ClientFlightVisualState.isFlightActive(mc.player.getId()))
                    throw new AssertionError("Pyro cruise is not using Flight's shared horizontal pose");
                pending = "pyro-2a-afterburner.png";
            }
            case 252 -> {
                // The top speed the client really flies on the afterburner, against what the jets ask for: vanilla's
                // air friction once held it to 86% of that, and cruise to 76% (December 2026). The thrust is still
                // easing up until about tick 251, and a screenshot's stall makes the client catch up on ticks with no
                // new motion from the server (each one 0.91 of the last), so the peak is the speed it reaches.
                double real = flownEachTick.stream().mapToDouble(Double::doubleValue).max().orElse(0);
                String each = flownEachTick.stream().map(d -> String.format(java.util.Locale.ROOT, "%.2f", d))
                        .collect(java.util.stream.Collectors.joining(" "));
                onServer(mc, p -> {
                    double asked = Math.min(5.8, com.jayptucker.heroesevolved.flight.FlightSpeedControl.speed(4,
                            com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.flightCruiseSpeed.get()) * 1.6
                            + .28 + PyroFlightService.momentum(p) * .007);
                    System.out.println("PYRO_CLIENT_REAL_SPEED real=" + real + " asked=" + asked + " each tick: " + each);
                    if (real < .95 * asked)
                        throw new AssertionError("Friction still holds the afterburner back: " + real + " of " + asked);
                });
            }
            case 253 -> onServer(mc, p -> {
                double speed = p.getDeltaMovement().length();
                if (!PyroFlightService.isBoosting(p) || speed <= 3.9)
                    throw new AssertionError("Afterburner did not reach full thrust: " + speed);
                System.out.println("PYRO_CLIENT_AFTERBURNER PASS speed=" + speed);
            });
            case 258 -> {
                pending = "pyro-2b-banked-turn.png";
                mc.options.keySprint.setDown(false);
            }
            case 270 -> {
                mc.options.keyUp.setDown(false);
                mc.options.keyRight.setDown(false);
                onServer(mc, p -> {
                    double moved = p.position().distanceTo(cruiseStart);
                    if (!PyroFlightService.isFlying(p) || moved < 12 || PyroFlightService.speedStep(p) != 4
                            || p.getY() - cruiseStart.y < 1 || PyroFlightService.momentum(p) <= 5)
                        throw new AssertionError("Real client flame cruise failed: moved=" + moved
                                + " speed=" + PyroFlightService.speedStep(p) + " momentum=" + PyroFlightService.momentum(p));
                    System.out.println("PYRO_CLIENT_CRUISE PASS moved=" + moved + " momentum=" + PyroFlightService.momentum(p));
                });
            }
            case 275 -> {
                for (int notch = 0; notch < 4; notch++)
                    PacketDistributor.sendToServer(new FlightSpeedInputPayload(-1));
            }
            case 285 -> onServer(mc, p -> {
                if (PyroFlightService.speedStep(p) != 0 || p.getDeltaMovement().length() > 0.1)
                    throw new AssertionError("Wheel-down did not brake Pyro cruise into a hover");
                System.out.println("PYRO_CLIENT_WHEEL_BRAKE PASS");
            });
            case 290 -> onServer(mc, p -> hoverStart = p.position());
            case 310 -> onServer(mc, p -> {
                double drift = p.position().distanceTo(hoverStart);
                if (!PyroFlightService.isFlying(p) || drift > 1)
                    throw new AssertionError("Real client flame hover failed: drift=" + drift);
                System.out.println("PYRO_CLIENT_HOVER PASS drift=" + drift);
                com.jayptucker.heroesevolved.pyro.PyroPreviewLink.blue(p);
                PyroFlightService.sync(p);
            });
            case 318 -> pending = "pyro-3-blue-hover.png";
            case 320 -> onServer(mc, p -> {
                noviceHoverStart = p.position();
                PlayerProgressionService.setLevel(p, 3);
                PlayerPowerSyncService.sync(p);
            });
            case 330 -> pending = "pyro-3b-unsteady-hover.png";
            case 333 -> onServer(mc, p -> {
                double drift = p.position().distanceTo(noviceHoverStart);
                if (!PyroFlightService.isFlying(p) || drift <= 0.05 || drift >= 2)
                    throw new AssertionError("Novice hover must visibly drift within control: drift=" + drift);
                System.out.println("PYRO_CLIENT_NOVICE_HOVER PASS drift=" + drift);
            });
            case 480 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                onServer(mc, p -> {
                    place(p, -48, 80);
                    // Separate ground keeps Sunfall's lingering fire out of the dive check.
                    p.connection.teleport(600.5, -48, 0.5, 0, 80);
                    com.jayptucker.heroesevolved.pyro.PyroPreviewLink.reset(p);
                    meteorTarget = target(p, 600.5, 3.5);
                });
            }
            case 485 -> mc.options.keyJump.setDown(true);
            case 486 -> mc.options.keyJump.setDown(false);
            case 488 -> mc.options.keyJump.setDown(true);
            case 489 -> mc.options.keyJump.setDown(false);
            case 492 -> onServer(mc, p -> {
                if (!PyroFlightService.isFlying(p)) throw new AssertionError("Double-tap Jump did not ignite Pyro jets");
                System.out.println("PYRO_CLIENT_DOUBLE_TAP PASS");
            });
            case 495 -> {
                mc.options.keyShift.setDown(true);
                ModKeyMappings.ABILITY_4.setDown(true);
            }
            case 496 -> {
                ModKeyMappings.ABILITY_4.setDown(false);
                mc.options.keyShift.setDown(false);
            }
            case 499 -> onServer(mc, p -> {
                if (!PyroFlightService.isDiving(p)) throw new AssertionError("Real Shift + X did not start Meteor Dive");
                System.out.println("PYRO_CLIENT_METEOR_INPUT PASS");
            });
            case 501 -> pending = "pyro-9-meteor-windup.png";
            case 508 -> pending = "pyro-9b-meteor-comet.png";
            case 516 -> pending = "pyro-10-meteor-impact.png";
            case 525 -> onServer(mc, p -> {
                if (PyroFlightService.isFlying(p) || meteorTarget.getHealth() >= meteorTarget.getMaxHealth())
                    throw new AssertionError("Real Meteor Dive did not end with damaging impact: flying="
                            + PyroFlightService.isFlying(p) + " health=" + meteorTarget.getHealth());
                System.out.println("PYRO_CLIENT_METEOR_IMPACT PASS health=" + meteorTarget.getHealth());
            });
            case 545 -> {
                // The pixel-flame particle (Trello #286): what Backdraft's trail and fire-wielding gifted mobs spit.
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                onServer(mc, p -> skillScene(p, 2050.5, 12));
            }
            case 552, 554, 556 -> onServer(mc, p -> {
                Vec3 at = p.position().add(0, 0, 6);
                var level = p.serverLevel();
                com.jayptucker.heroesevolved.effects.AbilityEffects.send(level,
                        com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind.FIRE_RING, at.add(-3, 0, 0), at.add(-3, 1, 0), 1.6);
                com.jayptucker.heroesevolved.effects.AbilityEffects.send(level,
                        com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind.FIRE_STREAM, at.add(-1.2, .5, 1), at.add(1.4, 1.6, 1), 1.2);
                com.jayptucker.heroesevolved.effects.AbilityEffects.send(level,
                        com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind.BLUE_FLAME, at.add(3, .2, 0), at.add(3, .2, 0), 1.6);
            });
            case 558 -> {
                long flames = 0;
                try {
                    // The engine keeps its particles private; dev runs use Mojang's names.
                    var field = net.minecraft.client.particle.ParticleEngine.class.getDeclaredField("particles");
                    field.setAccessible(true);
                    for (var queue : ((java.util.Map<?, ? extends java.util.Collection<?>>) field.get(mc.particleEngine)).values())
                        for (Object particle : queue)
                            if (particle instanceof com.jayptucker.heroesevolved.particles.PyroFlameParticle) flames++;
                } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
                if (flames == 0) throw new AssertionError("Pyro's particle effects must spit pixel flames");
                System.out.println("PYRO_CLIENT_PIXEL_FLAMES PASS " + flames);
                pending = "pyro-24-pixel-flame-particles.png";
            }
            case 1025 -> PreviewQuiet.quit();
            default -> { }
        }
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post event) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            System.out.println("PYRO_CAPTURE " + out);
        } catch (Exception ex) { throw new RuntimeException(ex); }
        pending = null;
    }
}

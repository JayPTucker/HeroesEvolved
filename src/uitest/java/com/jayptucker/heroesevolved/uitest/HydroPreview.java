package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.combat.FightingStyles.Dodge;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.electro.ElectroCombat;
import com.jayptucker.heroesevolved.electro.ElectroMoves;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.hydro.HydroCombat;
import com.jayptucker.heroesevolved.hydro.HydroGeometry;
import com.jayptucker.heroesevolved.hydro.HydroService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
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
import net.neoforged.neoforge.client.event.RenderGuiEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Photographs the fighting styles (flag {@code heroes.preview.fighting}) or Electrokinesis's lightning style (flag {@code heroes.preview.lightning}) in a flat world well away from the spawn
 * bunker, from behind, the front, the side and first person. Shots go to {@code build/<name>-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class HydroPreview {
    private static final List<Mob> ACTORS = new ArrayList<>();
    private static boolean started;
    private static int startup, age;
    private static String capture;
    private static Vec3 anchor = Vec3.ZERO;

    private static boolean lightning() { return Boolean.getBoolean("heroes.preview.lightning"); }
    private static boolean styles() { return Boolean.getBoolean("heroes.preview.fighting"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(id)));
    }

    private static AbilityUseContext context(ServerPlayer p, boolean shift) {
        return new AbilityUseContext(p, ModAbilities.ELECTROKINESIS_ID, 5, shift);
    }

    /**
     * The staging area: a few force-loaded chunks about 150 blocks from the spawn bunker. Every scene stands on one of
     * nine spots inside it (picked from the scene's number), so the ground and the actors are always loaded; hopping
     * hundreds of blocks between scenes left the player over unloaded void.
     */
    private static final int STAGE = 150, SPOT = 12;

    /** The overworld: a new player starts in the Last Day's city, which is another dimension. */
    private static net.minecraft.server.level.ServerLevel world(ServerPlayer player) { return player.getServer().overworld(); }

    private static void stage(ServerPlayer player) {
        var world = world(player);
        for (int cx = (STAGE - 16) >> 4; cx <= (STAGE + 3 * SPOT + 16) >> 4; cx++)
            for (int cz = (STAGE - 16) >> 4; cz <= (STAGE + 3 * SPOT + 16) >> 4; cz++)
                world.setChunkForced(cx, cz, true);
        player.teleportTo(world, STAGE + .5, -60, STAGE + .5, 0, 0);
        System.out.println("HYDRO_PREVIEW staged in " + player.level().dimension().location() + " at " + player.blockPosition()
                + " on " + world.getBlockState(player.blockPosition().below()));
    }

    private static void reset(ServerPlayer player, int scene, float pitch) {
        int slot = (scene / 20) % 9;
        double x = STAGE + (slot % 3) * SPOT + .5, z = STAGE + (slot / 3) * SPOT + .5;
        HydroService.forget(player);
        ElectroMoves.forget(player);
        FightingStyles.forget(player);
        CooldownService.clearAll(player);
        PlayerEnergyService.restore(player, 999);
        ACTORS.forEach(Mob::discard);
        ACTORS.clear();
        world(player).setDayTime(6000);
        player.teleportTo(world(player), x, -60, z, 0, pitch);
        player.setDeltaMovement(Vec3.ZERO);
        player.setHealth(player.getMaxHealth());
        player.removeAllEffects();
        anchor = new Vec3(x, -60, z);
        Minecraft.getInstance().execute(() -> TempestCamera.fix(null, null));
    }

    private static Mob actor(ServerPlayer player, EntityType<? extends Mob> type, double dx, double dz) {
        Mob actor = type.create(player.serverLevel());
        actor.setNoAi(true);
        actor.setPersistenceRequired();
        float yaw = (float) Math.toDegrees(Math.atan2(dx, -dz));
        actor.moveTo(player.getX() + dx, -60, player.getZ() + dz, yaw, 0);
        actor.setYHeadRot(yaw);
        actor.yBodyRot = yaw;
        actor.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
        actor.setHealth(400);
        player.serverLevel().addFreshEntity(actor);
        ACTORS.add(actor);
        return actor;
    }

    private static Mob actor(ServerPlayer player, double dx, double dz) { return actor(player, EntityType.PILLAGER, dx, dz); }

    private static void look(ServerPlayer p) {
        if (!ACTORS.isEmpty()) p.lookAt(EntityAnchorArgument.Anchor.EYES, ACTORS.getFirst().getBoundingBox().getCenter());
    }

    /**
     * A still camera beside the scene, {@code dx, dy, dz} from where the player was put, looking at {@code lx, ly, lz}.
     * Queued behind the scene's reset on the server thread, so it uses the anchor the reset set and reaches the client
     * after the reset's own camera clear, however far the server lags (a fixed delay lost that race early in the run).
     */
    private static void side(double dx, double dy, double dz, double lx, double ly, double lz) {
        Minecraft mc = Minecraft.getInstance();
        mc.getSingleplayerServer().execute(() -> {
            Vec3 at = anchor.add(dx, dy, dz), target = anchor.add(lx, ly, lz);
            mc.execute(() -> TempestCamera.fix(at, target));
        });
    }

    private static void log(String what) {
        // A check line (INPUT ... PASS/FAIL) goes in the result file, so a miss fails the run.
        if (what.contains("PASS") || what.contains("FAIL")) PreviewQuiet.report("HYDRO_PREVIEW " + what);
        else System.out.println("HYDRO_PREVIEW " + what);
    }

    private static void learnAll(ServerPlayer p, ResourceLocation power) {
        Set<String> learned = new HashSet<>();
        for (var node : SkillCatalog.nodes(power.getPath())) learned.add(node.id());
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(power.toString(),
                new SkillTreeData.Build(20, learned, Map.of())));
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!lightning() && !styles()) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.fov().set(78);
            mc.options.renderDistance().set(6);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Styles-" + System.currentTimeMillis(),
                    new LevelSettings("Style Preview", GameType.CREATIVE, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(73L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        // A new player is enrolled in the Last Day (another dimension, behind a black hold): end it and wake them in the
        // bunker, then let them out of their pod, before anything is staged.
        if (age == 104) { server(mc, com.jayptucker.heroesevolved.story.prologue.PrologueService::skip); return; }
        if (age == 110) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
            ResourceLocation power = styles() ? (STYLE_POWERS.length > 0 ? STYLE_POWERS[0] : INPUT_POWERS[0]) : ModAbilities.ELECTROKINESIS_ID;
            server(mc, p -> {
                CryoChamberService.release(p);
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power));
                PlayerProgressionService.setLevel(p, 5);
                learnAll(p, power);
                p.setGameMode(GameType.SURVIVAL);
                stage(p);
            });
            return;
        }
        // Three seconds for the staging area's chunks to load before the first scene; keep any wake-up tint off the shots.
        if (age < 170) return;
        if (age % 20 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();

        if (styles() && !held().isBlank()) heldScript(mc, age - 40);
        else if (styles() && input()) inputScript(mc, age - 40);
        else if (styles()) stylesScript(mc, age - 40);
        else lightningScript(mc, age - 40);
    }

    // ------------------------------------------------------------------
    // The shared-engine fighting styles (flag heroes.preview.fighting)
    // ------------------------------------------------------------------

    /** Every style, or only those named in heroes.preview.fighting.only (comma-separated power paths). */
    private static final ResourceLocation[] STYLE_POWERS = java.util.stream.Stream.of(ModAbilities.SUPERSPEED_ID,
            ModAbilities.PHASING_ID, ModAbilities.CRYOKINESIS_ID, ModAbilities.PHASING_ID, ModAbilities.REGENERATION_ID,
            ModAbilities.INVISIBILITY_ID, ModAbilities.TELEKINESIS_ID)
            .filter(id -> System.getProperty("heroes.preview.fighting.only", "").isBlank()
                    || java.util.List.of(System.getProperty("heroes.preview.fighting.only").split(",")).contains(id.getPath()))
            .toArray(ResourceLocation[]::new);
    /** How long each style's scene runs. */
    private static final int STYLE_SCENE = 130;

    private static com.jayptucker.heroesevolved.combat.ComboStyle style(ServerPlayer p) {
        return (com.jayptucker.heroesevolved.combat.ComboStyle) FightingStyles.of(p);
    }

    /**
     * Every style through the same scene, from the side: lead, rear, finisher; the low move from behind; a side dodge,
     * the back dodge and the counter (a blow taken during a dodge, or for the brawler, during a brace) and its strike.
     */
    // ------------------------------------------------------------------
    // Real input for every style (flag heroes.preview.fighting.input)
    // ------------------------------------------------------------------

    private static ResourceLocation[] INPUT_POWERS = {ModAbilities.PYROKINESIS_ID, ModAbilities.ELECTROKINESIS_ID,
            ModAbilities.HYDROKINESIS_ID, ModAbilities.SUPERSPEED_ID, ModAbilities.PHASING_ID, ModAbilities.CRYOKINESIS_ID,
            ModAbilities.PHASING_ID, ModAbilities.REGENERATION_ID, ModAbilities.INVISIBILITY_ID, ModAbilities.TELEKINESIS_ID,
            ModAbilities.VIBE_ID};
    static {
        String only = System.getProperty("heroes.preview.fighting.only", "");
        if (!only.isBlank()) INPUT_POWERS = java.util.Arrays.stream(INPUT_POWERS)
                .filter(id -> java.util.List.of(only.split(",")).contains(id.getPath())).toArray(ResourceLocation[]::new);
    }
    private static final int INPUT_SCENE = 120;
    private static float inputHealth;
    private static Vec3 inputFrom = Vec3.ZERO;
    private static int inputFailures;

    /** Claire doesn't dodge: a triple-tap is a brace, and she stays where she is. */
    private static boolean braces(ServerPlayer p, ResourceLocation power) {
        return power.equals(ModAbilities.REGENERATION_ID) && com.jayptucker.heroesevolved.combat.StyleMotion.bracing(p);
    }

    private static boolean input() { return Boolean.getBoolean("heroes.preview.fighting.input"); }

    /** Presses the real keys, as a player would: three clicks at a pillager, then a triple-tapped right and back. */
    private static void inputScript(Minecraft mc, int age) {
        if (age < 130) return;
        int scene = (age - 130) / INPUT_SCENE, t = (age - 130) % INPUT_SCENE;
        if (scene >= INPUT_POWERS.length) {
            if (scene == INPUT_POWERS.length && t == 0) {
                log("INPUT_RESULT " + (inputFailures == 0 ? "ALL PASS" : inputFailures + " FAILED"));
                PreviewQuiet.quit();
            }
            return;
        }
        ResourceLocation power = INPUT_POWERS[scene];
        String name = power.getPath();
        var attack = mc.options.keyAttack;
        switch (t) {
            case 0 -> server(mc, p -> {
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power));
                PlayerProgressionService.setLevel(p, 5);
                com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
                reset(p, 200 + scene * 20, 0);
                Mob target = actor(p, 0, 3);
                target.setHealth(target.getMaxHealth());
                look(p);
            });
            case 12 -> server(mc, p -> inputHealth = ACTORS.getFirst().getHealth());
            case 14, 22, 30 -> {
                log(name + " click: crosshair " + (mc.hitResult == null ? "none" : mc.hitResult.getType()));
                net.minecraft.client.KeyMapping.click(attack.getKey());
            }
            case 44 -> server(mc, p -> {
                float health = ACTORS.getFirst().getHealth();
                boolean ok = health < inputHealth;
                if (!ok) inputFailures++;
                log("INPUT " + name + " strikes " + (ok ? "PASS" : "FAIL") + " (" + inputHealth + " -> " + health + ")");
                p.teleportTo(world(p), anchor.x, anchor.y, anchor.z, 0, 0);
                p.setDeltaMovement(Vec3.ZERO);
                ACTORS.forEach(Mob::discard);
                ACTORS.clear();
            });
            case 50 -> server(mc, p -> inputFrom = p.position());
            // Movement (Left Alt) held, then Strafe Right: the dodge (triple taps until December 2026).
            case 51 -> com.jayptucker.heroesevolved.input.ModKeyMappings.MOVEMENT.setDown(true);
            case 52 -> mc.options.keyRight.setDown(true);
            case 54 -> {
                mc.options.keyRight.setDown(false);
                com.jayptucker.heroesevolved.input.ModKeyMappings.MOVEMENT.setDown(false);
            }
            case 64 -> server(mc, p -> {
                double moved = p.position().x - inputFrom.x;
                // Facing south (yaw 0), right is west: x goes down.
                boolean ok = braces(p, power) || moved < -1.5;
                if (!ok) inputFailures++;
                log("INPUT " + name + " dodge right " + (ok ? "PASS" : "FAIL") + " (moved x " + String.format("%.2f", moved) + ")");
                p.teleportTo(world(p), anchor.x, anchor.y, anchor.z, 0, 0);
                p.setDeltaMovement(Vec3.ZERO);
                FightingStyles.forget(p);
                PlayerEnergyService.restore(p, 999);
            });
            case 68 -> server(mc, p -> inputFrom = p.position());
            // Back first this time, then Movement: either order dodges.
            case 70 -> mc.options.keyDown.setDown(true);
            case 71 -> com.jayptucker.heroesevolved.input.ModKeyMappings.MOVEMENT.setDown(true);
            case 73 -> {
                mc.options.keyDown.setDown(false);
                com.jayptucker.heroesevolved.input.ModKeyMappings.MOVEMENT.setDown(false);
            }
            case 86 -> server(mc, p -> {
                double moved = p.position().z - inputFrom.z;
                boolean ok = braces(p, power) || moved < -1.5;
                if (!ok) inputFailures++;
                log("INPUT " + name + " dodge back " + (ok ? "PASS" : "FAIL") + " (moved z " + String.format("%.2f", moved) + ")");
                p.teleportTo(world(p), anchor.x, anchor.y, anchor.z, 0, 0);
                p.setDeltaMovement(Vec3.ZERO);
                FightingStyles.forget(p);
                PlayerEnergyService.restore(p, 999);
            });
            case 90 -> server(mc, p -> inputFrom = p.position());
            // Trello #252: Forward held (as a runner would), then Movement: the lunge. Walking alone covers well under a block.
            case 92 -> mc.options.keyUp.setDown(true);
            case 93 -> com.jayptucker.heroesevolved.input.ModKeyMappings.MOVEMENT.setDown(true);
            case 95 -> {
                mc.options.keyUp.setDown(false);
                com.jayptucker.heroesevolved.input.ModKeyMappings.MOVEMENT.setDown(false);
            }
            case 110 -> server(mc, p -> {
                double moved = p.position().z - inputFrom.z;
                // Facing south (yaw 0), forward is +z.
                boolean ok = moved > 2.5;
                if (!ok) inputFailures++;
                log("INPUT " + name + " lunge forward " + (ok ? "PASS" : "FAIL") + " (moved z " + String.format("%.2f", moved) + ")");
            });
            default -> { }
        }
    }

    // ------------------------------------------------------------------
    // Fists up with something in hand (flag heroes.preview.fighting.held: an item id, e.g. torch)
    // ------------------------------------------------------------------

    private static String held() { return System.getProperty("heroes.preview.fighting.held", ""); }

    private static void check(String what, boolean ok) {
        if (!ok) inputFailures++;
        log("INPUT held " + what + " " + (ok ? "PASS" : "FAIL"));
    }

    /**
     * Real clicks with an item in hand: it is seen before the first strike, gone from the hand through the combo (in
     * third person and first), and back once the fists come down. The first power of -Ponly fights (Pyrokinesis by default).
     */
    private static void heldScript(Minecraft mc, int age) {
        if (age < 130) return;
        int t = age - 130;
        ResourceLocation power = INPUT_POWERS[0];
        var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse(held()));
        var attack = mc.options.keyAttack;
        switch (t) {
            case 0 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                server(mc, p -> {
                    p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
                    p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power));
                    PlayerProgressionService.setLevel(p, 5);
                    com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
                    reset(p, 200, 0);
                    p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(item));
                    actor(p, 0, 3);
                    look(p);
                });
                side(3.2, 1.6, 1.4, 0, 1.2, 1.4);
            }
            case 10 -> server(mc, p -> inputHealth = ACTORS.getFirst().getHealth());
            case 12 -> capture = "held-01-before.png";
            case 16, 24, 32, 52, 60 -> net.minecraft.client.KeyMapping.click(attack.getKey());
            case 18 -> capture = "held-02-strike.png";
            case 20 -> check("fists up on the client", com.jayptucker.heroesevolved.network.ClientFists.up(mc.player.getId()));
            case 29 -> capture = "held-03-between.png";
            case 34 -> capture = "held-04-third.png";
            case 44 -> server(mc, p -> {
                float health = ACTORS.getFirst().getHealth();
                check("strikes with " + held() + " (" + inputHealth + " -> " + health + ")", health < inputHealth);
                check("still holding " + held(), p.getMainHandItem().is(item));
            });
            case 48 -> { mc.options.setCameraType(CameraType.FIRST_PERSON); TempestCamera.fix(null, null); server(mc, HydroPreview::look); }
            case 54 -> capture = "held-05-first-person-strike.png";
            case 66 -> capture = "held-06-first-person-between.png";
            case 110 -> {
                check("fists down after the hold", !com.jayptucker.heroesevolved.network.ClientFists.up(mc.player.getId()));
                capture = "held-07-first-person-after.png";
            }
            case 112 -> { mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); side(3.2, 1.6, 1.4, 0, 1.2, 1.4); }
            case 118 -> capture = "held-08-third-after.png";
            case 124 -> {
                log("INPUT_RESULT " + (inputFailures == 0 ? "ALL PASS" : inputFailures + " FAILED"));
                PreviewQuiet.quit();
            }
            default -> { }
        }
    }

    private static void stylesScript(Minecraft mc, int age) {
        if (age < 130) return;
        int scene = (age - 130) / STYLE_SCENE, t = (age - 130) % STYLE_SCENE;
        if (scene >= STYLE_POWERS.length) {
            if (scene == STYLE_POWERS.length && t == 0) PreviewQuiet.quit();
            return;
        }
        ResourceLocation power = STYLE_POWERS[scene];
        String name = power.getPath();
        switch (t) {
            case 0 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                server(mc, p -> {
                    p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
                    p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power));
                    PlayerProgressionService.setLevel(p, 5);
                    reset(p, 200 + scene * 20, 0);
                    actor(p, 0, 3.6);
                    look(p);
                });
                side(4.5, 1.7, 1.6, 0, 1.2, 1.8);
            }
            case 12 -> server(mc, p -> log(name + " lead " + style(p).strike(p)));
            case 13 -> capture = name + "-01-lead.png";
            case 15 -> capture = name + "-02-lead-late.png";
            case 19 -> server(mc, p -> log(name + " rear " + style(p).strike(p)));
            case 20 -> capture = name + "-03-rear.png";
            case 26 -> server(mc, p -> { look(p); log(name + " finisher " + style(p).next(p) + " " + style(p).strike(p)); });
            case 28 -> capture = name + "-04-finisher.png";
            case 32 -> capture = name + "-05-finisher-late.png";
            // The low move, from behind, with foes all round
            case 45 -> server(mc, p -> { reset(p, 200 + scene * 20, 25); actor(p, 2.4, .5); actor(p, -2.4, 1.2); actor(p, .4, 3); });
            case 50 -> mc.options.keyShift.setDown(true);
            case 56 -> server(mc, p -> log(name + " low " + style(p).next(p) + " " + style(p).strike(p)));
            case 58 -> capture = name + "-06-low.png";
            case 62 -> capture = name + "-07-low-late.png";
            case 66 -> mc.options.keyShift.setDown(false);
            // Dodges, from the side
            case 75 -> { server(mc, p -> { reset(p, 200 + scene * 20, 0); actor(p, 1.5, 5); }); side(-.5, 2.2, 9, 0, 1, 0); }
            case 82 -> server(mc, p -> log(name + " dodge " + style(p).dodge(p, FightingStyles.Dodge.RIGHT)));
            case 84 -> capture = name + "-08-dodge.png";
            case 102 -> server(mc, p -> log(name + " back " + style(p).dodge(p, FightingStyles.Dodge.BACK)));
            case 105 -> capture = name + "-09-back.png";
            case 108 -> capture = name + "-10-back-late.png";
            // The counter and its strike
            case 113 -> server(mc, p -> { reset(p, 200 + scene * 20, 0); actor(p, 0, 3.4); look(p); });
            case 116 -> server(mc, p -> {
                boolean dodged = style(p).dodge(p, FightingStyles.Dodge.LEFT);
                p.invulnerableTime = 0;
                p.hurt(p.damageSources().mobAttack(ACTORS.getFirst()), 4);
                log(name + " counter " + dodged + " loaded " + style(p).loaded(p));
            });
            case 118 -> capture = name + "-11-counter.png";
            case 121 -> server(mc, p -> { look(p); log(name + " loaded strike " + style(p).strike(p)); });
            case 123 -> capture = name + "-12-loaded.png";
            case 126 -> capture = name + "-13-loaded-late.png";
            default -> { }
        }
    }

    /** Uses a learned tree node's action, as the ability wheel would. */
    private static boolean useNode(ServerPlayer p, String id) {
        var node = SkillCatalog.nodes("hydrokinesis").stream().filter(n -> n.id().equals(id)).findFirst().orElseThrow();
        var action = node.action();
        var c = context(p, false);
        return action.canUse(c) && action.activate(c) == com.jayptucker.heroesevolved.ability.AbilityActivationResult.SUCCESS;
    }

    // ------------------------------------------------------------------
    // Electrokinesis's lightning style
    // ------------------------------------------------------------------

    private static void lightningScript(Minecraft mc, int age) {
        switch (age) {
            case 130 -> server(mc, p -> { reset(p, 210, 0); actor(p, 1.5, 6); look(p); });
            case 140 -> server(mc, p -> log("spark " + ElectroCombat.next(p) + " " + ElectroCombat.strike(p)));
            case 141 -> capture = "01-spark-jab.png";
            case 143 -> capture = "02-spark-landing.png";
            case 146 -> server(mc, p -> log("spark " + ElectroCombat.next(p) + " " + ElectroCombat.strike(p)));
            case 147 -> capture = "03-spark-cross.png";
            case 152 -> server(mc, p -> log("clap " + ElectroCombat.next(p) + " " + ElectroCombat.strike(p)));
            case 153 -> capture = "04-clap-meet.png";
            case 156 -> capture = "05-clap-fan.png";
            case 160 -> capture = "06-clap-late.png";
            case 175 -> { server(mc, p -> { reset(p, 230, 0); actor(p, 0, 6); look(p); }); side(5, 1.6, 2.5, 0, 1.2, 2.5); }
            case 185 -> server(mc, ElectroCombat::strike);
            case 186 -> capture = "07-jab-side.png";
            case 191 -> server(mc, ElectroCombat::strike);
            case 192 -> capture = "08-cross-side.png";
            case 197 -> server(mc, ElectroCombat::strike);
            case 199 -> capture = "09-clap-side.png";
            case 215 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
                server(mc, p -> reset(p, 250, 0));
            }
            case 225 -> server(mc, ElectroCombat::strike);
            case 231 -> server(mc, ElectroCombat::strike);
            case 237 -> server(mc, ElectroCombat::strike);
            case 240 -> capture = "10-clap-front.png";
            // Grounding Strike
            case 255 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                server(mc, p -> { reset(p, 270, 25); actor(p, 2.5, .5); actor(p, -2.5, 1.5); actor(p, .5, 3.2); });
            }
            case 260 -> mc.options.keyShift.setDown(true);
            case 267 -> server(mc, p -> log("ground " + ElectroCombat.next(p) + " " + ElectroCombat.strike(p)));
            case 269 -> capture = "11-ground.png";
            case 273 -> capture = "12-ground-late.png";
            case 276 -> side(4, 1.4, 2, 0, .6, 0);
            case 278 -> capture = "13-ground-side.png";
            case 282 -> mc.options.keyShift.setDown(false);
            // Arc Step, behind and in front
            case 300 -> server(mc, p -> reset(p, 300, 0));
            case 308 -> server(mc, p -> log("step " + ElectroCombat.dodge(p, Dodge.LEFT)));
            case 310 -> capture = "14-arc-step.png";
            case 313 -> capture = "15-arc-step-late.png";
            case 320 -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
            case 330 -> server(mc, p -> ElectroCombat.dodge(p, Dodge.RIGHT));
            case 332 -> capture = "16-arc-step-front.png";
            // Flashback
            case 350 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                server(mc, p -> { reset(p, 330, 0); actor(p, .5, 1.6); });
            }
            case 355 -> side(6, 2, 0, 0, 1.2, -1.5);
            case 360 -> server(mc, p -> log("flashback " + ElectroCombat.dodge(p, Dodge.BACK)));
            case 362 -> capture = "17-flashback.png";
            case 368 -> capture = "18-flashback-static.png";
            case 373 -> capture = "19-flashback-burst.png";
            // Ground Out and the chained spark
            case 395 -> server(mc, p -> { reset(p, 360, 0); actor(p, 1, 6); actor(p, 3.5, 7); look(p); });
            case 405 -> server(mc, p -> ElectroCombat.dodge(p, Dodge.LEFT));
            case 406 -> server(mc, p -> {
                p.invulnerableTime = 0;
                LivingEntity attacker = ACTORS.getFirst();
                p.hurt(p.damageSources().mobAttack(attacker), 4);
                log("loaded " + ElectroCombat.isLoaded(p));
            });
            case 408 -> capture = "20-ground-out.png";
            case 414 -> server(mc, HydroPreview::look);
            case 416 -> capture = "21-loaded-fist.png";
            case 418 -> server(mc, p -> log("chain " + ElectroCombat.strike(p)));
            case 420 -> capture = "22-chain-spark.png";
            // First person
            case 440 -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                server(mc, p -> { reset(p, 390, 0); actor(p, 1.5, 7); look(p); });
            }
            case 450 -> server(mc, ElectroCombat::strike);
            case 451 -> capture = "23-jab-first-person.png";
            case 456 -> server(mc, ElectroCombat::strike);
            case 457 -> capture = "24-cross-first-person.png";
            case 462 -> server(mc, ElectroCombat::strike);
            case 464 -> capture = "25-clap-first-person.png";
            case 480 -> server(mc, p -> reset(p, 420, 20));
            case 483 -> mc.options.keyShift.setDown(true);
            case 490 -> server(mc, ElectroCombat::strike);
            case 493 -> capture = "26-ground-first-person.png";
            case 500 -> mc.options.keyShift.setDown(false);
            case 510 -> server(mc, p -> ElectroCombat.dodge(p, Dodge.LEFT));
            case 512 -> capture = "27-arc-step-first-person.png";
            case 530 -> PreviewQuiet.quit();
            default -> { }
        }
    }

    @SubscribeEvent public static void hud(RenderGuiEvent.Pre event) {
        if (age >= 100 && (lightning() || styles())) event.setCanceled(true);
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if (capture == null) return;
        Minecraft mc = Minecraft.getInstance();
        Path path = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Files.createDirectories(path.getParent());
            image.writeToFile(path);
            System.out.println("HYDRO_PREVIEW_CAPTURE " + capture);
        } catch (Exception e) {
            throw new IllegalStateException("Could not capture the style preview", e);
        } finally {
            capture = null;
        }
    }
}

package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.AbilityActivationResult;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.absorption.AbsorbGeometry;
import com.jayptucker.heroesevolved.absorption.AbsorbMotion;
import com.jayptucker.heroesevolved.absorption.AbsorptionService;
import com.jayptucker.heroesevolved.absorption.Heartstrings;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Rarity;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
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

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Power Absorption, staged with real foes in the Overworld at noon and photographed from the side at the ticks its own
 * classes name: the draw and the power arriving, Heart Grip, Unleash, Cast Off, Siphon, Stolen Breath, Nullify, the
 * Signature Heartstrings (with its second press) and the Offense Ultimate Hollow Out. Flag
 * {@code heroes.preview.absorption}; shots in {@code build/absorption-preview/screenshots/}. A comma list in
 * {@code heroes.preview.absorption.only} runs just those scenes.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class AbsorptionPreview {
    private static final String FLAG = "heroes.preview.absorption", POWER = "power_absorption";
    private static boolean started, cleanHud;
    private static int ticks, world, photos, expected;
    /** Shots asked for since the last frame; a slow frame takes all of them, so none is lost. */
    private static final List<String> PENDING = new ArrayList<>();
    private static Mob victim;
    private static long begun;
    private static final double X = 3000.5, Y = -60, Z = .5;
    private static final List<Mob> ACTORS = new ArrayList<>();
    private static final Map<Integer, Runnable> EVENTS = new java.util.HashMap<>();
    private static final int START = 240, SPAN = 140;
    private static final Set<String> NODES = Set.of("power_absorption_0_1", "power_absorption_siphon", "power_absorption_1_1",
            "power_absorption_cast_off", "power_absorption_2_1", "power_absorption_nullify", "power_absorption_heartstrings");

    private AbsorptionPreview() {}

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try {
                ServerPlayer player = server.getPlayerList().getPlayer(mc.player.getUUID());
                if (player != null) action.accept(player);
            } catch (Throwable t) { PreviewQuiet.report("ABSORB_PREVIEW FAIL " + t); }
        });
    }
    private static void check(String name, boolean ok) { PreviewQuiet.report("ABSORB_PREVIEW " + (ok ? "PASS " : "FAIL ") + name); }
    private static void photo(String name) { PENDING.add("absorption-" + name + ".png"); expected++; }
    private static Vec3 at(double dx, double dy, double dz) { return new Vec3(X + dx, Y + dy, Z + dz); }

    private static void place(ServerPlayer p, double dx, double dz) {
        p.teleportTo(p.server.overworld(), X + dx, Y, Z + dz, 0, 0);
        p.setDeltaMovement(Vec3.ZERO);
    }
    private static void aim(ServerPlayer p, Vec3 point) {
        Vec3 d = point.subtract(p.getEyePosition());
        p.teleportTo(p.serverLevel(), p.getX(), p.getY(), p.getZ(), (float) Math.toDegrees(Math.atan2(-d.x, d.z)),
                (float) Math.toDegrees(-Math.atan2(d.y, Math.hypot(d.x, d.z))));
    }
    /** A foe that obeys physics but stands still: AI on, every goal removed, facing the absorber. */
    private static Mob puppet(ServerPlayer p, EntityType<? extends Mob> type, double dx, double dz) {
        Mob mob = type.create(p.serverLevel());
        mob.moveTo(X + dx, Y, Z + dz, 180, 0); mob.setPersistenceRequired();
        mob.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400); mob.setHealth(400);
        p.serverLevel().addFreshEntity(mob);
        mob.goalSelector.removeAllGoals(goal -> true);
        mob.targetSelector.removeAllGoals(goal -> true);
        ACTORS.add(mob);
        return mob;
    }
    /** A foe with a power the absorber can feel, draw or quiet. */
    private static Mob gifted(ServerPlayer p, ResourceLocation power, double dx, double dz) {
        Mob mob = puppet(p, EntityType.PILLAGER, dx, dz);
        GiftedMobs.bestow(mob, power, Rarity.RARE, false, Gift.Origin.GUARDIAN, null, null);
        return mob;
    }
    private static boolean cast(ServerPlayer p, String node) {
        var action = SkillCatalog.find(POWER, node).orElseThrow().action();
        AbilityUseContext c = new AbilityUseContext(p, ModAbilities.ABSORPTION_ID, 5, false);
        return action.canUse(c) && action.activate(c) == AbilityActivationResult.SUCCESS;
    }
    /** The absorber holding {@code power}, taken from a gifted pillager behind them (it stays, emptied). */
    private static boolean holding(ServerPlayer p, ResourceLocation power, double dx) {
        return AbsorptionService.takeAtOnce(p, gifted(p, power, dx, -3));
    }

    static void reset(ServerPlayer p) {
        com.jayptucker.heroesevolved.expansion.Signatures.forget(p);
        AbsorptionService.release(p);
        AbsorptionService.letGo(p, "let_go");
        for (Mob mob : ACTORS) mob.discard();
        ACTORS.clear();
        PlayerEnergyService.restore(p, 999);
        com.jayptucker.heroesevolved.cooldown.CooldownService.clearAll(p);
        p.setHealth(p.getMaxHealth());
    }

    private static void grant(ServerPlayer p) {
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(ModAbilities.ABSORPTION_ID).unlock(ModAbilities.ABSORPTION_ID));
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.ABSORPTION_ID));
        PlayerProgressionService.setLevel(p, 5);
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.ABSORPTION_ID.toString(), new SkillTreeData.Build(15, NODES, Map.of())));
        com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
    }

    /** One staged moment: how it is set up, where the camera stands, when its shots are taken, an optional second press, and checks along the way. */
    private record Scene(String name, Consumer<ServerPlayer> stage, Vec3 eye, Vec3 look, int[] shots, int press, Consumer<ServerPlayer> second,
                         Map<Integer, Consumer<ServerPlayer>> checks) {
        Scene(String name, Consumer<ServerPlayer> stage, Vec3 eye, Vec3 look, int[] shots, int press, Consumer<ServerPlayer> second) {
            this(name, stage, eye, look, shots, press, second, Map.of());
        }
    }

    /** Whether the draw still holds, and if not what would refuse it now. */
    private static void drawing(ServerPlayer p, String when) {
        boolean on = AbsorptionService.drawing(p);
        PreviewQuiet.report("ABSORB_PREVIEW draw age " + when + " = " + (p.serverLevel().getGameTime() - begun));
        check("draw holds " + when + (on ? "" : " (refusal now: " + (victim == null ? "no victim" : AbsorptionService.refusal(p, victim))
                + ", stamina " + PlayerEnergyService.getEnergy(p) + ")"), on);
    }

    private static List<Scene> scenes() {
        List<Scene> s = new ArrayList<>();
        int i = 0;
        // The draw: a thread of the foe's fire from its chest to the heart, then the power arriving.
        final double d0 = 30 * i++;
        s.add(new Scene("draw", p -> {
            place(p, d0, 0);
            victim = gifted(p, ModAbilities.PYROKINESIS_ID, d0, 4);
            aim(p, victim.getBoundingBox().getCenter());
            begun = p.serverLevel().getGameTime();
            check("draw begins", AbsorptionService.begin(p, victim));
        }, at(d0 + 5, 2.2, 1.5), at(d0, 1.3, 2), new int[] {8, 34, AbsorbGeometry.DRAW_TICKS + 3, AbsorbGeometry.DRAW_TICKS + 9}, -1, null,
                Map.of(3, p -> drawing(p, "at 3"), 25, p -> drawing(p, "at 25"), AbsorbGeometry.DRAW_TICKS + 6,
                        p -> check("the fire is taken", ModAbilities.PYROKINESIS_ID.equals(AbsorptionService.held(p))))));
        // Heart Grip: the outline round the far foe's heart, the hand closing, the answer.
        final double d1 = 30 * i++;
        s.add(new Scene("heart-grip", p -> {
            place(p, d1, 0);
            Mob foe = puppet(p, EntityType.VINDICATOR, d1, 9);
            aim(p, foe.getBoundingBox().getCenter());
            check("heart grip", cast(p, "power_absorption_0_1"));
        }, at(d1 + 7, 2.5, 5), at(d1, 1.4, 5.5), new int[] {2, AbsorbGeometry.GRIP_LAND, AbsorbGeometry.GRIP_LAND + 4}, -1, null));
        // Unleash: a held fire thrown and landing as itself.
        final double d2 = 30 * i++;
        s.add(new Scene("unleash", p -> {
            place(p, d2, 0);
            check("unleash holds fire", holding(p, ModAbilities.PYROKINESIS_ID, d2 - 2));
            Mob foe = puppet(p, EntityType.PILLAGER, d2, 10);
            aim(p, foe.getBoundingBox().getCenter());
            check("unleash", cast(p, "power_absorption_1_1"));
        }, at(d2 + 7, 2.4, 5), at(d2, 1.3, 5.5), new int[] {(int) AbsorbMotion.THROWN + 2, (int) AbsorbMotion.THROWN + AbsorbGeometry.unleashArrives(10),
                (int) AbsorbMotion.THROWN + AbsorbGeometry.unleashArrives(10) + 4}, -1, null));
        // Cast Off: the ring filling round the absorber, then everything let go.
        final double d3 = 30 * i++;
        s.add(new Scene("cast-off", p -> {
            place(p, d3, 0);
            check("cast off holds lightning", holding(p, ModAbilities.ELECTROKINESIS_ID, d3 + 3));
            puppet(p, EntityType.PILLAGER, d3 + 3, 2); puppet(p, EntityType.VINDICATOR, d3 - 3, 3); puppet(p, EntityType.HUSK, d3, 4);
            check("cast off", cast(p, "power_absorption_cast_off"));
        }, at(d3 + 9, 4.5, 6), at(d3, .8, 1), new int[] {3, AbsorbGeometry.CAST_OFF_LAND - 1, AbsorbGeometry.CAST_OFF_LAND + 3, AbsorbGeometry.CAST_OFF_LAND + 8}, -1, null));
        // Siphon: beads of life coming home from the nearest foe.
        final double d4 = 30 * i++;
        s.add(new Scene("siphon", p -> {
            place(p, d4, 0);
            puppet(p, EntityType.PILLAGER, d4 + 1, 6); puppet(p, EntityType.HUSK, d4 - 3, 8);
            check("siphon", cast(p, "power_absorption_siphon"));
        }, at(d4 + 6, 2.2, 3), at(d4, 1.3, 3), new int[] {AbsorbGeometry.SIPHON_EVERY + 3, AbsorbGeometry.SIPHON_EVERY + AbsorbGeometry.BEAD_TRAVEL, 3 * AbsorbGeometry.SIPHON_EVERY + 4}, -1, null));
        // Stolen Breath: a breath drawn out of every foe near.
        final double d5 = 30 * i++;
        s.add(new Scene("stolen-breath", p -> {
            place(p, d5, 0);
            puppet(p, EntityType.PILLAGER, d5 + 3, 3); puppet(p, EntityType.VINDICATOR, d5 - 3, 4); puppet(p, EntityType.HUSK, d5 + 1, 6);
            check("stolen breath", cast(p, "power_absorption_2_1"));
        }, at(d5 + 8, 3.5, 6), at(d5, 1.2, 2), new int[] {4, AbsorbGeometry.BREATH_ARRIVE - 3, AbsorbGeometry.BREATH_ARRIVE + 2}, -1, null));
        // Nullify: a palm on a gifted foe's chest, its power closing up.
        final double d6 = 30 * i++;
        s.add(new Scene("nullify", p -> {
            place(p, d6, 0);
            Mob foe = gifted(p, ModAbilities.CRYOKINESIS_ID, d6, 2.5);
            aim(p, foe.getBoundingBox().getCenter());
            check("nullify", cast(p, "power_absorption_nullify"));
        }, at(d6 + 4, 1.9, 1.3), at(d6, 1.3, 1.3), new int[] {2, AbsorbGeometry.NULLIFY_LAND + 1, AbsorbGeometry.NULLIFY_LAND + 10}, -1, null));
        // Heartstrings: strings racing out and hooking, a bead coming home, then all of them torn out on the second press.
        final double d7 = 30 * i++;
        s.add(new Scene("heartstrings", p -> {
            place(p, d7, 0);
            puppet(p, EntityType.PILLAGER, d7 + 2, 6); puppet(p, EntityType.VINDICATOR, d7 - 3, 8); puppet(p, EntityType.HUSK, d7 + 5, 9);
            gifted(p, ModAbilities.ELECTROKINESIS_ID, d7 - 1, 11);
            check("heartstrings", Heartstrings.activate(p, 5));
        }, at(d7 + 11, 4, 2), at(d7, 1.4, 6), new int[] {3, 12, Heartstrings.PULSE + 3, Heartstrings.PULSE + 7, 72, 76}, 70,
                p -> check("heartstrings second press", com.jayptucker.heroesevolved.expansion.Signatures.press(p, Heartstrings.ID))));
        // Hollow Out: the great hand lifts the foe and pulls, then the last tear.
        final double d8 = 30 * i++;
        s.add(new Scene("hollow-out", p -> {
            place(p, d8, 0);
            Mob foe = puppet(p, EntityType.VINDICATOR, d8, 3.5);
            aim(p, foe.getBoundingBox().getCenter());
            check("hollow out", com.jayptucker.heroesevolved.combat.Ultimates.cast(new AbilityUseContext(p, ModAbilities.ABSORPTION_ID, 5, false), "absorb_hollow"));
        }, at(d8 + 6, 2.6, 1), at(d8, 1.8, 2.5), new int[] {10, 45, 85, 112}, -1, null));
        String only = System.getProperty(FLAG + ".only", "");
        if (only.isBlank()) return s;
        Set<String> keep = Set.of(only.split(","));
        return s.stream().filter(sc -> keep.contains(sc.name())).toList();
    }

    private static void schedule(Minecraft mc) {
        List<Scene> list = scenes();
        for (int i = 0; i < list.size(); i++) {
            Scene sc = list.get(i);
            int t0 = START + i * SPAN;
            EVENTS.put(t0 - 6, () -> server(mc, p -> { reset(p); grant(p); }));
            EVENTS.put(t0, () -> {
                cleanHud = true; mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                TempestCamera.fix(sc.eye(), sc.look());
                server(mc, sc.stage());
            });
            int n = 1;
            for (int shot : sc.shots()) {
                String file = String.format("%02d-%s-%d", i + 1, sc.name(), n++);
                EVENTS.merge(t0 + shot, () -> photo(file), (a, b) -> () -> { a.run(); b.run(); });
            }
            if (sc.press() >= 0) EVENTS.merge(t0 + sc.press(), () -> server(mc, sc.second()), (a, b) -> () -> { a.run(); b.run(); });
            for (var e : sc.checks().entrySet())
                EVENTS.merge(t0 + e.getKey(), () -> server(mc, e.getValue()), (a, b) -> () -> { a.run(); b.run(); });
        }
        EVENTS.put(START + list.size() * SPAN, () -> server(mc, AbsorptionPreview::reset));
        EVENTS.put(START + list.size() * SPAN + 10, () -> { TempestCamera.fix(null, null); check("all photographs", photos == expected); PreviewQuiet.quit(); });
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean(FLAG)) return;
        var mc = Minecraft.getInstance();
        if (!started && ++ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true; mc.options.pauseOnLostFocus = false; mc.options.guiScale().set(2); mc.options.fov().set(80);
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Absorption-" + System.currentTimeMillis(),
                    new LevelSettings("Absorption preview", GameType.SURVIVAL, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        mc.getToasts().clear();
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        ++world;
        if (world == 160) {
            schedule(mc);
            server(mc, p -> {
                PrologueService.skip(p); CryoChamberService.release(p);
                for (int cx = 185; cx <= 205; cx++) for (int cz = -2; cz <= 2; cz++) p.server.overworld().setChunkForced(cx, cz, true);
                p.server.overworld().setDayTime(6000);
                p.setInvulnerable(true);
                place(p, 0, 0);
                PreviewQuiet.report("ABSORB_PREVIEW staged in " + p.level().dimension().location() + " on " + p.level().getBlockState(p.blockPosition().below()));
            });
        }
        Runnable scheduled = EVENTS.remove(world);
        if (scheduled != null) scheduled.run();
    }

    @SubscribeEvent public static void hud(net.neoforged.neoforge.client.event.RenderGuiEvent.Pre event) {
        if (cleanHud && Boolean.getBoolean(FLAG)) event.setCanceled(true);
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post event) {
        if (PENDING.isEmpty()) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            for (String name : PENDING) {
                var path = mc.gameDirectory.toPath().resolve("screenshots").resolve(name);
                Files.createDirectories(path.getParent()); image.writeToFile(path); photos++;
                System.out.println("ABSORB_PREVIEW_CAPTURE " + name);
            }
        } catch (Exception ex) { PreviewQuiet.report("ABSORB_PREVIEW FAIL screenshot " + ex); }
        PENDING.clear();
    }
}

package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.aurora.Lodes;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.electro.ElectroPreviewLink;
import com.jayptucker.heroesevolved.pyro.PyroPreviewLink;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.duplication.DuplicationPreviewLink;
import com.jayptucker.heroesevolved.redshift.RedshiftPreviewLink;
import com.jayptucker.heroesevolved.heavyweight.HeavyweightPreviewLink;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Soaring;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.mirage.MiragePreviewLink;
import com.jayptucker.heroesevolved.shade.ShadePreviewLink;
import com.jayptucker.heroesevolved.skills.Loadout;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.sunborn.Daylight;
import com.jayptucker.heroesevolved.vibe.VibePreviewLink;
import com.jayptucker.heroesevolved.time.TimePreviewLink;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.state.BlockState;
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
import com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink;
import com.jayptucker.heroesevolved.overgrowth.OvergrowthPreviewLink;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Photographs the new world's powers, one a run (flag {@code heroes.preview.newpowers}, {@code tools/new-powers-preview.init.gradle}): a
 * list of scenes (the two old powers made again have theirs in {@link RemadeScenes}), each staged afresh in a flat world 150 blocks from the spawn bunker, pressing the real keys on the
 * server and shooting at set ticks after the press. To add a move, add a {@link Scene} to {@link #aurora} or
 * {@link #sunborn}, or whichever is its power's; nothing else changes. A press that is refused fails the run.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class NewPowersPreview {
    private static final boolean ON = Boolean.getBoolean("heroes.preview.newpowers");
    static final int STAGE = 150, SPOT = 14, SETTLE = 14, GAP = 4;
    static final int NOON = 6000, DUSK = 12700, NIGHT = 18000;
    /** -Pnight: every scene in the dark, whatever its own hour. */
    private static final boolean ALL_NIGHT = Boolean.getBoolean("heroes.newpowers.night");

    /** Where the photograph is taken from: at {@code at}, looking at {@code to}, both from the wielder's feet. */
    record Lens(Vec3 at, Vec3 to, boolean follows, CameraType type) {
        static Lens still(double x, double y, double z, double lx, double ly, double lz) { return new Lens(new Vec3(x, y, z), new Vec3(lx, ly, lz), false, CameraType.THIRD_PERSON_BACK); }
        static Lens along(double x, double y, double z, double lx, double ly, double lz) { return new Lens(new Vec3(x, y, z), new Vec3(lx, ly, lz), true, CameraType.THIRD_PERSON_BACK); }
    }
    static final Lens SIDE = Lens.still(-7, 2.4, 3.4, 0, 1.1, 3.4), WIDE = Lens.still(-13, 5, 5, 0, 2, 6), FAR = Lens.still(-20, 9, 4, 0, 4, 7),
            FRONT = Lens.still(-4.2, 2.1, 5.2, 0, 1.1, .8), CLOSE = Lens.still(-2.6, 1.7, 2.6, 0, 1.15, 0),
            BACK = new Lens(null, null, false, CameraType.THIRD_PERSON_BACK), FIRST = new Lens(null, null, false, CameraType.FIRST_PERSON);

    static final class Scene {
        final String name; final Lens lens;
        int time = ALL_NIGHT ? NIGHT : NOON, level = 12;
        String[] nodes = {};
        boolean hud;
        ResourceLocation power = NewPowers.REDSHIFT;
        Scene as(ResourceLocation power) { this.power = power; return this; }
        Consumer<ServerPlayer> build = p -> {};
        final TreeMap<Integer, Consumer<ServerPlayer>> acts = new TreeMap<>();
        final List<Integer> shots = new ArrayList<>();
        int forwardFrom = Integer.MAX_VALUE, forwardTo = -1, jumps = -1;
        boolean sprints;
        Scene(String name, Lens lens) { this.name = name; this.lens = lens; }
        Scene time(int t) { if (!ALL_NIGHT) time = t; return this; }
        Scene hud() { hud = true; return this; }
        Scene with(int level, String... nodes) { this.level = level; this.nodes = nodes; return this; }
        Scene set(Consumer<ServerPlayer> b) { build = build.andThen(b); return this; }
        Scene at(int tick, Consumer<ServerPlayer> act) { acts.merge(tick, act, Consumer::andThen); return this; }
        Scene tap(String move) { return at(0, p -> { press(p, name, move); release(p, move); }); }
        Scene tap(int tick, String move) { return at(tick, p -> { press(p, name, move); release(p, move); }); }
        Scene hold(String move, int until) { return at(0, p -> press(p, name, move)).at(until, p -> release(p, move)); }
        Scene walk(int from, int to) { forwardFrom = from; forwardTo = to; return this; }
        Scene run(int from, int to) { sprints = true; return walk(from, to); }
        Scene each(int from, int to, Consumer<ServerPlayer> act) { for (int i = from; i <= to; i++) at(i, act); return this; }
        /** The jump key itself: a push up from the server is never a jump to it, since it moves them off the ground first. */
        Scene jump(int tick) { jumps = tick; return this; }
        Scene shoot(int... ticks) { for (int t : ticks) shots.add(t); return this; }
        int length() { return Math.max(shots.isEmpty() ? 0 : shots.getLast(), acts.isEmpty() ? 0 : acts.lastKey()) + GAP; }
    }

    static final List<Entity> ACTORS = new ArrayList<>();
    private static final boolean FLASHES = Boolean.getBoolean("heroes.newpowers.flashes");
    static final List<BlockPos> BLOCKS = new ArrayList<>();
    private static List<Scene> scenes;
    private static boolean started;
    private static int startup, age, index = -1, clock, waited;
    private static String capture;
    static Vec3 anchor = Vec3.ZERO;

    /**
     * Worldwalking is photographed where it is used: over the new world, on a wide lawn high above it, with a real old
     * Overworld behind every seam. The others stand on a flat Overworld.
     */
    private static boolean across() { return power().equals(NewPowers.WORLDWALKING); }
    private static int floor() { return across() ? 220 : -60; }
    private static ServerLevel world(ServerPlayer p) { return across() ? com.jayptucker.heroesevolved.newworld.NewWorld.world(p.getServer()) : p.getServer().overworld(); }

    /** What the newest five do to each other ({@code -Ppower=together}): each scene says whose hands it is in, and brings the others. */
    private static final boolean TOGETHER = "together".equals(System.getProperty("heroes.newpowers.power", ""));
    private static ResourceLocation power() {
        if (TOGETHER) return scenes == null || index < 0 || index >= scenes.size() ? NewPowers.REDSHIFT : scenes.get(index).power;
        return ResourceLocation.fromNamespaceAndPath("heroesevolved", System.getProperty("heroes.newpowers.power", "aurora"));
    }

    // ------------------------------------------------------------------ the scenes

    private static List<Scene> aurora() {
        String pull = "aurora_pull", ribbons = "aurora_ribbons", volley = "aurora_volley", repulse = "aurora_repulse", field = "aurora_field";
        List<Scene> s = new ArrayList<>();
        s.add(new Scene("a01-orbit-noon", CLOSE).shoot(10));
        s.add(new Scene("a02-orbit-night", CLOSE).time(NIGHT).with(30).shoot(10));
        s.add(new Scene("a03-orbit-hud", BACK).time(DUSK).hud().set(p -> foe(p, 1, 6, true)).shoot(10));
        for (boolean night : new boolean[]{false, true}) s.add(new Scene(night ? "a05-awakens-night" : "a04-awakens", Lens.still(-3.4, 1.9, 5.2, 0, 1.5, 0)).time(night ? NIGHT : NOON).set(p -> { foe(p, 3.4, 1.5, false); foe(p, 2, -4.5, true); }).at(0, NewPowersPreview::awakens)
                .shoot(4, 10, 16, 22, 27, 30, 32, 34, 37, 41, 46, 52, 60, 68));
        s.add(new Scene("b01-pull", SIDE).set(p -> foe(p, 0, 7, true)).tap(pull).shoot(3, 7, 10, 12, 15, 20));
        s.add(new Scene("b02-reel", SIDE).time(DUSK).set(p -> foe(p, 0, 7, true)).hold(pull, 26).shoot(8, 14, 22, 28, 31));
        s.add(new Scene("b03-lodestar", WIDE).with(12, "aurora_lodestar").set(p -> { foe(p, -2, 9, true); foe(p, 2, 10, true); }).hold(pull, 40).shoot(12, 28, 38));
        s.add(new Scene("b04-mass-driver", WIDE).with(12, "aurora_mass_driver").set(p -> { foe(p, 0, 8, true); foe(p, 0, 14, true); }).hold(pull, 36).shoot(10, 26, 35, 38, 41));
        s.add(new Scene("b05-pull-first", FIRST).hud().set(p -> foe(p, 0, 7, true)).tap(pull).shoot(3, 8, 12, 16));
        s.add(new Scene("c01-ribbons-tap", SIDE).set(p -> foe(p, 0, 6, false)).tap(ribbons).shoot(2, 5, 8, 14));
        s.add(new Scene("c02-ribbons-hold", SIDE).time(DUSK).set(p -> foe(p, 0, 6, false)).hold(ribbons, 40).shoot(10, 18, 28, 38, 43));
        s.add(new Scene("c03-lash", SIDE).with(12, "aurora_lash").set(p -> foe(p, 0, 5, false)).tap(ribbons).tap(14, ribbons).tap(28, ribbons).shoot(3, 7, 17, 21, 31, 35));
        s.add(new Scene("c04-web", WIDE).with(12, "aurora_web").set(p -> { foe(p, -2, 9, false); foe(p, 1.5, 8, false); foe(p, 0, 11, false); }).tap(ribbons).shoot(4, 8, 14));
        s.add(new Scene("c05-ribbons-first", FIRST).hud().set(p -> foe(p, 0, 6, false)).tap(ribbons).shoot(3, 7, 12));
        s.add(new Scene("d01-volley", SIDE).set(p -> foe(p, 0, 8, false)).tap(volley).shoot(3, 5, 8, 12, 18));
        s.add(new Scene("d02-volley-held", CLOSE).time(DUSK).set(p -> foe(p, .5, 1.8, false)).hold(volley, 30).shoot(12, 22, 28));
        s.add(new Scene("d03-sawring", FRONT).with(16, "aurora_sawring").set(p -> foe(p, .5, 2.4, false)).hold(volley, 30).shoot(14, 26));
        s.add(new Scene("d04-flechettes", SIDE).with(16, "aurora_flechettes").set(p -> foe(p, 0, 8, false)).tap(volley).shoot(5, 7, 10));
        s.add(new Scene("d05-volley-first", FIRST).hud().set(p -> foe(p, 0, 8, false)).tap(volley).shoot(3, 6, 10));
        s.add(new Scene("e01-repulse", WIDE).set(p -> { foe(p, 0, 3, true); foe(p, -3, 1, true); foe(p, 3, 2, false); }).tap(repulse).shoot(3, 5, 8, 12));
        s.add(new Scene("e02-repulse-full", WIDE).time(DUSK).set(p -> { foe(p, 0, 5, true); foe(p, -4, 3, true); }).hold(repulse, 38).shoot(16, 34, 42, 46));
        s.add(new Scene("e03-shockfront", WIDE).with(25, "aurora_shockfront").set(p -> { foe(p, 0, 4, true); foe(p, 1.5, 5, false); }).tap(repulse).shoot(5, 8, 12));
        s.add(new Scene("e04-recoil", WIDE).with(25, "aurora_recoil").set(p -> foe(p, 0, 3, true)).tap(repulse).shoot(5, 9, 14));
        s.add(new Scene("e05-repulse-first", FIRST).hud().set(p -> foe(p, 0, 4, true)).tap(repulse).shoot(3, 6, 10));
        s.add(new Scene("f01-field-front", FRONT).set(p -> foe(p, 0, 11, false)).tap(field).at(4, p -> arrow(p, 0, 9)).shoot(3, 7, 10, 14));
        s.add(new Scene("f02-dome", WIDE).set(p -> foe(p, 3, 10, false)).hold(field, 40).at(16, p -> arrow(p, .4, 9)).at(20, p -> arrow(p, -1, 9)).shoot(10, 15, 22, 27, 38));
        s.add(new Scene("f03-dome-night", WIDE).time(NIGHT).with(30).hold(field, 40).shoot(18, 34));
        s.add(new Scene("f04-haven", WIDE).time(DUSK).with(30, "aurora_haven").hold(field, 40).shoot(30));
        s.add(new Scene("f05-dome-first", FIRST).hud().set(p -> foe(p, 0, 9, false)).hold(field, 30).shoot(6, 20));
        s.add(new Scene("g01-storm", FRONT).set(p -> charge(p)).at(0, p -> both(p, pull, repulse)).shoot(2, 6, 9, 16, 40));
        s.add(new Scene("g02-storm-back", BACK).time(DUSK).hud().set(p -> { charge(p); foe(p, 0, 7, true); }).at(0, p -> both(p, pull, repulse)).tap(30, volley).shoot(20, 35, 40));
        s.add(new Scene("g03-storm-ends", FRONT).set(p -> charge(p)).at(0, p -> both(p, pull, repulse)).at(40, p -> { CooldownService.clearAll(p); both(p, pull, repulse); }).shoot(43, 48, 60));
        s.add(new Scene("h01-surf", Lens.along(-5, 2, 2.5, 0, 1, .5)).at(0, Soaring::toggle).walk(4, 44).shoot(4, 12, 24, 40));
        s.add(new Scene("h02-surf-back", BACK).time(DUSK).hud().at(0, Soaring::toggle).walk(4, 40).shoot(24, 38));
        s.add(new Scene("h03-surf-air", Lens.along(-6, 1, 3, 0, 1, 0)).with(25).at(0, Soaring::toggle).at(4, p -> Casts.launch(p, new Vec3(0, .9, .3))).walk(4, 44).shoot(20, 40));
        s.add(new Scene("h05-surf-fight", Lens.along(-5, 2, 2.5, 0, 1, .5)).at(0, Soaring::toggle).walk(4, 60).tap(24, volley).shoot(22, 27, 31, 48));
        s.add(new Scene("h06-surf-front", Lens.along(2, 1.4, 5.5, 0, 1, 0)).at(0, Soaring::toggle).walk(4, 44).shoot(30));
        s.add(new Scene("h04-solar-wind", Lens.along(-9, 3, 4, 0, 1, -2)).with(30, "aurora_solar_wind").tap("aurora_solar_wind").walk(2, 40).shoot(12, 24, 38));
        s.add(new Scene("i01-rail", WIDE).with(12, "aurora_rail_line").set(p -> { block(p, 0, 2, 16, net.minecraft.world.level.block.Blocks.IRON_BLOCK.defaultBlockState()); foe(p, 0, 8, true); look(p, 0, 2.5, 16); }).tap("aurora_rail_line").shoot(4, 7, 11, 16));
        s.add(new Scene("i02-anvil", WIDE).with(12, "aurora_anvil_call").set(p -> { foe(p, 0, 9, true); foe(p, 1.6, 10, false); look(p, 0, 0, 9); }).tap("aurora_anvil_call").shoot(6, 14, 21, 25, 28, 32));
        s.add(new Scene("i03-curtain", Lens.still(-9, 5, -3, 0, 2, 9)).with(12, "aurora_curtain").set(p -> look(p, 0, 0, 9)).tap("aurora_curtain").at(24, p -> foe(p, 0, 10, true)).shoot(6, 14, 30));
        s.add(new Scene("i04-curtain-night", BACK).time(NIGHT).with(30, "aurora_curtain").set(p -> look(p, 0, 0, 10)).tap("aurora_curtain").shoot(30));
        s.add(new Scene("i05-hang", SIDE).with(12, "aurora_hang").set(p -> Captives.hold(p, foe(p, 0, 6, false), Captives.How.ROOTED, 60)).hold("aurora_hang", 50).shoot(12, 30, 46));
        s.add(new Scene("i06-scrapstorm", FAR).with(12, "aurora_scrapstorm").set(p -> { foe(p, 0, 9, true); foe(p, 3, 8, true); foe(p, -2, 11, false); look(p, 0, 0, 9); }).tap("aurora_scrapstorm").shoot(14, 30, 70, 112, 122, 138));
        s.add(new Scene("i07-anchor", SIDE).with(12, "aurora_anchor_friend").set(p -> { wolf(p, 0, 4); look(p, 0, .5, 4); }).tap("aurora_anchor_friend").shoot(6, 20));
        s.add(new Scene("i08-lift", WIDE).with(12, "aurora_lift").set(p -> wolf(p, 1.5, 2)).tap("aurora_lift").shoot(6, 20));
        s.add(new Scene("i09-lens", SIDE).with(16, "aurora_field_lens").set(p -> foe(p, 2, 9, false)).tap("aurora_field_lens").tap(20, volley).shoot(8, 16, 25, 28));
        s.add(new Scene("i10-mail", CLOSE).with(16, "aurora_lodestone_mail").tap("aurora_lodestone_mail").shoot(8, 20, 34, 60));
        s.add(new Scene("i11-flux-tap", WIDE).with(22, "aurora_flux_tap").set(p -> { foe(p, 0, 6, true); foe(p, 3, 8, true); foe(p, -3, 8, true); }).tap("aurora_flux_tap").shoot(4, 9, 12, 16));
        s.add(new Scene("i12-pole-shift", FAR).with(26, "aurora_pole_shift").set(p -> { foe(p, 0, 6, true); foe(p, 4, 8, true); foe(p, -4, 5, false); }).tap("aurora_pole_shift").shoot(10, 19, 36, 70, 108, 112, 118));
        s.add(new Scene("j01-iron-tide", FAR).with(20).set(p -> { foe(p, 0, 6, true); foe(p, 2, 9, false); foe(p, -2, 12, true); }).at(0, p -> ultimate(p, "aurora_iron_tide")).shoot(10, 28, 44, 60, 73, 78));
        s.add(new Scene("j05-iron-tide-front", Lens.still(-10, 4, 23, 1, 2, 7)).time(DUSK).with(20).set(p -> { foe(p, 0, 9, true); foe(p, 3, 11, false); foe(p, -3, 13, true); }).at(0, p -> ultimate(p, "aurora_iron_tide")).shoot(28, 44, 52, 60, 70));
        s.add(new Scene("j02-magnetosphere", FAR).with(20).set(p -> foe(p, 0, 9, true)).at(0, p -> ultimate(p, "aurora_magnetosphere")).at(30, p -> arrow(p, 0, 9)).shoot(10, 34, 42));
        s.add(new Scene("j03-northern-lights", Lens.still(-4, 1.5, -14, 0, 14, 10)).time(NIGHT).with(20).at(0, p -> ultimate(p, "aurora_northern_lights")).shoot(20, 60));
        s.add(new Scene("j04-northern-lights-noon", Lens.still(-4, 1.5, -14, 0, 12, 10)).with(20).at(0, p -> ultimate(p, "aurora_northern_lights")).shoot(60));
        s.add(new Scene("r01-tow", WIDE).with(20).set(p -> { com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink.friend(p, anchor.add(-2.4, 0, .5), anchor.add(.5, 1.5, 12)); look(p, .5, 1.5, 12); }).tap(20, pull).shoot(16, 24, 30, 33, 36, 42, 50));
        s.add(new Scene("k01-style", SIDE).set(p -> foe(p, 0, 2.6, true)).at(0, NewPowersPreview::strike).at(9, NewPowersPreview::strike).at(18, NewPowersPreview::strike).at(27, NewPowersPreview::strike).at(36, NewPowersPreview::strike).shoot(2, 11, 20, 29, 38));
        s.add(new Scene("k02-dodge", SIDE).set(p -> foe(p, 0, 3, true)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.BACK)).shoot(2, 5, 9));
        return s;
    }

    private static void piece(ServerPlayer p, com.jayptucker.heroesevolved.styles.Piece piece, Vec3 from, Vec3 to, float scale, net.minecraft.world.entity.Entity bound, int seed) {
        com.jayptucker.heroesevolved.network.SetPiecePayload.sendSeeded(p.serverLevel(), piece, from, to, scale, bound, 0, seed);
    }

    /** The power wakes for the first time, whatever this player has seen before. */
    static void awakens(ServerPlayer p) {
        ResourceLocation power = power();
        com.jayptucker.heroesevolved.intro.PowerIntroService.forget(p);
        var seen = new java.util.HashSet<>(p.getData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY).seen());
        seen.remove(power);
        p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY, new com.jayptucker.heroesevolved.intro.PowerIntroHistory(seen));
        com.jayptucker.heroesevolved.intro.PowerIntroService.acquired(p, power);
    }

    private static List<Scene> sunborn() {
        String shot = "sunborn_sunshot", glass = "sunborn_burning_glass", flash = "sunborn_flash", spot = "sunborn_sunspot", prism = "sunborn_prism";
        List<Scene> s = new ArrayList<>();
        s.add(new Scene("a01-veins-noon", CLOSE).shoot(10));
        s.add(new Scene("a02-veins-night", CLOSE).time(NIGHT).with(30).shoot(10));
        s.add(new Scene("a03-veins-hud", BACK).time(DUSK).hud().set(p -> foe(p, 1, 6, false)).shoot(10));
        for (boolean night : new boolean[]{false, true}) s.add(new Scene(night ? "a05-awakens-night" : "a04-awakens", Lens.still(-3.4, 1.9, 5.2, 0, 1.5, 0)).time(night ? NIGHT : NOON).set(p -> { foe(p, 1.5, 5, false); foe(p, -3, 3.5, false); }).at(0, NewPowersPreview::awakens)
                .shoot(4, 10, 16, 22, 27, 30, 32, 34, 37, 41, 46, 52, 60, 68));
        s.add(new Scene("b01-shot", SIDE).set(p -> foe(p, 0, 8, false)).tap(shot).shoot(1, 3, 4, 6, 9));
        s.add(new Scene("b02-heavy", SIDE).set(p -> foe(p, 0, 8, false)).hold(shot, 27).shoot(10, 25, 29, 31, 34));
        s.add(new Scene("b03-six-gun", SIDE).time(DUSK).with(12, "sunborn_six_gun").set(p -> foe(p, 0, 8, false)).hold(shot, 45).shoot(9, 11, 17, 22, 26, 29, 38));
        s.add(new Scene("b04-long-gun", WIDE).with(12, "sunborn_long_gun").set(p -> { foe(p, 0, 7, false); foe(p, 0, 12, false); }).hold(shot, 27).shoot(20, 29, 31, 33));
        s.add(new Scene("b05-shot-first", FIRST).hud().set(p -> foe(p, 0, 8, false)).tap(shot).shoot(1, 3, 5, 9));
        s.add(new Scene("b06-air-hang", SIDE).set(p -> foe(p, 0, 7, false)).at(-4, p -> Casts.launch(p, new Vec3(0, .75, 0))).tap(shot).shoot(2, 6, 10));
        s.add(new Scene("b07-halo", SIDE).with(12, "sunborn_halo_rounds").set(p -> foe(p, 0, 6, false)).tap(shot).at(12, p -> { CooldownService.clearAll(p); press(p, "halo", shot); release(p, shot); }).at(24, p -> { CooldownService.clearAll(p); press(p, "halo", shot); release(p, shot); }).shoot(8, 20, 27, 29, 32));
        // In your own eyes: the shot gathered, let go and kicked, by day and by night, then the hammer fanned and the beam held.
        for (boolean night : new boolean[]{false, true}) {
            s.add(new Scene(night ? "b09-heavy-first-night" : "b08-heavy-first", FIRST).hud().time(night ? NIGHT : NOON).set(p -> foe(p, 0, 9, false)).hold(shot, 27).shoot(6, 25, 28, 29, 31, 34));
            s.add(new Scene(night ? "c07-beam-first-night" : "c06-beam-first-day", FIRST).hud().time(night ? NIGHT : NOON).set(p -> foe(p, 0, 9, false)).hold(glass, 30).shoot(6, 20));
        }
        s.add(new Scene("b10-six-gun-first", FIRST).hud().with(12, "sunborn_six_gun").set(p -> foe(p, 0, 9, false)).hold(shot, 45).shoot(11, 17, 22, 38));
        s.add(new Scene("b11-long-gun-first", FIRST).hud().with(12, "sunborn_long_gun").set(p -> foe(p, 0, 12, false)).hold(shot, 27).shoot(20, 29, 31));
        s.add(new Scene("c08-scythe-first", FIRST).hud().with(12, "sunborn_scythe").set(p -> foe(p, 0, 5, false)).hold(glass, 30).shoot(8, 12, 20, 26));
        s.add(new Scene("c01-beam", SIDE).set(p -> foe(p, 0, 7, false)).hold(glass, 40).shoot(3, 6, 14, 30, 42));
        s.add(new Scene("c02-beam-night", WIDE).time(NIGHT).set(p -> foe(p, 0, 9, false)).hold(glass, 40).shoot(20, 36));
        s.add(new Scene("c03-scythe", WIDE).with(12, "sunborn_scythe").set(p -> { foe(p, 0, 5, false); foe(p, 2.5, 5, false); foe(p, -2.5, 5, false); }).hold(glass, 30).shoot(8, 14, 20, 26));
        s.add(new Scene("c04-cutting-focus", SIDE).with(12, "sunborn_cutting_focus").set(p -> foe(p, 0, 7, false)).hold(glass, 40).shoot(12, 34));
        s.add(new Scene("c05-beam-first", FIRST).hud().set(p -> foe(p, 0, 7, false)).hold(glass, 30).shoot(4, 14, 26));
        s.add(new Scene("d01-flash", FRONT).set(p -> foe(p, 0, 5, false)).tap(flash).shoot(2, 4, 5, 7, 12));
        s.add(new Scene("d02-flash-held", SIDE).time(DUSK).set(p -> { foe(p, 0, 5, false); foe(p, 2, 6, false); }).hold(flash, 32).shoot(14, 30, 34, 38));
        s.add(new Scene("d03-daybreak", WIDE).time(NIGHT).with(16, "sunborn_daybreak").set(p -> foe(p, 0, 4, false)).tap(flash).shoot(8, 30));
        s.add(new Scene("d04-flash-first", FIRST).hud().set(p -> foe(p, 0, 5, false)).tap(flash).shoot(3, 5, 8));
        s.add(new Scene("e01-sunspot", WIDE).set(p -> { foe(p, 0, 8, false); foe(p, 1.2, 9, false); look(p, 0, 0, 8); }).tap(spot).shoot(5, 12, 18, 19, 21, 25, 32));
        s.add(new Scene("e02-solar-lance", FAR).with(16, "sunborn_solar_lance").set(p -> { foe(p, 0, 9, false); look(p, 0, 0, 9); }).tap(spot).shoot(16, 30, 32, 38));
        s.add(new Scene("e03-sun-trail", WIDE).with(16, "sunborn_sun_trail").set(p -> { foe(p, 0, 8, false); look(p, 0, 1, 8); }).tap(spot).shoot(21, 40));
        s.add(new Scene("e04-sunspot-first", FIRST).hud().set(p -> { foe(p, 0, 8, false); look(p, 0, 0, 8); }).tap(spot).shoot(6, 16, 20, 24));
        s.add(new Scene("f01-prism", WIDE).set(p -> { foe(p, 0, 9, false); foe(p, 3, 9, false); foe(p, -3, 9, false); }).tap(prism).tap(16, shot).shoot(3, 8, 18, 19, 20, 22));
        s.add(new Scene("f02-prism-beam", WIDE).time(DUSK).set(p -> { foe(p, 0, 9, false); foe(p, 3, 9, false); foe(p, -3, 9, false); }).tap(prism).at(12, p -> press(p, "prism-beam", glass)).at(36, p -> release(p, glass)).shoot(24, 34));
        s.add(new Scene("f03-spectrum", WIDE).with(25, "sunborn_spectrum").set(p -> { foe(p, 0, 9, false); foe(p, 3, 9, false); foe(p, -3, 9, false); }).tap(prism).tap(16, shot).shoot(18, 20));
        s.add(new Scene("f04-prism-first", FIRST).hud().set(p -> foe(p, 0, 9, false)).tap(prism).shoot(4, 12));
        s.add(new Scene("g01-zenith", FRONT).set(p -> charge(p)).at(0, p -> both(p, shot, flash)).shoot(2, 6, 10, 20, 40));
        s.add(new Scene("g02-zenith-back", BACK).time(DUSK).hud().set(p -> { charge(p); foe(p, 0, 7, false); }).at(0, p -> both(p, shot, flash)).at(20, p -> press(p, "zenith-beam", glass)).at(44, p -> release(p, glass)).shoot(14, 34, 42));
        s.add(new Scene("g03-sunspent", FRONT).set(p -> charge(p)).at(0, p -> both(p, shot, flash)).at(40, p -> { CooldownService.clearAll(p); both(p, shot, flash); }).shoot(43, 60));
        s.add(new Scene("h01-flight-hover", Lens.along(-3.6, .8, 3.2, 0, 1, 0)).at(0, Soaring::toggle).shoot(3, 12, 30));
        s.add(new Scene("h02-flight", Lens.along(-6, 1.4, 3, 0, 1, -1.5)).at(0, Soaring::toggle).walk(10, 70).shoot(20, 34, 60));
        s.add(new Scene("h03-flight-back", BACK).hud().at(0, Soaring::toggle).walk(10, 60).shoot(24, 50));
        s.add(new Scene("h04-flight-night", Lens.along(-7, 1.6, 2, 0, 1, -2.5)).time(NIGHT).with(30).at(0, Soaring::toggle).at(12, p -> { for (int i = 0; i < 6; i++) Soaring.changeSpeed(p, 1); }).walk(10, 60).shoot(30, 55));
        s.add(new Scene("h05-flight-front", Lens.along(1.5, .8, 6, 0, 1, 0)).time(DUSK).with(20).at(0, Soaring::toggle).walk(10, 50).shoot(40));
        s.add(new Scene("h06-sun-walk", Lens.along(-10, 2, 5, 0, 1, -3)).with(30, "sunborn_sun_walk").at(0, Soaring::toggle).walk(8, 50).tap(20, "sunborn_sun_walk").shoot(24, 34, 48));
        s.add(new Scene("h07-flight-first", FIRST).hud().at(0, Soaring::toggle).walk(10, 40).shoot(30));
        s.add(new Scene("i01-light-step", WIDE).with(12, "sunborn_light_step").set(p -> foe(p, 0, 5, false)).tap("sunborn_light_step").shoot(1, 3, 6, 10));
        s.add(new Scene("i02-sun-dogs", FRONT).with(16, "sunborn_sun_dogs").set(p -> foe(p, 0, 9, false)).tap("sunborn_sun_dogs").tap(20, shot).shoot(8, 18, 22, 24));
        s.add(new Scene("i03-lamp", WIDE).time(NIGHT).with(12, "sunborn_sun_lamp").tap("sunborn_sun_lamp").shoot(6, 30));
        s.add(new Scene("i04-searing-point", SIDE).with(12, "sunborn_searing_point").set(p -> foe(p, 0, 7, false)).tap("sunborn_searing_point").shoot(8, 30, 48, 52, 55));
        s.add(new Scene("i05-shield", FRONT).with(12, "sunborn_sun_shield").set(p -> foe(p, 0, 11, false)).tap("sunborn_sun_shield").at(12, p -> arrow(p, 0, 9)).shoot(8, 18, 20));
        s.add(new Scene("i06-second-dawn", FAR).with(12, "sunborn_second_dawn").set(p -> { foe(p, 0, 9, false); foe(p, 1, 13, false); }).hold("sunborn_second_dawn", 60).shoot(12, 40, 58, 64, 70, 80));
        s.add(new Scene("i07-dawn", FAR).time(NIGHT).with(16, "sunborn_dawn").tap("sunborn_dawn").shoot(10, 40));
        s.add(new Scene("i08-prominence", FAR).with(22, "sunborn_prominence").set(p -> { foe(p, 0, 12, false); foe(p, 4, 14, false); foe(p, -3, 15, false); }).tap("sunborn_prominence").shoot(4, 10, 18, 26, 36));
        s.add(new Scene("i09-sunburst", BACK).with(26, "sunborn_sunburst").set(p -> { foe(p, 0, 9, false); foe(p, 4, 11, false); foe(p, -4, 10, false); }).tap("sunborn_sunburst").shoot(12, 30, 42, 46, 56));
        s.add(new Scene("i10-sunburst-side", FAR).with(26, "sunborn_sunburst").set(p -> { foe(p, 0, 9, false); foe(p, 4, 11, false); foe(p, -4, 10, false); }).tap("sunborn_sunburst").shoot(30, 42, 46));
        s.add(new Scene("j01-sunspear", FAR).with(20).set(p -> { foe(p, 0, 7, false); foe(p, 2, 11, false); }).at(0, p -> ultimate(p, "sunborn_sunspear")).shoot(12, 34, 42, 54, 80));
        s.add(new Scene("j02-aureole", FAR).with(20).set(p -> foe(p, 0, 8, false)).at(0, p -> ultimate(p, "sunborn_aureole")).shoot(10, 40));
        s.add(new Scene("j03-long-day", FAR).time(NIGHT).with(20).at(0, p -> ultimate(p, "sunborn_long_day")).shoot(20, 60));
        s.add(new Scene("j04-long-day-below", Lens.still(-16, 1.2, -14, 6, 15, 10)).time(NIGHT).with(20).at(0, p -> ultimate(p, "sunborn_long_day")).shoot(20, 60));
        // The ones no single key press shows from outside: light shared with a friend, a pool to stand in, the undead searing.
        s.add(new Scene("i11-shared", SIDE).time(DUSK).set(p -> { foe(p, 0, 6, false); foe(p, 3, 4, false); }).at(0, p -> {
            var foes = p.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(9));
            if (foes.size() < 2) return;
            var to = foes.get(0); var other = foes.get(1);
            piece(p, com.jayptucker.heroesevolved.styles.Piece.SUN_SHARE, p.getEyePosition(), to.getEyePosition(), 1, to, 14);
            piece(p, com.jayptucker.heroesevolved.styles.Piece.SUN_POOL, other.position(), other.position().add(0, 1, 0), 3, null, 80);
            piece(p, com.jayptucker.heroesevolved.styles.Piece.SUN_SEARED, other.getEyePosition(), other.getEyePosition().add(0, 1, 0), 1, other, 0);
        }).shoot(6, 12, 18, 26));
        s.add(new Scene("r01-through-seams", WIDE).with(20).set(p -> { foe(p, 4, 8, false); foe(p, -4, 9, false); foe(p, 0, 11, false); com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink.friend(p, anchor.add(-2.4, 0, .5), anchor.add(0, 1.5, 4), anchor.add(3.4, 1.6, 5), anchor.add(-3.4, 1.6, 6), anchor.add(.6, 2.8, 8)); look(p, 0, 1.5, 4); })
                .at(20, p -> press(p, "seam-beam", glass)).at(56, p -> release(p, glass)).at(70, p -> { CooldownService.clearAll(p); press(p, "seam-shot", shot); release(p, shot); }).shoot(16, 34, 44, 54, 71, 73, 75));
        s.add(new Scene("k01-style", SIDE).set(p -> foe(p, 0, 6, false)).at(0, NewPowersPreview::strike).at(9, NewPowersPreview::strike).at(18, NewPowersPreview::strike).at(27, NewPowersPreview::strike).at(36, NewPowersPreview::strike).shoot(1, 3, 11, 20, 29, 38));
        s.add(new Scene("k02-dodge", SIDE).set(p -> foe(p, 0, 4, false)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.LEFT)).shoot(2, 5, 9));
        // The glow round them while they use their light: at each growth, by day, by night, before a pale wall and in their own view.
        Lens round = Lens.still(-2.6, 1.7, 2.8, 0, 1.05, 0);
        s.add(new Scene("l01-glow-1", round).with(1).set(p -> foe(p, 0, 8, false)).tap(shot).shoot(-1, 2, 4, 7, 12, 18, 26));
        s.add(new Scene("l02-glow-10", round).with(10).set(p -> foe(p, 0, 8, false)).hold(glass, 40).shoot(-1, 4, 10, 24, 38, 46, 58));
        s.add(new Scene("l03-glow-20-dusk", round).with(20).time(DUSK).set(p -> foe(p, 0, 8, false)).hold(shot, 40).shoot(-1, 6, 24, 38, 44, 50, 54));
        s.add(new Scene("l04-glow-30-night", round).with(30).time(NIGHT).set(p -> foe(p, 0, 8, false)).hold(glass, 40).shoot(-1, 6, 24, 38, 46, 58));
        s.add(new Scene("l05-glow-wall", round).with(10).set(p -> { for (int x = -3; x <= 5; x++) for (int y = 0; y < 5; y++) block(p, x, y, -3, net.minecraft.world.level.block.Blocks.WHITE_CONCRETE.defaultBlockState()); foe(p, 0, 8, false); }).hold(shot, 40).shoot(-1, 10, 24, 38, 44));
        s.add(new Scene("l06-glow-first", FIRST).hud().with(20).set(p -> foe(p, 0, 8, false)).hold(shot, 40).shoot(-1, 6, 24, 38, 44));
        s.add(new Scene("l07-glow-back-night", BACK).time(NIGHT).with(10).set(p -> foe(p, 0, 8, false)).hold(glass, 40).shoot(6, 24, 38, 50));
        return s;
    }

    private static List<Scene> worldwalking() {
        String cut = "worldwalking_drawing_cut", step = "worldwalking_step_aside", sheathe = "worldwalking_sheathe", exile = "worldwalking_exile", ground = "worldwalking_borrowed_ground";
        Lens seam = Lens.still(-3.4, 1.8, -1.2, .1, 1.25, 1.9), blade = Lens.still(-1.7, 1.5, 1.9, -.1, 1.05, .1), right = Lens.still(-3, 1.6, 2.2, 0, 1, .4);
        List<Scene> s = new ArrayList<>();
        s.add(new Scene("a01-rest-noon", CLOSE).shoot(-10, 2, 10, 24, 40));
        s.add(new Scene("a02-rest-night", CLOSE).time(NIGHT).with(30).shoot(10));
        s.add(new Scene("a03-rest-hud", BACK).time(DUSK).hud().set(p -> foe(p, 1, 6, false)).shoot(10));
        s.add(new Scene("a04-blade", blade).tap(cut).at(30, p -> {}).shoot(20, 30, 36));
        s.add(new Scene("a05-blade-right", right).time(DUSK).tap(cut).shoot(20, 34));
        s.add(new Scene("b01-cut", SIDE).set(p -> foe(p, 0, 2.6, false)).tap(cut).shoot(0, 1, 2, 3, 4, 6, 9, 14, 30));
        s.add(new Scene("b02-cut-three", FRONT).time(DUSK).set(p -> foe(p, 0, 2.6, false)).tap(cut).at(12, p -> again(p, cut)).at(24, p -> again(p, cut)).shoot(1, 2, 3, 5, 13, 14, 15, 17, 25, 26, 27, 29, 40));
        s.add(new Scene("b03-seam", seam).tap(cut).shoot(5, 8, 20, 40));
        s.add(new Scene("b04-seam-night", seam).time(NIGHT).tap(cut).shoot(20, 40));
        s.add(new Scene("b05-cut-first", FIRST).hud().set(p -> foe(p, 0, 2.6, false)).tap(cut).at(12, p -> again(p, cut)).at(24, p -> again(p, cut)).shoot(1, 2, 3, 5, 9, 13, 14, 15, 18, 25, 26, 27, 30, 45));
        s.add(new Scene("b06-throw", Lens.still(-8, 2.6, 5.5, 0, 1.2, 5.5)).set(p -> { foe(p, 0, 11, false); look(p, 0, 1.2, 11); }).hold(cut, 10).shoot(8, 10, 12, 15, 20, 30));
        s.add(new Scene("b07-pit", Lens.still(-3.4, 2.6, -.4, 0, .5, 3.6)).set(p -> look(p, 0, 0, 4)).at(-1, p -> p.setShiftKeyDown(true)).tap(cut).at(3, p -> p.setShiftKeyDown(false)).shoot(3, 6, 10, 20, 40));
        s.add(new Scene("b08-dash", Lens.still(-7, 2.4, 3.5, 0, 1, 3.5)).set(p -> { foe(p, 0, 3, false); foe(p, .4, 5, false); }).at(0, p -> p.setSprinting(true)).tap(cut).shoot(1, 3, 5, 8, 14, 24));
        s.add(new Scene("b09-under", WIDE).set(p -> { throwAt(p, cut, 5, 2.6, 8); }).at(-1, p -> {}).at(18, p -> { look(p, 5, 2.6, 8); Casts.launch(p, new Vec3(0, .8, 0)); }).at(23, p -> again(p, cut)).shoot(23, 25, 27, 30, 33, 38));
        // Step Aside, and the walk
        s.add(new Scene("c01-step", SIDE).set(p -> foe(p, 0, 3, false)).tap(step).shoot(1, 3, 4, 5, 6, 8, 10, 13));
        s.add(new Scene("c02-step-first", FIRST).hud().set(p -> foe(p, 0, 3, false)).tap(step).shoot(1, 3, 5, 7, 9, 12));
        s.add(new Scene("c03-step-seam", Lens.still(-7, 3, 4, .5, 1.2, 4)).set(p -> hang(p, 1, 1.4, 8)).at(-3, p -> look(p, 1, 1.4, 8)).tap(step).shoot(2, 4, 5, 6, 8, 11));
        s.add(new Scene("c04-behind", SIDE).set(p -> foe(p, 0, 5, false)).at(-1, p -> p.setShiftKeyDown(true)).tap(step).at(3, p -> p.setShiftKeyDown(false)).shoot(2, 4, 6, 9, 13));
        s.add(new Scene("c05-stream", SIDE).at(0, p -> p.setSprinting(true)).tap(step).shoot(2, 4, 5, 7, 10));
        s.add(new Scene("c06-walk-first", FIRST).hud().set(p -> foe(p, 2, 6, false)).hold(step, 60).walk(12, 50).shoot(6, 9, 12, 15, 18, 24, 40, 56, 63, 67, 70, 76));
        s.add(new Scene("c07-walk", new Lens(null, null, false, CameraType.THIRD_PERSON_FRONT)).time(NIGHT).hold(step, 40).walk(12, 36).shoot(9, 12, 15, 20, 30, 42, 46, 50));
        s.add(new Scene("c08-walk-back", BACK).set(p -> hang(p, 2, 1.4, 7)).hold(step, 50).walk(12, 46).shoot(12, 18, 24, 40, 54));
        // Sheathe
        s.add(new Scene("d01-sheathe", Lens.still(-8, 3, 4.5, 0, 1.2, 4.5)).set(p -> { foe(p, 0, 4, false); hang(p, .8, 1.4, 7); hang(p, -1, 1.5, 9); hang(p, 0, 1.3, 4.3); look(p, 0, 1.4, 6); }).tap(sheathe).shoot(1, 3, 4, 5, 6, 7, 9, 12, 16));
        s.add(new Scene("d02-sheathe-held", SIDE).time(DUSK).set(p -> { foe(p, 0, 5, false); hang(p, 2, 1.4, 7); hang(p, -2, 1.5, 8); hang(p, 0, 1.3, 8); look(p, 0, 1.2, 5); }).hold(sheathe, 30).shoot(8, 12, 17, 26, 31, 33, 35, 38, 42));
        s.add(new Scene("d03-sheathe-first", FIRST).hud().set(p -> { foe(p, 0, 5, false); hang(p, 1.2, 1.4, 6); hang(p, -1.4, 1.5, 6); look(p, 0, 1.4, 5); }).tap(sheathe).shoot(2, 4, 6, 8, 11));
        s.add(new Scene("d04-ring", FRONT).set(p -> foe(p, 1, 1.6, false)).tap(sheathe).shoot(3, 5, 7, 9, 12));
        s.add(new Scene("d05-leap", SIDE).at(-3, p -> Casts.launch(p, new Vec3(0, .5, 0))).tap(sheathe).shoot(1, 3, 4, 6, 9, 13));
        s.add(new Scene("d06-ahead", WIDE).set(p -> foe(p, 0, 6, false)).at(0, p -> p.setSprinting(true)).tap(sheathe).shoot(2, 4, 6, 9, 12, 15));
        // Exile
        s.add(new Scene("e01-exile", SIDE).set(p -> foe(p, 0, 2.4, false)).tap(exile).shoot(1, 3, 4, 6, 8, 12, 20, 36));
        s.add(new Scene("e02-exile-out", Lens.still(-8, 3, 4, 0, 1.4, 4)).set(p -> { foe(p, 0, 2.4, false); hang(p, .5, 3.2, 8); }).tap(exile).at(29, p -> look(p, .5, 3.2, 8)).tap(32, exile).shoot(5, 24, 32, 34, 36, 38, 41, 46));
        s.add(new Scene("e03-exile-first", FIRST).hud().set(p -> foe(p, 0, 2.4, false)).tap(exile).shoot(2, 4, 6, 9, 14, 26, 40));
        s.add(new Scene("e04-exile-held", CLOSE).set(p -> foe(p, 0, 2.4, false)).hold(exile, 50).shoot(14, 30, 46, 52, 56));
        s.add(new Scene("e05-catch", SIDE).set(p -> { foe(p, 0, 11, false); hang(p, 2.4, 1.6, 6); look(p, 0, 1.4, 9); }).at(-1, p -> p.setShiftKeyDown(true)).tap(exile).at(2, p -> p.setShiftKeyDown(false)).at(0, p -> arrow(p, 0, 8)).shoot(2, 5, 7, 9, 12));
        s.add(new Scene("e06-carry", WIDE).set(p -> { foe(p, 0, 3, false); foe(p, .4, 5, false); }).at(0, p -> p.setSprinting(true)).tap(exile).shoot(2, 5, 8, 12, 18));
        // Borrowed Ground
        Lens land = Lens.still(-7.5, 3.4, 1.2, 0, 1, 5), over = Lens.still(-10, 5, 1, 0, 1.6, 7);
        s.add(new Scene("f01-wall", land).set(p -> look(p, 0, .6, 6)).tap(ground).shoot(2, 4, 6, 8, 11, 16, 30));
        s.add(new Scene("f02-bridge", over).set(p -> look(p, 0, 1.6, 12)).hold(ground, 30).shoot(10, 16, 24, 34, 44));
        s.add(new Scene("f07-bridge-up", over).time(DUSK).set(p -> look(p, 0, 5.5, 10)).hold(ground, 34).shoot(12, 20, 28, 40));
        s.add(new Scene("f03-boulder", over).set(p -> { foe(p, 0, 11, false); look(p, 0, 1.2, 11); }).at(-1, p -> p.setShiftKeyDown(true)).tap(ground).at(2, p -> p.setShiftKeyDown(false)).shoot(3, 6, 9, 12, 14, 16, 18, 22));
        s.add(new Scene("f04-ramp", land).at(0, p -> p.setSprinting(true)).tap(ground).walk(0, 24).shoot(3, 6, 10, 16, 22));
        s.add(new Scene("f05-platform", Lens.still(-7, 4.6, 3.4, 0, 3, 1.4)).at(-5, p -> Casts.launch(p, new Vec3(0, .8, 0))).tap(ground).shoot(2, 5, 8, 14));
        s.add(new Scene("f06-wall-first", FIRST).hud().set(p -> look(p, 0, .6, 5)).tap(ground).shoot(3, 6, 9, 14));
        // The burden, and breaking on purpose
        s.add(new Scene("g01-beat", Lens.still(-8, 4, -2, 0, 1, 2.4)).set(p -> { foe(p, 0, 4, false); foe(p, -3, 2, false); foe(p, 3, 5, false); WorldwalkingPreviewLink.beat(p, 24); }).at(6, p -> arrow(p, .6, 9)).shoot(6, 14, 20, 24, 26, 29, 33, 36, 40));
        s.add(new Scene("g02-beat-night", SIDE).time(NIGHT).with(30).set(p -> { foe(p, 0, 3, false); WorldwalkingPreviewLink.beat(p, 24); }).shoot(8, 20, 27, 32));
        s.add(new Scene("g03-beat-first", FIRST).hud().set(p -> { foe(p, 0, 4, false); WorldwalkingPreviewLink.beat(p, 24); }).shoot(8, 20, 26, 31, 36));
        s.add(new Scene("g04-shatterpoint", FRONT).at(-1, p -> charge(p)).at(0, p -> both(p, cut, step)).shoot(2, 4, 7, 12, 24, 44));
        s.add(new Scene("g05-shatterpoint-back", BACK).time(DUSK).hud().set(p -> foe(p, 0, 3, false)).at(-1, p -> charge(p)).at(0, p -> both(p, cut, step)).at(16, p -> again(p, cut)).at(26, p -> again(p, cut)).shoot(3, 8, 14, 20, 30, 44));
        s.add(new Scene("g06-broken", FRONT).at(-1, p -> charge(p)).tap(cut).shoot(1, 3, 6, 10, 20, 60));
        // The broken blade on its hilt, and Hiro's beside it to compare the hold and the edge
        s.add(new Scene("h01-out", Lens.still(-2.6, 1.7, 2.9, 0, 1.15, .2)).with(22).set(p -> hilt(p, false)).at(0, WorldwalkingPreviewLink::use).shoot(-2, 3, 6, 8, 10, 12, 14, 16, 18, 20, 21, 22, 23, 25, 29, 36));
        s.add(new Scene("h02-out-first", FIRST).hud().with(22).set(p -> hilt(p, false)).at(0, WorldwalkingPreviewLink::use).shoot(-2, 3, 6, 9, 12, 15, 18, 20, 22, 25, 30, 40));
        s.add(new Scene("h03-back", FRONT).with(22).set(p -> hilt(p, true)).at(0, WorldwalkingPreviewLink::use).shoot(-1, 2, 4, 7, 10, 13, 16, 18, 21, 26));
        s.add(new Scene("h04-heavy", SIDE).with(22).set(p -> { hilt(p, true); foe(p, 0, 3, false); foe(p, .3, 6, false); }).tap(cut).shoot(2, 4, 5, 6, 7, 8, 10, 13, 24));
        s.add(new Scene("h05-heavy-first", FIRST).hud().with(22).set(p -> { hilt(p, true); foe(p, 0, 4, false); }).tap(cut).shoot(2, 5, 6, 7, 8, 10, 14, 24));
        s.add(new Scene("h06-rend", WIDE).with(22).set(p -> { hilt(p, true); foe(p, 0, 4, false); foe(p, -4, 0, false); foe(p, 3, -3, false); foe(p, 5, 3, false); hang(p, 2, 1.4, 5); hang(p, -2, 1.5, 6); }).tap(sheathe).shoot(2, 4, 5, 6, 7, 8, 9, 11, 14, 18));
        s.add(new Scene("h07-rend-first", FIRST).hud().with(22).set(p -> { hilt(p, true); foe(p, 0, 4, false); }).tap(sheathe).shoot(2, 4, 6, 8, 10, 13, 17));
        s.add(new Scene("h08-guard", Lens.still(-3.6, 1.9, 3.2, 0, 1.2, .8)).with(22).set(p -> { hilt(p, true); foe(p, 1, 9, false); }).hold(exile, 40).at(12, p -> arrow(p, 0, 7)).shoot(2, 4, 9, 15, 17, 19, 21, 38, 43));
        s.add(new Scene("h09-guard-first", FIRST).hud().with(22).set(p -> { hilt(p, true); foe(p, 1, 9, false); }).hold(exile, 40).at(12, p -> arrow(p, 0, 7)).shoot(3, 9, 16, 18, 20, 38));
        s.add(new Scene("h10-plant", FRONT).with(22).set(p -> hilt(p, true)).tap(ground).shoot(3, 6, 8, 9, 10, 12, 16, 24, 50));
        s.add(new Scene("h11-plant-night", WIDE).time(NIGHT).with(30).set(p -> { hilt(p, true); WorldwalkingPreviewLink.mark(p, anchor.add(0, 0, 9)); }).shoot(20, 40));
        s.add(new Scene("h12-choose", FIRST).hud().with(22).set(p -> { hilt(p, true); WorldwalkingPreviewLink.places(p); WorldwalkingPreviewLink.last(p, 0); }).hold(step, 36).walk(70, 110).shoot(4, 8, 14, 30, 38, 44, 48, 50, 52, 56, 66, 80, 86, 92, 98, 106));
        s.add(new Scene("h13-door", Lens.still(-5, 2.4, -1.5, 0, 1.5, 2)).with(22).set(p -> { hilt(p, true); WorldwalkingPreviewLink.places(p); WorldwalkingPreviewLink.last(p, 1); }).hold(step, 20).shoot(6, 14, 22, 26, 30, 32, 33, 34, 36, 40, 50, 70));
        s.add(new Scene("h14-door-nether", Lens.still(-3, 1.9, -3.5, .2, 1.5, 2)).time(NIGHT).with(30).set(p -> { hilt(p, true); WorldwalkingPreviewLink.places(p); WorldwalkingPreviewLink.last(p, -1); }).hold(step, 12).shoot(8, 26, 34, 50, 70));
        s.add(new Scene("h15-hilt-style", SIDE).with(22).set(p -> { hilt(p, true); foe(p, 0, 3.4, false); }).at(0, NewPowersPreview::strike).at(9, NewPowersPreview::strike).at(18, NewPowersPreview::strike).at(27, NewPowersPreview::strike).shoot(-2, 1, 2, 4, 10, 11, 13, 19, 20, 22, 28, 30, 40));
        s.add(new Scene("h16-hilt-rest", blade).with(22).set(p -> hilt(p, true)).shoot(-4, 10));
        s.add(new Scene("h21-hilt-rest-30", blade).with(30).set(p -> hilt(p, true)).shoot(10));
        s.add(new Scene("h22-hilt-rest-night", blade).time(NIGHT).with(30).set(p -> hilt(p, true)).shoot(10));
        s.add(new Scene("h17-katana-rest", blade).with(22).set(WorldwalkingPreviewLink::katana).shoot(-4, 10));
        s.add(new Scene("h18-hilt-rest-first", FIRST).hud().with(30).set(p -> hilt(p, true)).shoot(-4, 10));
        s.add(new Scene("h19-katana-rest-first", FIRST).hud().with(22).set(WorldwalkingPreviewLink::katana).shoot(-4, 10));
        s.add(new Scene("h20-hilt", CLOSE).with(22).set(p -> hilt(p, false)).shoot(-4, 10));
        // The two signatures
        Consumer<ServerPlayer> crowd = p -> { foe(p, 0, 9, false); foe(p, 1.6, 10.5, false); foe(p, -1.8, 9.8, false); foe(p, .6, 7.6, false); look(p, 0, 1, 9); };
        s.add(new Scene("m01-cage", Lens.still(-9.5, 5.2, 1.5, 0, 1.1, 8.6)).with(12).set(crowd).at(0, p -> WorldwalkingPreviewLink.cage(p)).shoot(4, 8, 11, 14, 18, 22, 28, 32, 34, 35, 37, 40, 46));
        s.add(new Scene("m02-cage-night", Lens.still(-12, 7, -1, 0, .8, 8.8)).time(NIGHT).with(30).set(crowd).at(0, p -> WorldwalkingPreviewLink.cage(p)).shoot(10, 16, 24, 33, 35, 38));
        s.add(new Scene("m03-cage-first", FIRST).hud().with(12).set(crowd).at(0, p -> WorldwalkingPreviewLink.cage(p)).shoot(3, 8, 14, 22, 30, 34, 36, 42));
        Consumer<ServerPlayer> behind = p -> { hang(p, 1.7, 1.5, 5); hang(p, -2.2, 1.5, 6.4); foe(p, .4, 7.4, false); foe(p, -.6, 4.2, false); look(p, 0, 1.4, 6); };
        s.add(new Scene("m04-old-self", BACK).with(26).set(behind).at(0, p -> WorldwalkingPreviewLink.self(p, "pyrokinesis")).shoot(3, 8, 14, 18, 20, 22, 24, 27, 33, 38, 41, 60, 120, 180, 190, 198));
        s.add(new Scene("m05-old-self-first", FIRST).hud().with(26).set(behind).at(0, p -> WorldwalkingPreviewLink.self(p, "pyrokinesis")).shoot(4, 14, 18, 20, 22, 24, 28, 38, 41, 184, 192));
        s.add(new Scene("m06-old-self-night", FIRST).time(NIGHT).with(26).set(behind).at(0, p -> WorldwalkingPreviewLink.self(p, "electrokinesis")).shoot(14, 20, 22, 24, 38));
        s.add(new Scene("m07-old-self-ice", FIRST).with(26).set(behind).at(0, p -> WorldwalkingPreviewLink.self(p, "cryokinesis")).shoot(20, 21, 22, 24, 27));
        s.add(new Scene("m08-old-self-rings", FIRST).with(26).set(behind).at(0, p -> WorldwalkingPreviewLink.self(p, "phasing")).shoot(20, 21, 22, 24, 27));
        s.add(new Scene("m09-old-self-grip", FIRST).with(26).set(behind).at(0, p -> WorldwalkingPreviewLink.self(p, "telekinesis")).shoot(20, 22, 24, 27, 30));
        s.add(new Scene("m10-old-self-none", FIRST).with(26).set(behind).at(0, p -> WorldwalkingPreviewLink.self(p, null)).shoot(20, 21, 22, 24, 27));
        // The Supers, as their caster sees them and from outside
        s.add(new Scene("n01-doors", BACK).with(20).set(p -> foe(p, 0, 7, false)).at(0, p -> ultimate(p, "worldwalking_thousand_doors")).shoot(6, 12, 17, 18, 20, 22, 26, 30, 38, 46, 54, 60, 66, 70, 74, 76, 77, 79, 84));
        s.add(new Scene("n02-doors-side", Lens.still(-7.5, 3, 5.6, 0, 1.2, 7)).with(20).set(p -> foe(p, 0, 7, false)).at(0, p -> ultimate(p, "worldwalking_thousand_doors")).shoot(12, 18, 19, 22, 30, 42, 76, 78, 82));
        s.add(new Scene("n03-doors-night", BACK).time(NIGHT).with(30).set(p -> foe(p, 0, 7, true)).at(0, p -> ultimate(p, "worldwalking_thousand_doors")).shoot(14, 22, 34, 76, 78));
        s.add(new Scene("n04-other-side", Lens.still(-10, 6, -5, 0, 1, 0)).with(20).set(p -> foe(p, 3, 9, false)).at(0, p -> ultimate(p, "worldwalking_other_side")).at(40, p -> arrow(p, 0, 11)).at(70, p -> WorldwalkingPreviewLink.blow(p, ACTORS.getFirst())).shoot(8, 14, 20, 38, 44, 46, 48, 52, 70, 72, 75, 110, 160, 163, 168));
        s.add(new Scene("n05-other-side-first", FIRST).hud().time(NIGHT).with(20).set(p -> foe(p, 0, 9, false)).at(0, p -> ultimate(p, "worldwalking_other_side")).at(60, p -> arrow(p, 0, 11)).shoot(46, 62, 64, 66, 70, 100));
        s.add(new Scene("n06-crossroads", Lens.still(-7, 3, -4, 0, 1.8, 2.4)).with(20).set(p -> { WorldwalkingPreviewLink.places(p); WorldwalkingPreviewLink.last(p, 0); }).at(0, p -> ultimate(p, "worldwalking_crossroads")).shoot(20, 44, 48, 52, 54, 55, 58, 66, 90, 140));
        s.add(new Scene("n07-crossroads-first", FIRST).hud().time(NIGHT).with(20).set(p -> { WorldwalkingPreviewLink.places(p); WorldwalkingPreviewLink.last(p, 1); }).at(0, p -> ultimate(p, "worldwalking_crossroads")).shoot(10, 30, 44, 54, 58, 80, 120));
        // What isn't bought, only found
        s.add(new Scene("g07-broken-hud", FIRST).hud().at(-1, p -> charge(p)).tap(cut).shoot(2, 8, 30, 90, 200));
        s.add(new Scene("p01-pocket", FRONT).with(12, "worldwalking_pocket").tap("worldwalking_pocket").shoot(4, 8));
        s.add(new Scene("p02-pocket-first", FIRST).hud().with(12, "worldwalking_pocket").tap("worldwalking_pocket").shoot(4, 24).at(28, p -> p.closeContainer()));
        s.add(new Scene("o01-stayed", Lens.still(-.6, 1.8, -.1, .02, 1.42, 4)).set(p -> { hang(p, 0, 1.4, 4); look(p, 0, 1.4, 4); }).at(0, p -> WorldwalkingPreviewLink.stayed(p, anchor.add(.6, 0, 9))).at(40, p -> WorldwalkingPreviewLink.stroll(-.3, -.2)).at(44, p -> WorldwalkingPreviewLink.stroll(-.3, -.2)).at(48, p -> WorldwalkingPreviewLink.stroll(-.3, -.2)).shoot(6, 16, 30, 44, 52, 70));
        s.add(new Scene("o02-stayed-first", FIRST).hud().time(NIGHT).set(p -> { hang(p, 0, 1.5, 3.4); look(p, 0, 1.5, 3.4); }).at(0, p -> WorldwalkingPreviewLink.stayed(p, anchor.add(0, 0, 7))).shoot(16, 30, 60));
        // How it wakes, last of all: the heart stops
        Consumer<ServerPlayer> dying = p -> { foe(p, 1.4, 3, false); foe(p, -3.4, 2.4, false); foe(p, .6, -3, false); WorldwalkingPreviewLink.asleep(p); };
        s.add(new Scene("w00-stir", CLOSE).set(p -> WorldwalkingPreviewLink.asleep(p)).at(0, WorldwalkingPreviewLink::stir).shoot(1, 3, 5, 8, 11));
        s.add(new Scene("w01-wake", BACK).set(dying).at(-1, p -> arrow(p, -.8, 9)).at(0, WorldwalkingPreviewLink::heartStops).at(50, WorldwalkingPreviewLink::home)
                .shoot(2, 5, 10, 14, 18, 26, 34, 42, 50, 54, 57, 59, 61, 63, 66, 69, 72, 78, 84, 90, 95, 98, 100, 101, 102, 103, 104, 105, 107, 111, 113, 115, 118, 122, 130, 145));
        s.add(new Scene("w02-wake-side", Lens.still(-5.6, 2.2, -.6, 0, 1.3, 1)).set(dying).at(0, WorldwalkingPreviewLink::heartStops)
                .shoot(1, 8, 15, 19, 22, 30, 40, 44, 46, 47, 48, 49, 50, 51, 53, 54, 56, 57, 58, 59, 60, 61, 64, 68, 72, 76, 80, 84, 88, 92, 95, 98, 99, 100, 101, 102, 103, 104, 105, 106, 108, 111, 113, 114, 116, 119, 124, 130));
        s.add(new Scene("w03-wake-front", Lens.still(-2.6, 1.9, 3.4, 0, 1.35, .3)).time(DUSK).set(dying).at(0, WorldwalkingPreviewLink::heartStops).shoot(2, 6, 12, 14, 20, 36, 44, 46, 47, 48, 49, 51, 53, 57, 60, 74, 86, 96, 100, 102, 104, 106, 111, 114, 120));
        s.add(new Scene("w06-wake-first", FIRST).hud().set(dying).at(0, WorldwalkingPreviewLink::heartStops).shoot(4, 14, 40, 57, 60, 72, 80, 90, 98, 100, 101, 103, 104, 106, 111, 113, 116, 122, 130));
        s.add(new Scene("w04-home", Lens.still(.9, 2, -2.4, .1, 1.3, 3.5)).set(p -> WorldwalkingPreviewLink.asleep(p)).at(0, WorldwalkingPreviewLink::heartStops).shoot(62, 70, 80, 95, 101, 104));
        s.add(new Scene("w05-home-near", Lens.still(.2, 1.7, 1.2, 0, 1.1, 4)).time(NIGHT).set(p -> WorldwalkingPreviewLink.asleep(p)).at(0, WorldwalkingPreviewLink::heartStops).shoot(74, 90));
        s.add(new Scene("w07-stir-night", FRONT).time(NIGHT).set(p -> WorldwalkingPreviewLink.asleep(p)).at(0, WorldwalkingPreviewLink::stir).shoot(3, 9));
        s.add(new Scene("o03-in-tune", SIDE).with(20).set(p -> { hilt(p, false); WorldwalkingPreviewLink.crack(p); block(p, 0, 0, 2, net.minecraft.world.level.block.Blocks.BELL.defaultBlockState()); look(p, 0, .6, 2); }).at(0, p -> WorldwalkingPreviewLink.bell(p, BlockPos.containing(anchor.add(0, 0, 2)))).shoot(1, 4, 8, 14));
        s.add(new Scene("k01-style", SIDE).set(p -> foe(p, 0, 2.6, false)).at(0, NewPowersPreview::strike).at(9, NewPowersPreview::strike).at(18, NewPowersPreview::strike).at(27, NewPowersPreview::strike).shoot(1, 2, 4, 10, 11, 13, 19, 20, 22, 28, 30));
        s.add(new Scene("k02-dodge", Lens.still(-7, 2.4, -1, 0, 1, -1)).set(p -> foe(p, 0, 3, false)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.BACK)).shoot(1, 2, 4, 6, 9));
        s.add(new Scene("k03-dodge-left", Lens.still(2.2, 2.4, 7.5, 2.2, 1, 0)).set(p -> foe(p, 0, 4, false)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.LEFT)).shoot(1, 2, 4, 6, 9));
        return s;
    }

    private static List<Scene> redshift() {
        String flyby = "redshift_flyby", orbit = "redshift_orbit", stop = "redshift_dead_stop", wake = "redshift_wake", bow = "redshift_bow_shock";
        List<Scene> s = new ArrayList<>();
        Lens beside = Lens.along(-6.5, 1.9, 1, 0, 1, -1.6), three = Lens.along(-4.2, 1.7, 4.6, 0, 1, -.6), ROAD = Lens.still(-10, 4.2, 2, 0, .8, 4), HIGH = Lens.still(-9, 11, -2, 0, 0, 5);
        Consumer<ServerPlayer> road = p -> RedshiftPreviewLink.ran(p, anchor.add(0, 0, 15), anchor);
        Consumer<ServerPlayer> bent = p -> RedshiftPreviewLink.ran(p, anchor.add(-7, 0, 11), anchor.add(3, 0, 10), anchor.add(4, 0, 3), anchor);
        Consumer<ServerPlayer> three3 = p -> { foe(p, 0, 5, false); foe(p, .6, 9, false); foe(p, -.5, 13, false); };
        // The run
        s.add(new Scene("a01-run", beside).run(0, 62).shoot(10, 24, 40, 58));
        s.add(new Scene("a02-run-front", three).with(30).run(0, 50).shoot(30, 46));
        s.add(new Scene("a03-run-back", BACK).hud().with(12).run(0, 60).shoot(20, 40, 56));
        s.add(new Scene("a04-run-first", FIRST).hud().with(12).run(0, 60).shoot(20, 40, 56));
        s.add(new Scene("a05-run-night", BACK).time(NIGHT).with(30).run(0, 60).shoot(40, 56));
        s.add(new Scene("a06-run-stop", three).with(20).run(0, 40).tap(40, stop).shoot(41, 42, 44, 50, 58, 62, 66, 70, 76));
        s.add(new Scene("a07-rest-10", CLOSE).with(10).shoot(8));
        s.add(new Scene("a08-rest-20", CLOSE).with(20).at(4, p -> look(p, 6, 1.6, 4)).shoot(3, 6, 8, 12));
        s.add(new Scene("a09-rest-30", CLOSE).with(30).time(DUSK).shoot(8));
        s.add(new Scene("a10-starbow", three).with(30).at(0, p -> RedshiftPreviewLink.bow(p)).run(0, 50).shoot(30, 44));
        s.add(new Scene("a11-late-let-go", ROAD).with(1).set(road).set(three3).run(0, 0).shoot(-2, 10, 20, 30));
        // Riding a wall, met on a slant
        Consumer<ServerPlayer> wall = p -> { for (int z = 5; z < 34; z++) for (int y = 0; y < 7; y++) block(p, 3, y, z, net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState()); look(p, 3.4, 1.6, 9); };
        // Only the eyes turn: the helper that aims a player also puts them back where the scene began.
        Consumer<ServerPlayer> on = p -> Minecraft.getInstance().execute(() -> { var me = Minecraft.getInstance().player; me.setYRot(0); me.setXRot(0); });
        s.add(new Scene("a12-bank", beside).with(12).set(wall).at(-2, RedshiftPreviewLink::quick).run(0, 44).at(10, on).shoot(4, 8, 11, 14, 18, 22, 26, 32, 40));
        s.add(new Scene("a13-bank-back", BACK).hud().with(12).set(wall).at(-2, RedshiftPreviewLink::quick).run(0, 44).at(10, on).shoot(8, 12, 16, 22, 30));
        s.add(new Scene("a14-bank-first", FIRST).hud().with(12).set(wall).at(-2, RedshiftPreviewLink::quick).run(0, 44).at(10, on).shoot(8, 12, 16, 22, 30));
        // Flat out, a tick at a time through a whole stride: which arm goes with which leg
        s.add(new Scene("a15-stride", Lens.along(-3.4, 1.5, .6, 0, 1, .3)).with(30).at(-2, RedshiftPreviewLink::quick).run(0, 50).shoot(34, 35, 36, 37, 38, 39, 40, 41, 42, 43));
        s.add(new Scene("a16-stride-front", Lens.along(-2.2, 1.6, 4.2, 0, 1, 0)).with(30).at(-2, RedshiftPreviewLink::quick).run(0, 50).shoot(34, 35, 36, 37, 38, 39, 40, 41, 42, 43));
        // Flyby
        s.add(new Scene("b01-pass", SIDE).set(p -> foe(p, 0, 6, false)).tap(flyby).shoot(1, 2, 3, 4, 5, 7, 10, 14));
        s.add(new Scene("b02-through-all", WIDE).set(p -> { foe(p, 0, 5, false); foe(p, 3, 9, false); foe(p, -3, 8, false); }).hold(flyby, 40).shoot(4, 9, 14, 20, 28, 40, 50));
        s.add(new Scene("b03-air", SIDE).set(p -> foe(p, 0, 6, false)).at(-5, p -> Casts.launch(p, new Vec3(0, .8, 0))).tap(flyby).shoot(1, 3, 5, 7, 10));
        s.add(new Scene("b04-line", WIDE).set(three3).at(-2, RedshiftPreviewLink::quick).at(0, RedshiftPreviewLink::quick).tap(flyby).shoot(1, 3, 5, 7, 10, 16));
        s.add(new Scene("b05-there-and-back", SIDE).set(p -> foe(p, 0, 6, false)).at(-1, p -> p.setShiftKeyDown(true)).tap(flyby).at(3, p -> p.setShiftKeyDown(false)).shoot(3, 6, 9, 12, 16));
        s.add(new Scene("b06-under", SIDE).set(p -> foe(p, 0, 3, false)).at(-3, p -> FightingStyles.dodge(p, FightingStyles.Dodge.BACK)).tap(6, flyby).shoot(7, 8, 9, 10, 12, 16));
        s.add(new Scene("b07-pass-first", FIRST).hud().set(p -> foe(p, 0, 6, false)).tap(flyby).shoot(1, 2, 3, 4, 6, 9, 13));
        s.add(new Scene("b08-both-ways", SIDE).with(12, "redshift_both_ways").set(p -> foe(p, 0, 6, false)).tap(flyby).shoot(3, 6, 9, 12, 16));
        s.add(new Scene("b09-straight-line", WIDE).with(12, "redshift_straight_line").set(three3).tap(flyby).shoot(2, 5, 8, 12, 18));
        // Orbit
        s.add(new Scene("c01-round", HIGH).set(p -> foe(p, 0, 6, false)).tap(orbit).shoot(2, 4, 6, 8, 10, 12, 16));
        s.add(new Scene("c02-round-side", SIDE).set(p -> foe(p, 0, 5, false)).tap(orbit).shoot(2, 4, 6, 8, 10, 14));
        s.add(new Scene("c03-laps", HIGH).set(p -> foe(p, 0, 6, false)).hold(orbit, 50).shoot(8, 16, 26, 38, 48, 56));
        s.add(new Scene("c04-over", SIDE).set(p -> foe(p, 0, 4, false)).at(-5, p -> Casts.launch(p, new Vec3(0, .8, 0))).tap(orbit).shoot(1, 3, 5, 7, 9, 12));
        s.add(new Scene("c05-hairpin", beside).run(0, 40).tap(30, orbit).shoot(30, 32, 34, 37, 42));
        s.add(new Scene("c06-sweep", Lens.still(-4.6, 2.1, 3, 0, .7, 0)).set(p -> { foe(p, 1.4, 1.6, false); foe(p, -1.7, 1, false); }).at(-1, p -> p.setShiftKeyDown(true)).tap(orbit).at(3, p -> p.setShiftKeyDown(false)).shoot(1, 3, 4, 5, 7, 9, 11, 15));
        s.add(new Scene("c07-behind", HIGH).set(p -> foe(p, 0, 3, false)).at(-3, p -> FightingStyles.dodge(p, FightingStyles.Dodge.LEFT)).tap(6, orbit).shoot(7, 9, 11, 14, 18));
        s.add(new Scene("c08-post", HIGH).set(p -> { for (int y = 0; y < 4; y++) block(p, 0, y, 6, net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState()); look(p, 0, 1.6, 6); }).tap(orbit).shoot(3, 6, 9, 12, 16));
        s.add(new Scene("c09-first", FIRST).hud().set(p -> foe(p, 0, 5, false)).tap(orbit).shoot(2, 4, 6, 8, 11));
        s.add(new Scene("c10-let-fly", Lens.still(-7, 3.4, -1, 0, 1, 2)).with(12, "redshift_let_fly").set(p -> foe(p, 0, 4, false)).tap(orbit).shoot(2, 5, 8, 11, 13, 15, 18, 22));
        s.add(new Scene("c11-horizon", beside).with(22).set(p -> look(p, 0, 0, 90)).hold(orbit, 24).shoot(3, 7, 9, 12, 16, 22, 30));
        // Dead Stop
        s.add(new Scene("d01-stop", ROAD).set(road).set(three3).tap(stop).shoot(-2, 1, 3, 8, 14, 18, 20, 22, 24, 26, 30, 36));
        s.add(new Scene("d02-stop-behind", Lens.still(-3.4, 2.6, -4, .6, 1, 5)).set(road).set(three3).tap(stop).shoot(2, 16, 20, 23, 26, 30));
        s.add(new Scene("d03-stop-bent", HIGH).with(20).set(bent).set(p -> { foe(p, 3.6, 7, false); foe(p, -2, 10.4, false); }).tap(stop).shoot(-2, 2, 14, 18, 22, 26, 32));
        s.add(new Scene("d04-hang", ROAD).set(road).set(three3).at(-5, p -> Casts.launch(p, new Vec3(0, .9, 0))).tap(stop).shoot(3, 12, 20, 26, 34));
        s.add(new Scene("d05-on-the-run", beside).with(12).run(0, 60).tap(40, stop).shoot(42, 48, 54, 58, 62));
        s.add(new Scene("d06-meet", ROAD).set(road).set(p -> { foe(p, 1.4, 6, false); foe(p, -1.5, 8, false); }).at(-1, p -> p.setShiftKeyDown(true)).tap(stop).at(3, p -> p.setShiftKeyDown(false)).shoot(3, 6, 9, 11, 13, 16, 20));
        s.add(new Scene("d07-stop-first", FIRST).hud().set(road).set(three3).tap(stop).shoot(1, 4, 14, 18, 20, 22, 24, 28));
        s.add(new Scene("d08-stop-night", ROAD).time(NIGHT).with(30).set(road).set(three3).tap(stop).shoot(-2, 14, 20, 24, 30));
        s.add(new Scene("d09-all-on-one", ROAD).with(25, "redshift_all_on_one").set(bent).set(p -> { foe(p, 1.4, 6, false); look(p, 1.4, 1.4, 6); }).tap(stop).shoot(6, 14, 18, 22, 26, 32));
        // Slow Light
        s.add(new Scene("e01-slow", ROAD).with(20).set(bent).set(three3).set(p -> foe(p, -5, 5, false)).hold(stop, 30).at(16, p -> arrow(p, -1, 12)).shoot(4, 7, 9, 12, 18, 30, 50, 80));
        s.add(new Scene("e02-slow-first", FIRST).hud().with(20).set(road).set(three3).hold(stop, 30).at(14, p -> arrow(p, 1, 9)).shoot(6, 9, 12, 20, 40, 70));
        s.add(new Scene("e03-slow-run", beside).with(20).set(road).set(three3).hold(stop, 14).run(18, 48).shoot(16, 24, 34, 46));
        s.add(new Scene("e04-let-go", ROAD).with(20).set(road).set(three3).hold(stop, 14).tap(34, stop).shoot(32, 35, 38, 42, 46, 50, 54, 58, 64));
        s.add(new Scene("e05-let-go-first", FIRST).hud().with(20).set(road).set(three3).hold(stop, 14).tap(34, stop).shoot(33, 36, 40, 44, 50, 56));
        s.add(new Scene("e06-spent", BACK).hud().with(3).set(road).set(three3).hold(stop, 14).shoot(30, 50, 66, 72, 80, 90));
        // Wake
        s.add(new Scene("f01-drag", Lens.along(-8, 4, -6, 0, 1, -2)).set(road).set(three3).tap(wake).run(1, 40).shoot(3, 8, 16, 26, 38));
        s.add(new Scene("f02-open", ROAD).set(road).hold(wake, 14).shoot(4, 9, 14, 24, 40));
        s.add(new Scene("f03-tow", beside).set(p -> foe(p, 0, 4, false)).at(-2, RedshiftPreviewLink::quick).at(0, RedshiftPreviewLink::quick).tap(wake).run(1, 40).shoot(3, 10, 20, 36, 44, 48));
        s.add(new Scene("f04-curl", Lens.still(-5, 3, 4, 0, 1.2, 0)).set(road).at(-1, p -> p.setShiftKeyDown(true)).tap(wake).at(3, p -> p.setShiftKeyDown(false)).at(20, p -> arrow(p, 0, 8)).shoot(4, 9, 14, 22, 26, 30, 36));
        s.add(new Scene("f05-lunge", SIDE).set(p -> foe(p, 0, 3, false)).at(-3, p -> FightingStyles.dodge(p, FightingStyles.Dodge.BACK)).tap(6, wake).shoot(7, 9, 11, 14, 18));
        s.add(new Scene("f06-open-first", FIRST).hud().set(road).hold(wake, 14).shoot(3, 9, 16, 30));
        // Bow Shock
        s.add(new Scene("g01-let-go", SIDE).with(12).set(p -> { foe(p, 0, 5, false); foe(p, 1.4, 8, false); }).tap(bow).shoot(1, 3, 6, 9, 12, 16, 22));
        s.add(new Scene("g02-carry", three).with(12).set(p -> { foe(p, .3, 10, false); foe(p, -.6, 16, false); }).hold(bow, 36).run(1, 36).shoot(6, 14, 22, 32, 40));
        s.add(new Scene("g03-slam", Lens.still(-8, 4.5, 3, 0, 1.4, 1)).with(12).set(p -> { foe(p, 2, 3, false); foe(p, -2, 2.4, false); }).at(-6, p -> Casts.launch(p, new Vec3(0, 1.1, 0))).tap(bow).shoot(2, 5, 8, 10, 12, 14, 18, 26));
        s.add(new Scene("g04-throw", WIDE).with(12).set(p -> { foe(p, 0, 7, false); foe(p, 1.4, 11, false); }).at(-2, RedshiftPreviewLink::quick).at(0, RedshiftPreviewLink::quick).tap(bow).shoot(1, 3, 5, 8, 12, 18));
        s.add(new Scene("g05-stand", Lens.still(-5, 2.6, -3, 0, 1.2, 2.4)).with(12).set(p -> foe(p, 0, 9, false)).at(-1, p -> p.setShiftKeyDown(true)).tap(bow).at(3, p -> p.setShiftKeyDown(false)).at(16, p -> arrow(p, 0, 7)).shoot(3, 6, 12, 19, 21, 24, 30));
        s.add(new Scene("g06-first", FIRST).hud().with(12).set(p -> foe(p, 0, 6, false)).tap(bow).shoot(2, 5, 8, 11, 16));
        s.add(new Scene("g07-needle", WIDE).with(14, "redshift_needle").set(three3).tap(bow).shoot(3, 6, 8, 11, 16));
        s.add(new Scene("g08-wide", WIDE).with(14, "redshift_wide_front").set(three3).tap(bow).shoot(3, 6, 9, 14));
        s.add(new Scene("g09-into-face", SIDE).with(12).set(p -> foe(p, 0, 3, false)).at(-3, p -> FightingStyles.dodge(p, FightingStyles.Dodge.BACK)).tap(6, bow).shoot(7, 9, 11, 14, 18));
        // Past Red
        s.add(new Scene("h01-past", BACK).hud().with(12).set(three3).at(0, RedshiftPreviewLink::past).run(1, 60).shoot(2, 5, 9, 20, 40, 58, 72, 84, 96, 108));
        s.add(new Scene("h02-past-side", beside).with(12).at(0, RedshiftPreviewLink::past).run(1, 60).shoot(3, 8, 20, 50, 64, 76, 90, 104));
        s.add(new Scene("h03-past-first", FIRST).hud().with(12).at(0, RedshiftPreviewLink::past).run(1, 60).shoot(3, 12, 40, 66, 80, 100));
        // Skills
        Consumer<ServerPlayer> passersby = p -> {
            for (int x = 1; x < 6; x++) for (int y = 0; y < 3; y++) block(p, x, y, 7, net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState());
            foe(p, 0, 9, false);
            foe(p, -3, 14, false);
            foe(p, -6, 5, false);
            foe(p, 4, 9, false);
        };
        // Pushed along, not sent: a foe here has had its mind taken out, and with it the wish to go anywhere.
        Consumer<ServerPlayer> passing = p -> {
            double[][] ways = {{0, 0}, {.02, -.13}, {-.03, .13}, {.01, .13}};
            for (int i = 1; i < ways.length && i < ACTORS.size(); i++) { Entity e = ACTORS.get(i); e.setDeltaMovement(ways[i][0], e.getDeltaMovement().y, ways[i][1]); e.hasImpulse = true; }
        };
        s.add(new Scene("i01-doppler", BACK).hud().with(12, "redshift_doppler").set(passersby).tap("redshift_doppler").each(1, 60, passing).shoot(3, 8, 14, 20, 26, 40, 60));
        s.add(new Scene("i02-there-and-back", WIDE).with(12, "redshift_there_and_back").set(p -> { wolf(p, 0, 9); look(p, 0, .5, 9); }).tap("redshift_there_and_back").shoot(2, 5, 8, 11, 14, 20));
        s.add(new Scene("i03-take", SIDE).with(12, "redshift_take_the_speed").set(p -> foe(p, 0, 9, false)).at(-2, p -> arrow(p, 0, 5)).tap("redshift_take_the_speed").shoot(1, 3, 5, 7, 10, 14));
        s.add(new Scene("i04-escape", Lens.still(-8, 4, 5, 0, 4, 0)).with(12, "redshift_escape_velocity").tap("redshift_escape_velocity").shoot(3, 6, 9, 11, 13, 16, 20, 28));
        s.add(new Scene("i05-out-of-sight", SIDE).with(22, "redshift_out_of_sight").set(p -> foe(p, 0, 6, false)).tap("redshift_out_of_sight").shoot(1, 3, 5, 9, 20));
        // Signatures and Supers
        Consumer<ServerPlayer> crowd = p -> { foe(p, 0, 7, false); foe(p, 3, 9, false); foe(p, -3, 8.6, false); foe(p, .8, 11, false); };
        s.add(new Scene("m01-exposure", Lens.still(-9, 5, 0, 0, 1, 7.4)).with(12, "redshift_long_exposure").set(crowd).at(0, RedshiftPreviewLink::exposure).shoot(3, 8, 16, 26, 38, 50, 60, 64, 68, 72, 76, 82, 90));
        s.add(new Scene("m02-exposure-first", FIRST).hud().with(12, "redshift_long_exposure").set(crowd).at(0, RedshiftPreviewLink::exposure).shoot(4, 14, 30, 50, 64, 72, 80));
        s.add(new Scene("m03-round", Lens.still(-10, 4, 3, 0, 1, 7)).with(26, "redshift_the_long_way_round").set(p -> foe(p, 0, 8, false)).at(0, RedshiftPreviewLink::round).shoot(3, 7, 10, 16, 26, 36, 46, 52, 56, 58, 60, 62, 64, 68, 76));
        s.add(new Scene("m04-round-first", FIRST).hud().with(26, "redshift_the_long_way_round").set(p -> foe(p, 0, 8, false)).at(0, RedshiftPreviewLink::round).shoot(4, 10, 24, 44, 56, 60, 64, 70));
        s.add(new Scene("n01-dark-star", FAR).with(20).set(crowd).at(0, p -> ultimate(p, "redshift_dark_star")).shoot(6, 14, 24, 40, 60, 90, 102, 108, 112, 118, 126, 140));
        s.add(new Scene("n02-dark-star-first", FIRST).hud().with(20).set(crowd).at(0, p -> ultimate(p, "redshift_dark_star")).shoot(10, 30, 60, 100, 110, 120));
        s.add(new Scene("n03-too-late", FRONT).with(20).set(p -> foe(p, 0, 2, false)).at(0, p -> ultimate(p, "redshift_too_late")).at(30, p -> RedshiftPreviewLink.blow(p, ACTORS.getFirst())).shoot(4, 12, 26, 31, 34, 40));
        s.add(new Scene("n04-everybody", BACK).with(20).set(p -> wolf(p, 2, 2)).at(0, p -> ultimate(p, "redshift_everybody_run")).run(26, 60).shoot(4, 8, 14, 20, 40, 58));
        // Passing style
        s.add(new Scene("k01-style", SIDE).set(p -> foe(p, 0, 2.6, false)).at(0, NewPowersPreview::strike).at(10, NewPowersPreview::strike).at(20, NewPowersPreview::strike).shoot(1, 2, 3, 5, 8, 11, 12, 13, 15, 18, 21, 22, 24, 27, 32));
        s.add(new Scene("k02-dodge", Lens.still(2.2, 2.4, 7.5, 2.2, 1, 0)).set(p -> foe(p, 0, 4, false)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.LEFT)).shoot(1, 2, 4, 6, 9, 14));
        s.add(new Scene("k03-style-first", FIRST).hud().set(p -> foe(p, 0, 2.6, false)).at(0, NewPowersPreview::strike).at(10, NewPowersPreview::strike).at(20, NewPowersPreview::strike).shoot(1, 3, 6, 11, 13, 16, 21, 23, 27));
        // The Speed view setting, where a player finds it, at three sizes
        s.add(new Scene("z01-settings", FIRST).at(0, p -> settings(2)).at(8, p -> settings(3)).at(16, p -> settings(4)).at(24, p -> settings(0)).shoot(5, 13, 21));
        return s;
    }

    /** Opens the effects settings at a GUI scale, or shuts them again (0). */
    private static void settings(int scale) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            mc.options.guiScale().set(scale == 0 ? 2 : scale);
            mc.resizeDisplay();
            mc.setScreen(scale == 0 ? null : new com.jayptucker.heroesevolved.gui.screen.EffectsSettingsScreen(null));
        });
    }

    private static final String HOLD = "heavyweight_take_hold", HURL = "heavyweight_hurl", DOWN = "heavyweight_come_down", BARGE = "heavyweight_barge", GOT = "heavyweight_got_it";
    private static final net.minecraft.world.level.block.Block IRON = net.minecraft.world.level.block.Blocks.IRON_BLOCK, STONE = net.minecraft.world.level.block.Blocks.STONE, ANVIL = net.minecraft.world.level.block.Blocks.ANVIL;

    private static List<Scene> heavyweight() {
        List<Scene> s = new ArrayList<>();
        Lens beside = Lens.along(-5, 1.9, 1.6, 0, 1.1, .4), ahead = Lens.along(-3.2, 1.7, 4.4, 0, 1.1, 0), LOW = Lens.still(-5.6, 1.3, 3, 0, 1, 2.4), HIGH = Lens.still(-8, 8.5, -2, 0, .4, 5), ROAD = Lens.still(-10, 4.2, 3, 0, 1.2, 6);
        Consumer<ServerPlayer> one = p -> foe(p, 0, 3, false), far = p -> foe(p, 0, 9, false), three = p -> { foe(p, 0, 5, false); foe(p, .8, 8, false); foe(p, -.7, 11, false); };
        // Standing, and carrying
        s.add(new Scene("a01-rest", CLOSE).with(1).shoot(10));
        s.add(new Scene("a02-rest-10", CLOSE).with(10).shoot(10));
        s.add(new Scene("a03-rest-30-night", CLOSE).time(NIGHT).with(30).shoot(10));
        s.add(new Scene("a04-one", CLOSE).with(10).set(p -> HeavyweightPreviewLink.load(p, STONE)).shoot(4, 14, 24));
        s.add(new Scene("a05-two", FRONT).with(10).set(p -> HeavyweightPreviewLink.load(p, STONE, STONE)).shoot(14));
        s.add(new Scene("a06-foe", CLOSE).with(10).set(p -> HeavyweightPreviewLink.lift(p, foe(p, 1, 1, false), false)).shoot(6, 20));
        s.add(new Scene("a07-slab", FRONT).with(20).set(HeavyweightPreviewLink::slab).shoot(6, 20));
        s.add(new Scene("a08-tree", Lens.still(-7, 3, 5, 0, 1.6, 0)).with(20).set(HeavyweightPreviewLink::tree).shoot(6, 20));
        s.add(new Scene("a09-golem", FRONT).with(20).set(p -> HeavyweightPreviewLink.lift(p, golem(p, 1, 2), false)).shoot(6, 20));
        s.add(new Scene("a10-full-30", Lens.still(-5.4, 2.4, 6, 0, 1.6, 0)).with(30).set(p -> { HeavyweightPreviewLink.lift(p, golem(p, 1, 2), false); HeavyweightPreviewLink.lift(p, foe(p, 1, 1, false), false); HeavyweightPreviewLink.load(p, IRON); }).shoot(6, 20));
        s.add(new Scene("a11-walk", beside).with(10).set(p -> HeavyweightPreviewLink.load(p, IRON)).walk(0, 60).shoot(14, 20, 26, 32, 38, 44, 50));
        s.add(new Scene("a12-walk-front", ahead).with(20).set(p -> { HeavyweightPreviewLink.load(p, IRON); HeavyweightPreviewLink.lift(p, foe(p, 1, 1, false), false); }).walk(0, 60).shoot(20, 26, 32, 38));
        s.add(new Scene("a13-first-empty", FIRST).hud().with(12).shoot(10));
        s.add(new Scene("a14-first-one", FIRST).hud().with(12).set(p -> HeavyweightPreviewLink.load(p, STONE)).shoot(10));
        s.add(new Scene("a15-first-foe", FIRST).hud().with(12).set(p -> HeavyweightPreviewLink.lift(p, foe(p, 1, 1, false), false)).shoot(10));
        s.add(new Scene("a16-first-full", FIRST).hud().with(30).set(p -> { HeavyweightPreviewLink.lift(p, golem(p, 1, 2), false); HeavyweightPreviewLink.load(p, IRON, IRON); }).walk(0, 50).shoot(10, 24, 36));
        s.add(new Scene("a17-first-tree-night", FIRST).hud().time(NIGHT).with(20).set(HeavyweightPreviewLink::tree).shoot(10));
        s.add(new Scene("a18-back", BACK).hud().with(20).set(p -> { HeavyweightPreviewLink.lift(p, foe(p, 1, 1, false), false); HeavyweightPreviewLink.load(p, ANVIL); }).walk(0, 40).shoot(20, 34));
        s.add(new Scene("a19-light", beside).with(10).set(p -> HeavyweightPreviewLink.load(p, STONE)).tap(HURL).walk(6, 44).shoot(6, 12, 20, 30, 40));
        // Take Hold
        s.add(new Scene("b01-foe", LOW).set(one).tap(HOLD).shoot(1, 2, 3, 4, 5, 6, 8, 11, 16, 24));
        s.add(new Scene("b02-tree", Lens.still(-8, 3, 3, 0, 2, 2)).with(12).set(p -> { oak(p, 0, 3); look(p, 0, 1.4, 3); }).hold(HOLD, 30).shoot(3, 8, 13, 16, 19, 22, 26, 34));
        s.add(new Scene("b03-golem", LOW).with(12).set(p -> { golem(p, 0, 2.6); look(p, 0, 1.4, 2.6); }).hold(HOLD, 30).shoot(4, 10, 15, 18, 21, 24, 28, 36));
        s.add(new Scene("b04-slab", LOW).with(12).set(p -> look(p, 0, 0, 2.4)).hold(HOLD, 30).shoot(4, 10, 15, 17, 19, 22, 26, 34));
        s.add(new Scene("b05-air", SIDE).set(p -> { foe(p, 0, 4.4, false); look(p, 0, -.6, 4.4); }).at(-5, p -> Casts.launch(p, new Vec3(0, .5, .2))).tap(HOLD).shoot(1, 2, 4, 6, 9, 14));
        s.add(new Scene("b06-scoop", SIDE).set(p -> foe(p, 0, 5.4, false)).walk(0, 30).at(7, p -> p.setSprinting(true)).tap(8, HOLD).shoot(1, 3, 5, 7, 9, 12, 16));
        s.add(new Scene("b07-friend", LOW).set(p -> { wolf(p, 0, 2.4); look(p, 0, .5, 2.4); }).at(-1, p -> p.setShiftKeyDown(true)).tap(HOLD).at(6, p -> p.setShiftKeyDown(false)).shoot(2, 4, 7, 10, 18));
        s.add(new Scene("b08-arm", LOW).set(p -> foe(p, 0, 2.4, false)).at(-3, p -> Press.dodge(p, (LivingEntity) ACTORS.getFirst())).tap(HOLD).shoot(1, 3, 5, 8, 14, 24, 36, 44));
        s.add(new Scene("b09-two", LOW).with(12, "heavyweight_two_at_once").set(p -> { foe(p, -.9, 2.8, false); foe(p, .9, 2.8, false); }).tap(HOLD).shoot(2, 4, 5, 6, 8, 11, 16));
        s.add(new Scene("b10-big-one", WIDE).with(12, "heavyweight_the_big_one").set(p -> look(p, 0, 0, 2.6)).hold(HOLD, 40).shoot(10, 16, 20, 26, 34));
        s.add(new Scene("b11-foe-first", FIRST).hud().set(one).tap(HOLD).shoot(1, 2, 3, 4, 5, 6, 8, 11, 16));
        s.add(new Scene("b12-tree-first", FIRST).hud().with(12).set(p -> { oak(p, 0, 3); look(p, 0, 1.4, 3); }).hold(HOLD, 30).shoot(4, 10, 15, 17, 20, 24, 32));
        s.add(new Scene("b13-foe-night", LOW).time(NIGHT).with(30).set(one).tap(HOLD).shoot(2, 4, 6, 9, 16));
        // Hurl
        s.add(new Scene("c01-shove", SIDE).set(p -> foe(p, 0, 2, false)).tap(HURL).shoot(1, 2, 3, 4, 6, 9, 13));
        s.add(new Scene("c02-block", SIDE).set(p -> foe(p, 0, 7, false)).set(p -> HeavyweightPreviewLink.load(p, STONE)).tap(HURL).shoot(1, 2, 3, 4, 5, 6, 7, 8, 9, 11, 14, 20));
        s.add(new Scene("c03-foe-at-foe", ROAD).set(far).set(p -> { Mob m = foe(p, 1, 1, false); HeavyweightPreviewLink.lift(p, m, false); }).tap(HURL).shoot(2, 4, 6, 8, 10, 13, 18));
        s.add(new Scene("c04-golem", ROAD).with(20).set(p -> { foe(p, 0, 9, false); foe(p, 1.2, 10, false); HeavyweightPreviewLink.lift(p, golem(p, 1, 2), false); }).tap(HURL).shoot(2, 4, 6, 8, 10, 12, 15, 20));
        s.add(new Scene("c05-tree", WIDE).with(20).set(p -> { foe(p, 0, 9, false); foe(p, 1.2, 10, false); HeavyweightPreviewLink.tree(p); }).tap(HURL).shoot(2, 5, 7, 9, 11, 14, 20));
        s.add(new Scene("c06-whirl", HIGH).with(12).set(p -> { foe(p, 0, 2.6, false); foe(p, 2.2, 1, false); HeavyweightPreviewLink.lift(p, foe(p, -1, 1, false), false); }).hold(HURL, 44).shoot(6, 12, 18, 24, 30, 36, 42, 45, 48, 52));
        s.add(new Scene("c07-whirl-side", SIDE).with(12).set(p -> HeavyweightPreviewLink.load(p, ANVIL)).hold(HURL, 44).shoot(8, 14, 20, 26, 32, 38, 44, 46, 50));
        s.add(new Scene("c08-spike", SIDE).set(p -> { foe(p, 0, 2, false); HeavyweightPreviewLink.load(p, IRON); look(p, 0, 0, 1.6); }).at(-5, p -> Casts.launch(p, new Vec3(0, .8, 0))).tap(HURL).shoot(1, 2, 4, 6, 9, 14));
        s.add(new Scene("c09-roll", ROAD).set(three).set(p -> HeavyweightPreviewLink.load(p, STONE)).at(0, p -> p.setSprinting(true)).tap(HURL).shoot(2, 4, 6, 9, 13, 18, 24));
        s.add(new Scene("c10-put-down", SIDE).set(p -> { HeavyweightPreviewLink.load(p, STONE); look(p, 0, 0, 3); }).at(-1, p -> p.setShiftKeyDown(true)).tap(HURL).at(4, p -> p.setShiftKeyDown(false)).shoot(1, 3, 5, 8, 14));
        s.add(new Scene("c11-over-hip", SIDE).set(p -> { foe(p, 0, 2, false); HeavyweightPreviewLink.lift(p, foe(p, 1, 1, false), false); }).at(-3, p -> Press.dodge(p, (LivingEntity) ACTORS.getFirst())).tap(HURL).shoot(1, 3, 5, 7, 9, 12, 16));
        s.add(new Scene("c12-first", FIRST).hud().set(p -> { foe(p, 0, 7, false); HeavyweightPreviewLink.load(p, STONE); }).tap(HURL).shoot(1, 2, 3, 4, 5, 7, 9, 12, 20));
        s.add(new Scene("c13-shove-first", FIRST).hud().set(p -> foe(p, 0, 2, false)).tap(HURL).shoot(1, 2, 3, 5, 8, 12));
        s.add(new Scene("c14-whirl-first", FIRST).hud().with(12).set(p -> HeavyweightPreviewLink.load(p, IRON)).hold(HURL, 40).shoot(8, 14, 20, 28, 36, 41, 45));
        s.add(new Scene("c15-golem-night", ROAD).time(NIGHT).with(30).set(p -> { foe(p, 0, 9, false); HeavyweightPreviewLink.lift(p, golem(p, 1, 2), false); }).tap(HURL).shoot(4, 7, 9, 11, 14, 20));
        s.add(new Scene("c16-straight", ROAD).with(12, "heavyweight_dead_straight").set(three).set(p -> HeavyweightPreviewLink.load(p, ANVIL)).tap(HURL).shoot(2, 4, 5, 6, 7, 9, 14));
        s.add(new Scene("c17-caber", WIDE).with(12).set(p -> { foe(p, 0, 11, false); HeavyweightPreviewLink.tree(p); }).walk(-12, 6).tap(9, HURL).shoot(8, 14, 20, 26, 30, 34, 38, 44));
        // Come Down
        s.add(new Scene("d01-leap", WIDE).set(far).set(p -> look(p, 0, 0, 9)).tap(DOWN).shoot(1, 3, 5, 8, 11, 13, 14, 15, 16, 18, 21, 26, 34));
        s.add(new Scene("d02-loaded", WIDE).with(20).set(p -> { foe(p, 0, 9, false); foe(p, 2, 10, false); foe(p, -2, 8, false); HeavyweightPreviewLink.load(p, IRON, IRON, IRON); look(p, 0, 0, 9); }).tap(DOWN).shoot(4, 8, 11, 13, 15, 17, 19, 22, 26, 34));
        s.add(new Scene("d03-long", Lens.still(-16, 6, 10, 0, 4, 12)).set(p -> { foe(p, 0, 24, false); look(p, 0, 0, 24); }).hold(DOWN, 28).shoot(6, 14, 24, 30, 34, 40, 46, 50, 54, 58));
        s.add(new Scene("d04-drop", SIDE).set(p -> foe(p, 0, 1.6, false)).at(-7, p -> Casts.launch(p, new Vec3(0, 1.1, 0))).tap(DOWN).shoot(1, 2, 3, 4, 5, 6, 8, 12, 20));
        s.add(new Scene("d05-knees", SIDE).set(p -> foe(p, 0, 7, false)).at(0, p -> p.setSprinting(true)).tap(DOWN).shoot(1, 3, 5, 7, 9, 11, 14, 20));
        s.add(new Scene("d06-pin", LOW).set(p -> foe(p, 0, 1.6, false)).at(-1, p -> p.setShiftKeyDown(true)).hold(DOWN, 44).at(3, p -> p.setShiftKeyDown(false)).shoot(1, 3, 5, 8, 14, 26, 40, 48));
        s.add(new Scene("d07-elbow", SIDE).set(p -> foe(p, 0, 2, false)).at(-3, p -> Press.dodge(p, (LivingEntity) ACTORS.getFirst())).tap(DOWN).shoot(1, 3, 5, 7, 9, 11, 13, 16, 22));
        s.add(new Scene("d08-first", FIRST).hud().set(p -> { foe(p, 0, 9, false); look(p, 0, 0, 9); }).tap(DOWN).shoot(1, 3, 6, 10, 13, 15, 17, 20, 26));
        s.add(new Scene("d09-dent-high", HIGH).with(20).set(p -> { HeavyweightPreviewLink.load(p, IRON, IRON); look(p, 0, 0, 7); }).tap(DOWN).shoot(14, 16, 18, 20, 26, 40));
        s.add(new Scene("d10-night", WIDE).time(NIGHT).with(30).set(p -> { foe(p, 0, 9, false); HeavyweightPreviewLink.load(p, IRON, IRON); look(p, 0, 0, 9); }).tap(DOWN).shoot(8, 13, 15, 17, 20, 28));
        s.add(new Scene("d11-twice", WIDE).with(16, "heavyweight_twice_down").set(p -> { foe(p, 0, 9, false); HeavyweightPreviewLink.load(p, IRON, IRON); look(p, 0, 0, 9); }).tap(DOWN).shoot(6, 10, 12, 14, 16, 18, 22));
        s.add(new Scene("d12-jumps", WIDE).with(20, "heavyweight_everything_jumps").set(p -> { foe(p, 0, 9, false); foe(p, 4, 6, false); foe(p, -4, 11, false); look(p, 0, 0, 8); }).tap(DOWN).shoot(14, 16, 18, 21, 25, 32));
        s.add(new Scene("d13-high-striker", WIDE).set(p -> { block(p, 0, 0, 9, STONE.defaultBlockState()); block(p, 0, 1, 9, STONE.defaultBlockState()); block(p, 0, 2, 9, STONE.defaultBlockState()); block(p, 1, 3, 9, STONE.defaultBlockState()); block(p, 0, 3, 9, STONE.defaultBlockState());
                block(p, 1, 2, 9, net.minecraft.world.level.block.Blocks.BELL.defaultBlockState().setValue(net.minecraft.world.level.block.BellBlock.ATTACHMENT, net.minecraft.world.level.block.state.properties.BellAttachType.CEILING)); foe(p, 4, 11, false); look(p, 1, 0, 8); }).tap(DOWN).shoot(12, 15, 18, 24, 34));
        // Barge
        Consumer<ServerPlayer> wall = p -> { for (int x = -3; x <= 3; x++) for (int y = 0; y < 4; y++) block(p, x, y, 6, (x + y & 3) == 0 ? net.minecraft.world.level.block.Blocks.CRACKED_STONE_BRICKS.defaultBlockState() : net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState()); };
        s.add(new Scene("e01-barge", SIDE).set(p -> foe(p, 0, 4, false)).tap(BARGE).shoot(1, 3, 5, 6, 7, 9, 11, 14, 18));
        s.add(new Scene("e02-wall", Lens.still(-6, 3.4, 11, 0, 1.2, 5)).set(wall).set(p -> foe(p, 0, 4, false)).tap(BARGE).shoot(3, 5, 7, 8, 9, 10, 12, 15, 22, 40));
        s.add(new Scene("e03-long", WIDE).with(12).set(three).hold(BARGE, 50).shoot(4, 8, 14, 20, 30, 44, 54));
        s.add(new Scene("e04-slant", SIDE).set(p -> { foe(p, 0, 5.4, false); look(p, 0, -2.4, 5.4); }).at(-7, p -> Casts.launch(p, new Vec3(0, .95, .1))).tap(BARGE).shoot(1, 3, 5, 7, 9, 12, 18));
        s.add(new Scene("e05-push", Lens.still(-7, 3, 3, 0, 1.4, 5)).with(12).set(p -> { for (int x = -2; x <= 2; x++) for (int y = 0; y < 4; y++) block(p, x, y, 2, net.minecraft.world.level.block.Blocks.COBBLESTONE.defaultBlockState()); foe(p, 0, 4.4, false); }).at(-1, p -> p.setShiftKeyDown(true)).tap(BARGE).at(20, p -> p.setShiftKeyDown(false)).shoot(3, 8, 13, 16, 20, 24, 28, 34, 44));
        s.add(new Scene("e06-under-arm", SIDE).set(p -> { foe(p, 0, 2.2, false); foe(p, .4, 7, false); foe(p, -.6, 7.6, false); }).at(-3, p -> Press.dodge(p, (LivingEntity) ACTORS.getFirst())).tap(BARGE).shoot(1, 3, 5, 7, 9, 12, 16));
        s.add(new Scene("e07-loaded", Lens.still(-6, 3.4, 12, 0, 1.2, 5)).with(20).set(wall).set(p -> { for (int x = -3; x <= 3; x++) for (int y = 0; y < 4; y++) for (int z = 7; z <= 8; z++) block(p, x, y, z, STONE.defaultBlockState()); HeavyweightPreviewLink.load(p, IRON, IRON); }).tap(BARGE).shoot(4, 6, 8, 10, 12, 16, 24));
        s.add(new Scene("e08-first", FIRST).hud().set(wall).set(p -> foe(p, 0, 4, false)).tap(BARGE).shoot(1, 3, 5, 6, 7, 8, 9, 11, 14, 20));
        s.add(new Scene("e09-make-way", HIGH).with(16, "heavyweight_make_way").set(p -> foe(p, 0, 4, false)).tap(BARGE).shoot(4, 7, 10, 14, 20, 40));
        s.add(new Scene("e10-night", SIDE).time(NIGHT).with(30).set(p -> foe(p, 0, 4, false)).tap(BARGE).shoot(4, 6, 8, 11, 16));
        // Got It
        s.add(new Scene("f01-arrow", LOW).set(p -> foe(p, 0, 11, false)).tap(GOT).at(3, p -> arrow(p, 0, 8)).shoot(2, 6, 8, 9, 10, 12, 16, 24));
        s.add(new Scene("f02-shield", FRONT).set(p -> { foe(p, 0, 8, false); HeavyweightPreviewLink.load(p, STONE); }).hold(GOT, 44).at(14, p -> arrow(p, 0, 8)).at(24, p -> arrow(p, .2, 8)).shoot(6, 12, 18, 20, 22, 28, 40));
        s.add(new Scene("f03-under", SIDE).set(p -> { foe(p, 0, 1.4, false); HeavyweightPreviewLink.load(p, IRON); }).at(-7, p -> Casts.launch(p, new Vec3(0, 1.1, 0))).tap(GOT).shoot(1, 4, 8, 12, 16, 20, 24, 30));
        s.add(new Scene("f04-plough", ROAD).set(three).set(p -> HeavyweightPreviewLink.load(p, STONE)).at(0, p -> p.setSprinting(true)).hold(GOT, 34).walk(0, 34).shoot(3, 7, 12, 17, 24, 34));
        s.add(new Scene("f05-roof", Lens.still(-5, 2, 4.4, 0, 1, 0)).with(12).set(p -> { wolf(p, 1.4, 1); HeavyweightPreviewLink.slab(p); }).at(-1, p -> p.setShiftKeyDown(true)).hold(GOT, 40).at(40, p -> p.setShiftKeyDown(false)).at(16, p -> rain(p)).shoot(4, 10, 20, 24, 28, 38));
        s.add(new Scene("f06-fist", LOW).set(p -> foe(p, 0, 1.8, false)).at(-3, p -> Press.dodge(p, (LivingEntity) ACTORS.getFirst())).tap(GOT).at(6, p -> HeavyweightPreviewLink.blow(p, ACTORS.getFirst(), 6)).shoot(2, 6, 8, 10, 12, 14, 18, 24));
        s.add(new Scene("f07-first", FIRST).hud().set(p -> foe(p, 0, 11, false)).tap(GOT).at(3, p -> arrow(p, 0, 8)).shoot(2, 6, 8, 9, 10, 12, 18));
        s.add(new Scene("f08-shield-first", FIRST).hud().set(p -> { foe(p, 0, 8, false); HeavyweightPreviewLink.load(p, STONE); }).hold(GOT, 34).at(14, p -> arrow(p, 0, 8)).shoot(6, 12, 20, 22, 30));
        // One More, and the price
        s.add(new Scene("g01-one-more", FRONT).with(12).set(p -> { charge(p); foe(p, 1.4, 2.6, false); }).at(0, p -> both(p, HOLD, HURL)).shoot(1, 3, 5, 8, 12, 20, 40));
        s.add(new Scene("g02-one-more-first", FIRST).hud().with(12).set(NewPowersPreview::charge).at(0, p -> both(p, HOLD, HURL)).walk(10, 60).shoot(2, 5, 10, 20, 40, 56));
        s.add(new Scene("g03-buckled", LOW).with(12).set(p -> { charge(p); foe(p, 0, 2.4, false); foe(p, 1.8, 1.4, false); }).at(0, p -> both(p, HOLD, HURL)).at(30, HeavyweightPreviewLink::endSurge).shoot(31, 33, 35, 38, 42, 50, 64, 80, 92, 96, 100));
        s.add(new Scene("g04-buckled-first", FIRST).hud().with(12).set(NewPowersPreview::charge).at(0, p -> both(p, HOLD, HURL)).at(30, HeavyweightPreviewLink::endSurge).shoot(31, 34, 38, 46, 70, 94, 100));
        s.add(new Scene("g05-one-more-night", BACK).hud().time(NIGHT).with(30).set(NewPowersPreview::charge).at(0, p -> both(p, HOLD, HURL)).walk(8, 50).shoot(3, 8, 24, 44));
        s.add(new Scene("g06-shrug", WIDE).with(30, "heavyweight_shrug").set(p -> { charge(p); foe(p, 0, 2.4, false); foe(p, 2.8, 1.4, false); foe(p, -2, 3, false); }).at(0, p -> both(p, HOLD, HURL)).at(30, HeavyweightPreviewLink::endSurge).shoot(32, 36, 39, 42, 46, 52));
        // Getting about
        s.add(new Scene("h01-handholds", Lens.along(-4.4, 1.4, -2.4, 0, 1.2, .4)).set(p -> { for (int x = -2; x <= 2; x++) for (int y = 0; y < 9; y++) block(p, x, y, 1, STONE.defaultBlockState()); }).walk(0, 90).at(4, p -> Casts.launch(p, new Vec3(0, .5, .1))).shoot(6, 10, 16, 22, 28, 34, 40, 50));
        s.add(new Scene("h02-handholds-first", FIRST).hud().set(p -> { for (int x = -2; x <= 2; x++) for (int y = 0; y < 9; y++) block(p, x, y, 1, STONE.defaultBlockState()); }).walk(0, 90).at(4, p -> Casts.launch(p, new Vec3(0, .5, .1))).shoot(10, 18, 26, 34));
        s.add(new Scene("h03-go-with-it", Lens.along(-5, 1.2, 1.5, 0, 1.2, .8)).with(12).set(p -> { HeavyweightPreviewLink.load(p, IRON); look(p, 0, 9, 16); }).tap(HURL).jump(5).shoot(3, 5, 8, 12, 18, 24, 30, 36));
        s.add(new Scene("h04-all-aboard", Lens.along(-7, 1.8, 3, 0, 0, 0)).with(20).set(p -> { HeavyweightPreviewLink.slab(p); wolf(p, 1, 1); look(p, 0, 4, 16); }).tap(HURL).jump(5).shoot(3, 6, 10, 16, 24, 34, 44, 52, 60));
        for (int j = 3; j <= 8; j++) s.add(new Scene("h09-jump-" + j, Lens.along(-7, 1.8, 3, 0, 0, 0)).with(20).set(p -> { HeavyweightPreviewLink.slab(p); look(p, 0, 4, 16); }).tap(HURL).jump(j).shoot(16, 30));
        s.add(new Scene("h07-aboard-first", FIRST).hud().with(20).set(p -> { HeavyweightPreviewLink.slab(p); look(p, 0, 4, 16); }).tap(HURL).jump(5).shoot(6, 10, 18, 30));
        s.add(new Scene("h08-go-with-it-first", FIRST).hud().with(12).set(p -> { HeavyweightPreviewLink.load(p, IRON); look(p, 0, 5, 16); }).tap(HURL).jump(5).shoot(6, 10, 16, 24, 32));
        s.add(new Scene("h05-chalk-cloud", SIDE).set(p -> { foe(p, 0, 3, false); foe(p, 1.6, 2, false); HeavyweightPreviewLink.light(p); }).at(-1, p -> p.setShiftKeyDown(true)).tap(HURL).at(3, p -> p.setShiftKeyDown(false)).shoot(2, 4, 6, 10, 20, 40));
        s.add(new Scene("h06-chalk-cloud-first", FIRST).hud().set(p -> { foe(p, 0, 3, false); HeavyweightPreviewLink.light(p); }).at(-1, p -> p.setShiftKeyDown(true)).tap(HURL).at(3, p -> p.setShiftKeyDown(false)).shoot(2, 5, 12, 30));
        // The tree's own moves
        s.add(new Scene("i01-carry-this", LOW).with(12, "heavyweight_carry_this").set(p -> { foe(p, 0, 2.2, false); HeavyweightPreviewLink.load(p, ANVIL); }).tap("heavyweight_carry_this").shoot(2, 4, 6, 9, 16, 40, 84, 90));
        s.add(new Scene("i02-punt", SIDE).with(12, "heavyweight_punt").set(p -> { foe(p, 0, 1.8, false); foe(p, 0, 9, false); }).tap("heavyweight_punt").shoot(2, 4, 5, 6, 7, 9, 12, 16));
        s.add(new Scene("i03-punt-first", FIRST).hud().with(12, "heavyweight_punt").set(p -> foe(p, 0, 1.8, false)).tap("heavyweight_punt").shoot(2, 4, 6, 8, 12));
        s.add(new Scene("i04-up-you-get", SIDE).with(12, "heavyweight_up_you_get").set(p -> { wolf(p, 0, 5); ((LivingEntity) ACTORS.getFirst()).setHealth(2); }).tap("heavyweight_up_you_get").shoot(2, 5, 8, 11, 16, 22));
        s.add(new Scene("i05-good-cover", FRONT).with(12, "heavyweight_good_cover").set(p -> { foe(p, 9, 0, false); HeavyweightPreviewLink.lift(p, foe(p, 1, 1, false), false); }).at(4, p -> arrowFrom(p, 9, 0)).shoot(8, 12, 14, 18));
        s.add(new Scene("i06-load-bearing", WIDE).with(20, "heavyweight_load_bearing").set(p -> { HeavyweightPreviewLink.load(p, IRON); wolf(p, 2, 2); }).shoot(30, 50));
        // Fighting
        s.add(new Scene("k01-style", LOW).set(p -> foe(p, 0, 2.2, false)).at(0, NewPowersPreview::strike).at(9, NewPowersPreview::strike).at(18, NewPowersPreview::strike).shoot(1, 3, 5, 8, 10, 12, 14, 17, 19, 21, 23, 25, 28, 34));
        s.add(new Scene("k02-style-loaded", LOW).set(p -> { foe(p, 0, 2.4, false); HeavyweightPreviewLink.lift(p, foe(p, 1, 1, false), false); }).at(0, NewPowersPreview::strike).at(11, NewPowersPreview::strike).at(22, NewPowersPreview::strike).shoot(2, 4, 6, 9, 12, 14, 16, 20, 23, 25, 28, 32));
        s.add(new Scene("k03-slip", Lens.still(-7, 2.4, 1.5, 0, 1, 1.5)).set(p -> foe(p, 0, 2.6, false)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.FORWARD)).shoot(1, 2, 4, 6, 8, 11));
        s.add(new Scene("k04-roll", Lens.still(-1, 2.4, 6.5, 0, 1, 0)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.LEFT)).shoot(1, 2, 4, 6, 8, 11));
        s.add(new Scene("k05-over-we-go", SIDE).set(p -> foe(p, 0, 2.2, false)).at(-2, p -> FightingStyles.dodge(p, FightingStyles.Dodge.FORWARD)).at(1, p -> HeavyweightPreviewLink.blow(p, ACTORS.getFirst(), 5)).at(5, NewPowersPreview::strike).shoot(2, 5, 7, 9, 11, 13, 15, 18, 24));
        s.add(new Scene("k06-style-first", FIRST).hud().set(p -> foe(p, 0, 2.2, false)).at(0, NewPowersPreview::strike).at(9, NewPowersPreview::strike).at(18, NewPowersPreview::strike).shoot(1, 3, 5, 8, 10, 12, 14, 19, 21, 23, 26));
        // The two signatures
        Consumer<ServerPlayer> crowd = p -> { foe(p, 0, 7, false); foe(p, 1.6, 10, false); foe(p, -1.8, 9, false); foe(p, .6, 14, false); };
        s.add(new Scene("m01-rug", Lens.still(-12, 5.4, 6, 0, 1, 8)).with(12).set(crowd).at(0, HeavyweightPreviewLink::rug).shoot(3, 7, 9, 11, 14, 18, 20, 22, 25, 28, 32, 36, 40, 46, 56));
        s.add(new Scene("m02-rug-first", FIRST).hud().with(12).set(crowd).at(0, HeavyweightPreviewLink::rug).shoot(4, 9, 14, 20, 23, 28, 34, 42));
        s.add(new Scene("m03-rug-night", Lens.still(-10, 3.6, 3, 0, 1, 9)).time(NIGHT).with(30).set(crowd).at(0, HeavyweightPreviewLink::rug).shoot(9, 20, 24, 28, 34));
        Consumer<ServerPlayer> ring = p -> { foe(p, 0, 4, false); foe(p, 4, 1, false); foe(p, -4, 3, false); foe(p, 2, -4, false); foe(p, -3, -3, false); golem(p, 4, 5); };
        s.add(new Scene("m04-all", Lens.still(-11, 6.4, 8, 0, .8, 0)).with(26).set(ring).at(0, HeavyweightPreviewLink::all).shoot(3, 8, 14, 20, 28, 36, 44, 52, 60, 66, 70, 74, 76, 78, 82, 88, 100));
        s.add(new Scene("m05-all-first", FIRST).hud().with(26).set(ring).at(0, HeavyweightPreviewLink::all).shoot(4, 12, 24, 36, 46, 60, 68, 74, 78, 86));
        s.add(new Scene("m06-all-night", Lens.still(-9, 5, 7, 0, .8, 0)).time(NIGHT).with(30).set(ring).at(0, HeavyweightPreviewLink::all).shoot(14, 30, 50, 68, 75, 80));
        // The Supers
        s.add(new Scene("n01-swing", Lens.still(-14, 9, -6, 0, 1.5, 3)).with(20).set(p -> { oak(p, 2, 3); foe(p, 0, 6, false); foe(p, 5, 0, false); foe(p, -5, 2, false); foe(p, 0, -5, false); foe(p, .5, 9, false); }).at(0, p -> ultimate(p, "heavyweight_big_swing")).shoot(4, 10, 16, 21, 25, 29, 32, 35, 39, 44, 50, 56, 60, 63, 65, 66, 67, 69, 73, 80));
        s.add(new Scene("n02-swing-back", BACK).with(20).set(p -> { foe(p, 0, 6, false); foe(p, 5, 0, false); foe(p, .5, 9, false); }).at(0, p -> ultimate(p, "heavyweight_big_swing")).shoot(10, 21, 28, 33, 40, 52, 62, 66, 70));
        s.add(new Scene("n03-swing-first", FIRST).time(NIGHT).with(30).set(p -> { oak(p, 2, 3); foe(p, 0, 6, false); foe(p, 5, 0, false); }).at(0, p -> ultimate(p, "heavyweight_big_swing")).shoot(10, 21, 28, 33, 40, 52, 62, 66, 70));
        s.add(new Scene("n04-sky", Lens.still(-12, 4, 10, 0, 2, 0)).with(20).set(p -> { foe(p, 0, 9, false); wolf(p, 2, 1); wolf(p, -2, 2); }).at(0, p -> ultimate(p, "heavyweight_hold_up_the_sky")).at(40, p -> rain(p)).at(60, p -> rain(p)).shoot(4, 8, 12, 16, 20, 30, 44, 48, 64, 70, 100, 150, 158, 162, 166, 172, 180));
        s.add(new Scene("n05-sky-first", FIRST).hud().with(20).set(p -> foe(p, 0, 9, false)).at(0, p -> ultimate(p, "heavyweight_hold_up_the_sky")).at(40, p -> rain(p)).shoot(8, 16, 30, 46, 80, 150, 162, 170));
        s.add(new Scene("n06-sky-night", Lens.still(-9, 2.2, 7, 0, 2.4, 0)).time(NIGHT).with(30).set(p -> { foe(p, 0, 9, false); wolf(p, 2, 1); }).at(0, p -> ultimate(p, "heavyweight_hold_up_the_sky")).at(40, p -> rain(p)).shoot(14, 30, 48, 100, 164));
        s.add(new Scene("n07-hands", WIDE).with(20).set(p -> { wolf(p, 2, 3); wolf(p, -2, 4); }).at(0, p -> ultimate(p, "heavyweight_many_hands")).shoot(4, 8, 10, 12, 16, 24, 60));
        s.add(new Scene("n08-hands-first", FIRST).hud().time(NIGHT).with(20).set(p -> wolf(p, 1, 3)).at(0, p -> ultimate(p, "heavyweight_many_hands")).shoot(6, 10, 12, 18, 40));
        // The house, last and biggest
        Consumer<ServerPlayer> home = p -> { HeavyweightPreviewLink.cottage(p, BlockPos.containing(anchor.add(-3, 0, 3)), BLOCKS::add); look(p, 0, 1.6, 4); };
        s.add(new Scene("q01-house", Lens.still(-14, 7, -5, 0, 3, 4)).with(22, "heavyweight_the_whole_house").set(home).tap("heavyweight_the_whole_house").shoot(4, 30, 60, 120, 180, 196, 202, 210, 220, 230, 240));
        s.add(new Scene("q02-house-walk", Lens.along(-13, 5, 12, 0, 4, 1)).with(22, "heavyweight_the_whole_house").set(home).tap("heavyweight_the_whole_house").walk(240, 330).tap(340, "heavyweight_the_whole_house").shoot(236, 260, 290, 330, 342, 348, 354, 360, 380));
        s.add(new Scene("q03-house-first", FIRST).hud().time(DUSK).with(22, "heavyweight_the_whole_house").set(home).tap("heavyweight_the_whole_house").walk(240, 300).shoot(20, 100, 205, 225, 250, 290));
        // Reactions with the three that are here
        s.add(new Scene("r01-seam", WIDE).with(20).set(p -> { foe(p, 0, 11, false); HeavyweightPreviewLink.load(p, IRON); com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink.friend(p, anchor.add(-2.4, 0, .5), anchor.add(0, 1.5, 4), anchor.add(3.4, 1.6, 9)); look(p, 0, 1.5, 4); }).at(60, p -> { press(p, "r01", HURL); release(p, HURL); }).shoot(58, 61, 63, 65, 67, 70, 76));
        return s;
    }
    private static void oak(ServerPlayer p, int x, int z) { HeavyweightPreviewLink.oak((at, state) -> block(p, x + at.getX(), at.getY(), z + at.getZ(), state)); }
    /** An iron golem with no plans, as heavy as one gets. */
    private static Mob golem(ServerPlayer p, double dx, double dz) {
        Mob golem = EntityType.IRON_GOLEM.create(p.serverLevel());
        golem.goalSelector.removeAllGoals(g -> true); golem.targetSelector.removeAllGoals(g -> true);
        float yaw = (float) Math.toDegrees(Math.atan2(dx, -dz));
        golem.moveTo(anchor.x + dx, anchor.y, anchor.z + dz, yaw, 0); golem.setYHeadRot(yaw); golem.yBodyRot = yaw;
        p.serverLevel().addFreshEntity(golem);
        ACTORS.add(golem);
        return golem;
    }
    /** Arrows out of the sky, on them and round them. */
    private static void rain(ServerPlayer p) {
        LivingEntity by = (LivingEntity) ACTORS.stream().filter(a -> a instanceof net.minecraft.world.entity.monster.Pillager).findFirst().orElse(null);
        for (int i = 0; i < 9; i++) {
            Arrow arrow = new Arrow(p.serverLevel(), anchor.x + (i % 3 - 1) * 1.7, anchor.y + 11 + i * .3, anchor.z + (i / 3 - 1) * 1.7, new ItemStack(Items.ARROW), null);
            arrow.setOwner(by); arrow.setDeltaMovement(0, -1.2, 0);
            p.serverLevel().addFreshEntity(arrow);
            ACTORS.add(arrow);
        }
    }

    /** Long after noon, so that every shadow lies away from the camera; and a night with one light in it. */
    private static final int LATE = 11200;
    private static void lantern(ServerPlayer p, int x, int y, int z) { block(p, x, y, z, net.minecraft.world.level.block.Blocks.GLOWSTONE.defaultBlockState()); }
    private static void wall(ServerPlayer p, int z) { for (int x = -4; x <= 4; x++) for (int y = 0; y < 5; y++) block(p, x, y, z, net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState()); }

    private static List<Scene> shade() {
        String hand = "shade_underhand", under = "shade_go_under", stay = "shade_stay_put", lights = "shade_lights_out", shapes = "shade_hand_shadows";
        Lens above = Lens.still(-6.5, 6, -2, 0, 0, 3.6), rest = Lens.still(-3.4, 2.3, 4, .4, .8, .2), low = Lens.still(-6, 1.7, 1.5, 0, .9, 4), over = Lens.still(-9, 7, 0, 0, .4, 4.5);
        Consumer<ServerPlayer> one = p -> { foe(p, 0, 6, false); look(p, 0, 1.2, 6); };
        Consumer<ServerPlayer> close = p -> { foe(p, 0, 3.4, false); look(p, 0, 1.2, 3.4); };
        Consumer<ServerPlayer> crowd = p -> { foe(p, 0, 8, false); foe(p, 2.4, 9, false); foe(p, -2.6, 7.4, false); foe(p, .8, 11, false); look(p, 0, 1, 8); };
        List<Scene> s = new ArrayList<>();
        // A body that casts more than it should
        s.add(new Scene("a01-one", rest).time(LATE).with(1).shoot(2, 20, 40));
        s.add(new Scene("a02-ten", rest).time(LATE).with(10).shoot(2, 20, 40));
        s.add(new Scene("a03-thirty", rest).time(LATE).with(30).shoot(2, 20, 60, 90));
        s.add(new Scene("a04-noon", above).with(20).shoot(2, 20));
        s.add(new Scene("a05-lamp", above).time(NIGHT).with(30).set(p -> lantern(p, -3, 1, 3)).shoot(20, 60));
        s.add(new Scene("a06-wall", Lens.still(-5, 2.6, -4, 0, 1.4, 3)).time(NIGHT).with(20).set(p -> { lantern(p, 0, 1, -4); wall(p, 3); }).shoot(20, 40));
        s.add(new Scene("a07-first", FIRST).hud().time(LATE).with(10).set(p -> look(p, 1.6, 0, 1.2)).shoot(10));
        s.add(new Scene("a08-sneak", rest).time(LATE).with(20).at(0, p -> p.setShiftKeyDown(true)).at(24, p -> p.setShiftKeyDown(false)).shoot(6, 16, 32));
        s.add(new Scene("a09-walk", Lens.along(-6, 2.4, 1, 0, .9, 1)).time(LATE).with(20).walk(0, 24).shoot(8, 14, 20));
        // Underhand
        s.add(new Scene("b01-hand", SIDE).time(LATE).set(one).tap(hand).shoot(1, 3, 5, 7, 9, 11, 13, 14, 15, 17, 20, 26, 40, 70));
        s.add(new Scene("b02-hand-noon", above).set(one).tap(hand).shoot(2, 5, 8, 11, 13, 14, 16, 20));
        s.add(new Scene("b03-hand-first", FIRST).hud().set(one).tap(hand).shoot(1, 3, 6, 9, 12, 14, 16, 20));
        s.add(new Scene("b04-hand-night", SIDE).time(NIGHT).set(one).set(p -> lantern(p, 4, 1, 4)).tap(hand).shoot(3, 7, 11, 14, 16, 20));
        s.add(new Scene("b05-hand-first-night", FIRST).hud().time(NIGHT).set(one).tap(hand).shoot(3, 7, 11, 14, 18));
        s.add(new Scene("b06-wait", SIDE).time(LATE).set(one).hold(hand, 46).shoot(6, 16, 30, 44, 48, 50, 54));
        s.add(new Scene("b07-shoulder", SIDE).time(LATE).set(one).at(-1, p -> p.setShiftKeyDown(true)).tap(hand).at(2, p -> p.setShiftKeyDown(false)).shoot(4, 9, 12, 15, 20, 26));
        s.add(new Scene("b08-legs", SIDE).time(LATE).set(one).at(-1, p -> p.setSprinting(true)).tap(hand).shoot(3, 6, 9, 12, 15, 20));
        s.add(new Scene("b09-burst", WIDE).time(LATE).set(p -> { foe(p, 0, 2.6, false); foe(p, 2, -1, false); foe(p, -2, 1.4, false); }).at(-6, p -> Casts.launch(p, new Vec3(0, .7, 0))).tap(hand).shoot(1, 5, 8, 10, 12, 14, 17, 22));
        s.add(new Scene("b10-both", SIDE).time(LATE).set(close).at(-1, p -> com.jayptucker.heroesevolved.newpower.Press.dodge(p, (LivingEntity) ACTORS.getFirst())).tap(hand).shoot(1, 3, 4, 5, 7, 10));
        s.add(new Scene("b11-knife", SIDE).time(LATE).with(12, "shade_knife_in_the_back").set(one).tap(hand).shoot(9, 12, 14, 15, 17, 20));
        s.add(new Scene("b12-line", WIDE).time(NIGHT).with(12, "shade_down_the_line").set(p -> { foe(p, 0, 5, false); foe(p, 1, 7.6, false); foe(p, -.8, 10, false); lantern(p, -4, 1, 7); look(p, 0, 1.2, 5); }).tap(hand).shoot(8, 12, 15, 18, 21, 25));
        // Go Under
        s.add(new Scene("c01-under", SIDE).time(LATE).set(one).tap(under).shoot(1, 2, 3, 5, 8, 11, 13, 15, 17, 19, 22, 28));
        s.add(new Scene("c02-under-first", FIRST).hud().set(one).tap(under).shoot(1, 2, 3, 4, 6, 9, 12, 14, 16, 18, 22));
        s.add(new Scene("c03-under-first-night", FIRST).hud().time(NIGHT).set(one).set(p -> lantern(p, 4, 1, 5)).hold(under, 40).walk(6, 38).shoot(3, 6, 12, 20, 30, 38, 44, 48));
        s.add(new Scene("c04-flat", Lens.along(-5, 3, 1.5, 0, .2, 1.5)).time(LATE).hold(under, 40).walk(4, 36).shoot(4, 8, 14, 22, 32, 42, 46, 50));
        s.add(new Scene("c05-flat-first", FIRST).hud().set(p -> { foe(p, 1.5, 4, false); foe(p, -2, 7, false); look(p, 0, 1, 6); }).hold(under, 44).walk(6, 40).shoot(6, 10, 16, 24, 34, 46, 50));
        s.add(new Scene("c06-up-the-wall", Lens.still(-6, 3, -3, 0, 1.8, 3)).time(NIGHT).with(20).set(p -> { wall(p, 4); lantern(p, -2, 0, 1); }).hold(under, 60).walk(4, 58).shoot(8, 16, 24, 32, 44, 56));
        s.add(new Scene("c07-ride", SIDE).time(LATE).set(p -> { foe(p, 0, 5, false); look(p, 0, 1, 5); }).at(-1, p -> p.setShiftKeyDown(true)).tap(under).at(3, p -> p.setShiftKeyDown(false)).at(40, p -> again(p, under)).shoot(4, 8, 14, 24, 38, 43, 46, 50));
        s.add(new Scene("c08-fall", FAR).time(LATE).at(-1, p -> p.teleportTo(anchor.x, anchor.y + 14, anchor.z)).tap(under).shoot(1, 3, 6, 9, 12, 16, 20));
        s.add(new Scene("c09-dive", WIDE).time(LATE).set(crowd).at(-1, p -> p.setSprinting(true)).tap(under).shoot(2, 4, 7, 10, 13, 17, 21));
        s.add(new Scene("c10-back", FIRST).hud().time(NIGHT).set(p -> { foe(p, 0, 5, false); lantern(p, -4, 1, 4); look(p, 0, 1, 5); }).at(-1, p -> p.setShiftKeyDown(true)).tap(under).at(3, p -> p.setShiftKeyDown(false)).shoot(6, 12, 24));
        // Stay Put
        s.add(new Scene("d01-stay", SIDE).time(LATE).set(p -> { foe(p, 0, 5, false); look(p, 0, 1, 5); }).tap(stay).shoot(2, 5, 8, 11, 14, 18, 26, 44, 66, 74));
        s.add(new Scene("d02-stay-first", FIRST).hud().set(p -> { foe(p, 0, 5, false); look(p, 0, 1, 5); }).tap(stay).shoot(2, 6, 10, 14, 22, 40));
        s.add(new Scene("d03-sink", SIDE).time(NIGHT).set(p -> { foe(p, 0, 5, false); lantern(p, -4, 1, 9); look(p, 0, 1, 5); }).hold(stay, 64).shoot(10, 20, 30, 42, 54, 63, 66, 68, 71, 76));
        s.add(new Scene("d04-snare", SIDE).time(NIGHT).set(p -> look(p, 0, 0, 5)).at(-1, p -> p.setShiftKeyDown(true)).tap(stay).at(3, p -> p.setShiftKeyDown(false)).at(24, p -> foe(p, 0, 5, false)).shoot(6, 12, 22, 26, 28, 31, 38));
        s.add(new Scene("d05-arm", Lens.still(4.5, 2, 3.8, 0, 1.1, 1.4)).time(LATE).set(p -> { foe(p, 0, 2, false); look(p, 0, 1, 2); }).at(-1, p -> com.jayptucker.heroesevolved.newpower.Press.dodge(p, (LivingEntity) ACTORS.getFirst())).tap(stay).shoot(2, 5, 9, 18, 34));
        s.add(new Scene("d06-tread", Lens.still(-7, 3.4, 5.5, 0, .9, 6)).time(LATE).set(p -> { foe(p, .4, 3, false); foe(p, -.4, 6, false); foe(p, .5, 9, false); }).at(-1, p -> p.setSprinting(true)).tap(stay).walk(0, 26).shoot(4, 8, 13, 18, 24));
        s.add(new Scene("d07-catch", FAR).time(LATE).at(-6, p -> Casts.launch(p, new Vec3(0, 1.1, 0))).tap(stay).shoot(1, 4, 7, 10, 14, 20));
        // Lights Out
        s.add(new Scene("e01-cover", Lens.still(-5, 2.4, .5, .5, 1.6, 4.4)).time(NIGHT).set(p -> { lantern(p, 1, 2, 5); foe(p, 2, 3, false); look(p, 1, 2.5, 5); }).tap(lights).at(40, p -> ShadePreviewLink.reset(p)).shoot(0, 4, 7, 10, 13, 16, 20, 30, 44, 50));
        s.add(new Scene("e02-cover-first", FIRST).hud().time(NIGHT).set(p -> { lantern(p, 0, 2, 5); look(p, 0, 2.5, 5); }).tap(lights).shoot(1, 4, 7, 10, 13, 18));
        s.add(new Scene("e03-dusk", FAR).set(crowd).set(p -> lantern(p, 5, 1, 4)).hold(lights, 60).shoot(4, 8, 12, 18, 26, 40, 58, 64, 72));
        s.add(new Scene("e04-dusk-first", FIRST).hud().set(crowd).hold(lights, 50).shoot(4, 9, 14, 24, 46, 56));
        s.add(new Scene("e05-take", Lens.still(-5, 2.4, .5, .2, 1.4, 3.4)).time(NIGHT).set(p -> { lantern(p, 2, 1, 4); foe(p, -1, 6, false); look(p, 2.5, 1.5, 4.5); }).at(-1, p -> p.setShiftKeyDown(true)).tap(lights).at(20, p -> look(p, -3, 0, 3)).at(24, p -> { p.setShiftKeyDown(true); again(p, lights); }).at(28, p -> p.setShiftKeyDown(false)).shoot(3, 6, 10, 16, 26, 30, 34, 42));
        s.add(new Scene("e06-take-first", FIRST).hud().time(NIGHT).set(p -> { lantern(p, 0, 1, 4); look(p, .5, 1.5, 4.5); }).at(-1, p -> p.setShiftKeyDown(true)).tap(lights).shoot(3, 7, 12, 22));
        s.add(new Scene("e07-patch", over).at(-9, p -> p.setShiftKeyDown(false)).at(-6, p -> p.teleportTo(anchor.x, anchor.y + 6, anchor.z)).tap(lights).shoot(2, 8, 11, 14, 18, 26, 40));
        s.add(new Scene("e08-blind", CLOSE).time(LATE).set(p -> { foe(p, 0, 2, false); look(p, 0, 1, 2); }).at(-1, p -> com.jayptucker.heroesevolved.newpower.Press.dodge(p, (LivingEntity) ACTORS.getFirst())).tap(lights).shoot(2, 5, 9, 20, 36));
        s.add(new Scene("e09-throw", WIDE).time(NIGHT).with(16, "shade_light_fingers").set(p -> { lantern(p, 2, 1, 3); foe(p, -1, 9, false); foe(p, 1, 10, false); look(p, 2.5, 1.5, 3.5); }).at(-1, p -> p.setShiftKeyDown(true)).tap(lights).at(20, p -> look(p, 0, 0, 8)).at(24, p -> { p.setShiftKeyDown(true); again(p, lights); }).at(28, p -> p.setShiftKeyDown(false)).shoot(12, 25, 27, 29, 32, 36, 44));
        // Hand Shadows
        s.add(new Scene("f01-crocodile", SIDE).time(LATE).set(p -> { foe(p, 0, 5, false); look(p, 0, 1, 5); }).tap(shapes).shoot(1, 3, 5, 7, 9, 10, 11, 12, 13, 15, 18, 24));
        s.add(new Scene("f02-crocodile-first", FIRST).hud().set(p -> { foe(p, 0, 5, false); look(p, 0, 1, 5); }).tap(shapes).shoot(2, 5, 8, 11, 12, 14, 18));
        s.add(new Scene("f03-crocodile-grown", WIDE).time(LATE).set(p -> { foe(p, 0, 6, false); foe(p, 1.4, 7, false); look(p, 0, 1, 6); }).hold(shapes, 44).shoot(8, 20, 34, 43, 46, 48, 50, 53, 58));
        s.add(new Scene("f04-crocodile-lamp", WIDE).time(NIGHT).set(p -> { foe(p, 0, 6, false); lantern(p, 0, 1, -3); look(p, 0, 1, 6); }).tap(shapes).shoot(4, 8, 11, 13, 17));
        s.add(new Scene("f05-tortoise", FRONT).time(LATE).at(-1, p -> p.setShiftKeyDown(true)).tap(shapes).at(8, p -> p.setShiftKeyDown(false)).at(30, p -> arrow(p, 0, 7)).shoot(2, 4, 6, 8, 12, 24, 34, 37, 40, 78, 84, 88));
        s.add(new Scene("f06-tortoise-first", FIRST).hud().at(-1, p -> p.setShiftKeyDown(true)).tap(shapes).at(8, p -> p.setShiftKeyDown(false)).shoot(3, 6, 10, 30, 82, 86));
        s.add(new Scene("f07-stag", SIDE).time(LATE).set(p -> { foe(p, 0, 5, false); look(p, 0, 1, 5); }).at(-1, p -> p.setSprinting(true)).tap(shapes).shoot(2, 5, 8, 11, 14, 18, 24));
        s.add(new Scene("f08-heron", SIDE).time(LATE).set(close).at(-1, p -> com.jayptucker.heroesevolved.newpower.Press.dodge(p, (LivingEntity) ACTORS.getFirst())).tap(shapes).shoot(2, 5, 7, 8, 9, 10, 12, 16));
        s.add(new Scene("f09-owl", Lens.along(-7, 1.5, 2, 0, .8, 0)).time(LATE).at(-1, p -> p.teleportTo(anchor.x, anchor.y + 12, anchor.z)).tap(shapes).walk(0, 60).shoot(3, 7, 12, 20, 32, 46, 58));
        s.add(new Scene("f10-owl-back", BACK).hud().time(NIGHT).at(-1, p -> p.teleportTo(anchor.x, anchor.y + 12, anchor.z)).tap(shapes).walk(0, 50).shoot(8, 24, 44));
        s.add(new Scene("f11-both-hands", WIDE).time(LATE).with(24, "shade_both_hands").set(crowd).tap(shapes).shoot(6, 10, 12, 14, 18));
        s.add(new Scene("f12-larger", WIDE).time(LATE).with(24, "shade_larger_than_life").set(crowd).tap(shapes).shoot(6, 10, 12, 14, 18));
        s.add(new Scene("f13-puppets", Lens.still(-6, 2.6, -3, 0, 2.2, 5)).time(NIGHT).set(p -> { wall(p, 6); block(p, 0, 0, -4, net.minecraft.world.level.block.Blocks.CAMPFIRE.defaultBlockState()); foe(p, 4, 1, false); look(p, 0, 1.5, 6); }).tap(shapes).shoot(4, 8, 12, 16, 24));
        // Turnabout, and catching it
        s.add(new Scene("g01-turnabout", Lens.still(-5.4, 2.6, 5.4, 0, 1.7, .4)).time(LATE).at(-1, ShadePreviewLink::swell).at(0, p -> both(p, hand, under)).shoot(-1, 2, 4, 6, 9, 12, 16, 24, 40));
        s.add(new Scene("g02-turnabout-back", BACK).hud().time(NIGHT).set(one).set(p -> lantern(p, 4, 1, 3)).at(-1, ShadePreviewLink::swell).at(0, p -> both(p, hand, under)).at(20, p -> again(p, hand)).at(44, p -> again(p, shapes)).shoot(6, 14, 24, 28, 32, 36, 50, 56, 62));
        s.add(new Scene("g03-turnabout-first", FIRST).hud().set(one).at(-1, ShadePreviewLink::swell).at(0, p -> both(p, hand, under)).at(20, p -> again(p, hand)).shoot(-1, 4, 10, 18, 26, 32));
        s.add(new Scene("g04-runs-off", Lens.still(-7, 4.4, 4, 1.5, .8, 2)).time(LATE).at(-1, ShadePreviewLink::swell).at(0, p -> both(p, hand, under)).at(20, ShadePreviewLink::runsOff).at(60, ShadePreviewLink::tread).shoot(18, 24, 27, 30, 34, 40, 50, 58, 62, 64, 70));
        s.add(new Scene("g05-shadowless", CLOSE).time(LATE).at(-1, ShadePreviewLink::swell).at(0, p -> both(p, hand, under)).at(16, ShadePreviewLink::runsOff).shoot(30, 50, 70));
        s.add(new Scene("g06-gauge", FIRST).hud().time(LATE).with(20).at(4, p -> com.jayptucker.heroesevolved.shade.Umbra.UMBRA.glow(p, .5)).at(24, ShadePreviewLink::swell).at(40, p -> both(p, hand, under)).at(56, ShadePreviewLink::runsOff).shoot(2, 12, 34, 48, 72, 96));
        // What is bought
        s.add(new Scene("j01-sleight", SIDE).time(LATE).with(12, "shade_sleight_of_hand").set(p -> { foe(p, 0, 5, false).setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW)); look(p, 0, 1.2, 5); }).tap("shade_sleight_of_hand").shoot(4, 8, 11, 13, 16, 22));
        s.add(new Scene("j02-ahead", FIRST).hud().time(LATE).with(12, "shade_go_on_ahead").set(one).tap("shade_go_on_ahead").walk(8, 40).at(44, p -> again(p, "shade_go_on_ahead")).shoot(3, 8, 20, 36, 46, 50, 56));
        s.add(new Scene("j03-ahead-side", WIDE).time(LATE).with(12, "shade_go_on_ahead").tap("shade_go_on_ahead").walk(8, 40).at(44, p -> again(p, "shade_go_on_ahead")).shoot(4, 14, 30, 46, 50));
        s.add(new Scene("j04-shelter", SIDE).time(LATE).with(12, "shade_under_my_shadow").set(p -> { wolf(p, 0, 4); foe(p, 1.4, 6, false); look(p, 0, .5, 4); }).tap("shade_under_my_shadow").shoot(4, 9, 14, 24, 50));
        s.add(new Scene("j05-as-i-do", SIDE).time(LATE).with(22, "shade_do_as_i_do").set(close).tap("shade_do_as_i_do").at(24, NewPowersPreview::strike).at(33, NewPowersPreview::strike).shoot(4, 10, 16, 22, 26, 28, 30, 35, 38, 44));
        s.add(new Scene("j06-follow", WIDE).time(LATE).with(28, "shade_follow_me_down").set(p -> { wolf(p, 2, 2); wolf(p, -2, 1.4); foe(p, 0, 9, false); }).tap("shade_follow_me_down").walk(10, 30).shoot(3, 7, 14, 24, 40, 60));
        // The two signatures
        s.add(new Scene("m01-low-sun", FAR).with(12, "shade_low_sun").set(crowd).tap("shade_low_sun").shoot(4, 12, 20, 30, 42, 54, 64, 68, 72, 76, 78, 80, 84, 94, 110));
        s.add(new Scene("m02-low-sun-first", FIRST).hud().with(12, "shade_low_sun").set(crowd).tap("shade_low_sun").shoot(6, 20, 40, 60, 68, 74, 79, 90));
        s.add(new Scene("m03-low-sun-night", Lens.still(-12, 5, -2, 0, 1, 5)).time(NIGHT).with(12, "shade_low_sun").set(crowd).tap("shade_low_sun").shoot(20, 44, 64, 72, 78, 84));
        s.add(new Scene("m04-cut-loose", SIDE).time(LATE).with(26, "shade_cut_loose").set(p -> { foe(p, 0, 4.4, false); look(p, 0, 1, 4.4); }).tap("shade_cut_loose").shoot(3, 6, 9, 12, 16, 20, 26, 32, 34, 37, 54, 57, 80, 120));
        s.add(new Scene("m05-cut-loose-first", FIRST).hud().time(NIGHT).with(26, "shade_cut_loose").set(p -> { foe(p, 0, 4.4, false); lantern(p, 3, 1, 3); look(p, 0, 1, 4.4); }).tap("shade_cut_loose").shoot(5, 9, 14, 20, 34, 56));
        // The Supers
        s.add(new Scene("n01-falls-first", BACK).hud().with(20).set(crowd).at(0, p -> ultimate(p, "shade_falls_first")).shoot(4, 10, 16, 22, 28, 34, 40, 48, 56, 62, 66, 70, 73, 76, 82, 94));
        s.add(new Scene("n02-falls-first-side", FAR).with(20).set(crowd).at(0, p -> ultimate(p, "shade_falls_first")).shoot(8, 20, 32, 44, 58, 64, 70, 74, 80, 90));
        s.add(new Scene("n03-cupped", Lens.still(-15, 6, 11, 0, 3, 0)).time(LATE).with(20).set(p -> foe(p, 0, 11, false)).at(0, p -> ultimate(p, "shade_cupped_hands")).at(70, p -> arrow(p, 0, 11)).shoot(6, 12, 18, 24, 30, 38, 50, 74, 78, 82, 120, 198, 204, 210, 216, 224));
        s.add(new Scene("n04-cupped-inside", FIRST).hud().time(LATE).with(20).set(p -> foe(p, 0, 11, false)).at(0, p -> ultimate(p, "shade_cupped_hands")).at(70, p -> arrow(p, 0, 11)).shoot(12, 24, 38, 60, 78, 204, 212));
        s.add(new Scene("n05-good-night", FAR).with(20).set(crowd).set(p -> wolf(p, 2, 1)).at(0, p -> ultimate(p, "shade_good_night")).shoot(6, 14, 24, 36, 50, 70, 100, 180, 290, 310, 326));
        s.add(new Scene("n06-good-night-first", FIRST).hud().with(20).set(crowd).at(0, p -> ultimate(p, "shade_good_night")).shoot(14, 30, 50, 90));
        // Shadowboxing
        s.add(new Scene("k01-style", SIDE).time(LATE).set(p -> foe(p, 0, 2.6, false)).at(0, NewPowersPreview::strike).at(9, NewPowersPreview::strike).at(18, NewPowersPreview::strike).shoot(1, 2, 3, 4, 6, 10, 11, 12, 13, 16, 19, 20, 21, 22, 23, 25, 28));
        s.add(new Scene("k02-style-first", FIRST).hud().time(LATE).set(p -> { foe(p, 0, 2.6, false); look(p, 0, 1.2, 2.6); }).at(0, NewPowersPreview::strike).at(9, NewPowersPreview::strike).at(18, NewPowersPreview::strike).shoot(1, 3, 5, 10, 12, 14, 19, 21, 23, 26));
        s.add(new Scene("k03-duck", Lens.still(-6, 2.2, 0, 0, .8, 0)).time(LATE).set(p -> foe(p, 0, 3, false)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.BACK)).shoot(1, 2, 3, 4, 6, 8, 11));
        s.add(new Scene("k04-duck-left", Lens.still(1.8, 2.4, 7, 1.8, .8, 0)).time(LATE).set(p -> foe(p, 0, 4, false)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.LEFT)).shoot(1, 2, 3, 4, 6, 8, 11));
        s.add(new Scene("k05-counter", SIDE).time(LATE).set(p -> foe(p, 0, 2, false)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.BACK)).at(2, p -> ShadePreviewLink.blow(p, ACTORS.getFirst())).shoot(3, 5, 7, 9, 12, 16));
        return s;
    }

    private static List<Scene> overgrowth() {
        String burr = "overgrowth_burr", tendril = "overgrowth_tendril", spring = "overgrowth_spring", hedge = "overgrowth_hedge", tree = "overgrowth_tree";
        int grown = 70, ripe = 165;
        Consumer<ServerPlayer> crouch = p -> p.setShiftKeyDown(true), rise = p -> p.setShiftKeyDown(false), run = p -> p.setSprinting(true);
        Lens near = Lens.still(-3.6, 2, 2, 0, .9, 4), mid = Lens.still(-7, 3, 1.4, 0, 1.4, 5.4), up = Lens.still(-10, 4.4, -1, 0, 3, 7);
        List<Scene> s = new ArrayList<>();
        s.add(new Scene("a01-rest-noon", Lens.still(-1.75, 1.6, 1.75, 0, 1.15, 0)).shoot(10));
        s.add(new Scene("a02-rest-ten", Lens.still(-1.75, 1.6, 1.75, 0, 1.15, 0)).with(10).shoot(10));
        s.add(new Scene("a03-rest-twenty", Lens.along(-2.6, 1.7, 2.6, 0, .9, -.6)).with(20).walk(0, 40).shoot(30, 40, 70));
        s.add(new Scene("a04-rest-thirty", Lens.still(-1.75, 1.6, 1.75, 0, 1.15, 0)).with(30).set(p -> OvergrowthPreviewLink.burrs(p, anchor.add(1, 0, 2), 1, 1)).at(-6, p -> OvergrowthPreviewLink.age(p, ripe)).shoot(12));
        s.add(new Scene("a05-rest-night", Lens.still(-1.75, 1.6, 1.75, 0, 1.15, 0)).time(NIGHT).with(30).shoot(10));
        s.add(new Scene("a06-rest-hud", BACK).time(DUSK).hud().with(20).set(p -> foe(p, 1, 6, false)).shoot(10));
        s.add(new Scene("a07-rest-first", FIRST).hud().with(30).shoot(10));
        s.add(new Scene("a08-buds", Lens.still(-1.75, 1.6, 1.75, 0, 1.15, 0)).with(20).set(p -> OvergrowthPreviewLink.buds(p, .67)).at(20, p -> OvergrowthPreviewLink.bark(p, 3)).shoot(12, 44));
        // Burr
        s.add(new Scene("b01-burr", Lens.still(-4.6, 2, 2, 0, 1, 2)).set(p -> foe(p, 0, 4, false)).tap(burr).at(40, p -> OvergrowthPreviewLink.age(p, grown)).at(70, p -> OvergrowthPreviewLink.age(p, ripe)).tap(100, spring).shoot(1, 3, 5, 8, 20, 50, 90, 101, 103, 105, 108, 114));
        s.add(new Scene("b02-burr-first", FIRST).hud().set(p -> foe(p, 0, 6, false)).tap(burr).at(30, p -> OvergrowthPreviewLink.age(p, ripe)).tap(50, spring).shoot(1, 3, 5, 9, 45, 52, 54, 57));
        s.add(new Scene("b03-fed", Lens.still(-1.75, 1.6, 1.75, 0, 1.15, 0)).set(p -> foe(p, .5, 6, false)).hold(burr, 24).shoot(4, 8, 12, 16, 20, 23, 26));
        s.add(new Scene("b04-fed-first", FIRST).hud().set(p -> foe(p, 0, 7, false)).hold(burr, 24).shoot(4, 10, 16, 22, 26, 29, 32));
        s.add(new Scene("b05-garden", Lens.still(-3, 1.6, .4, .2, .5, 3.6)).set(p -> OvergrowthPreviewLink.burrs(p, anchor.add(.2, 0, 3.4), 3, 1.5)).at(20, p -> OvergrowthPreviewLink.age(p, grown)).at(50, p -> OvergrowthPreviewLink.age(p, ripe)).shoot(6, 16, 34, 48, 70));
        s.add(new Scene("b06-garden-night", Lens.still(-3, 1.6, .4, .2, .5, 3.6)).time(NIGHT).set(p -> OvergrowthPreviewLink.burrs(p, anchor.add(.2, 0, 3.4), 3, 1.5)).at(4, p -> OvergrowthPreviewLink.age(p, ripe)).shoot(30));
        // Tendril
        s.add(new Scene("c01-tendril", mid).set(p -> foe(p, 0, 7, false)).tap(tendril).at(40, p -> OvergrowthPreviewLink.age(p, grown)).at(70, p -> OvergrowthPreviewLink.age(p, ripe)).tap(110, spring).shoot(2, 5, 8, 12, 30, 60, 105, 111, 113, 116, 122));
        s.add(new Scene("c02-tendril-first", FIRST).hud().set(p -> foe(p, 0, 7, false)).tap(tendril).at(30, p -> OvergrowthPreviewLink.age(p, ripe)).shoot(3, 6, 10, 24, 60));
        s.add(new Scene("c03-snare", mid).set(p -> look(p, 0, 0, 5)).at(-1, crouch).tap(tendril).at(3, rise).at(24, p -> foe(p, 0, 5, false)).shoot(6, 16, 22, 28, 34, 60));
        s.add(new Scene("c04-coil", up).set(p -> { for (int y = 0; y < 7; y++) for (int x = -1; x < 2; x++) block(p, x, y, 11, net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState()); look(p, 0, 4.3, 11); }).at(-3, p -> Casts.launch(p, new Vec3(0, .55, 0))).tap(tendril).shoot(3, 6, 9, 14, 20, 26));
        s.add(new Scene("c05-knot", mid).with(20, "overgrowth_knot").set(p -> { foe(p, -2, 6, false); foe(p, 2, 6, false); look(p, -2, 1, 6); }).tap(tendril).at(18, p -> { CooldownService.clearAll(p); look(p, 2, 1, 6); }).tap(20, tendril).at(40, p -> CooldownService.clearAll(p)).tap(42, "overgrowth_knot").shoot(36, 45, 50, 56, 66));
        // Spring
        s.add(new Scene("d01-spring", Lens.still(-7, 3, 2, 0, 1.2, 3.6)).set(p -> { foe(p, 0, 4, false); foe(p, 3, 6, false); ACTORS.forEach(a -> OvergrowthPreviewLink.burr(p, (LivingEntity) a)); }).at(-4, p -> OvergrowthPreviewLink.age(p, grown)).tap(spring).shoot(3, 6, 10, 16, 24));
        s.add(new Scene("d02-pick-all", Lens.still(-8, 3.4, 3, 0, 1.4, 5)).with(12).set(p -> { foe(p, -2, 6, false); foe(p, 1.5, 7, false); foe(p, 0, 9, false); ACTORS.forEach(a -> OvergrowthPreviewLink.burr(p, (LivingEntity) a)); }).at(-4, p -> OvergrowthPreviewLink.age(p, ripe)).tap(10, spring).shoot(8, 12, 14, 17, 22, 30));
        s.add(new Scene("d03-spring-first", FIRST).hud().with(12).set(p -> { foe(p, -2, 6, false); foe(p, 1.5, 7, false); ACTORS.forEach(a -> OvergrowthPreviewLink.burr(p, (LivingEntity) a)); }).at(-4, p -> OvergrowthPreviewLink.age(p, ripe)).tap(10, spring).shoot(8, 12, 14, 17, 24));
        s.add(new Scene("d04-stomp", Lens.still(-5.5, 2.4, 2, 0, 1.6, 1.4)).set(p -> { foe(p, 1, 2.4, false); ACTORS.forEach(a -> OvergrowthPreviewLink.burr(p, (LivingEntity) a)); }).at(-5, p -> Casts.launch(p, new Vec3(0, .52, 0))).tap(3, spring).shoot(3, 5, 7, 9, 12, 16));
        // Hedge
        s.add(new Scene("e01-hedge", mid).set(p -> { foe(p, .6, 9, false); look(p, 0, .4, 5); }).tap(hedge).at(50, p -> OvergrowthPreviewLink.age(p, grown)).at(90, p -> OvergrowthPreviewLink.age(p, ripe)).tap(130, spring).shoot(3, 7, 14, 40, 75, 125, 132, 135, 139));
        s.add(new Scene("e02-hedge-night", up).time(NIGHT).with(20).set(p -> look(p, 0, .4, 6)).tap(hedge).at(10, p -> OvergrowthPreviewLink.age(p, ripe)).shoot(50));
        s.add(new Scene("e03-hedge-first", FIRST).hud().set(p -> { foe(p, 0, 9, false); look(p, 0, .6, 5); }).tap(hedge).at(30, p -> OvergrowthPreviewLink.age(p, ripe)).tap(70, spring).shoot(4, 10, 26, 66, 72, 75));
        s.add(new Scene("e04-ring", Lens.still(-7, 5, -5, 0, .8, 0)).set(p -> { foe(p, 0, 4.5, false); look(p, 0, -1.4, .6); }).at(-1, crouch).tap(hedge).at(3, rise).at(20, p -> OvergrowthPreviewLink.age(p, grown)).shoot(6, 14, 50));
        s.add(new Scene("e05-bower", Lens.still(-5, 2.6, 4, 0, 1.4, 0)).with(12).at(-1, crouch).tap(hedge).at(3, rise).at(40, p -> OvergrowthPreviewLink.age(p, ripe)).shoot(6, 16, 34, 80));
        s.add(new Scene("e06-hedge-drawn", Lens.still(-8, 6, -3, 0, .8, 4)).with(12).set(p -> look(p, -2, .2, 5)).hold(hedge, 26).at(8, p -> look(p, 1, .2, 5)).at(14, p -> look(p, 3, .2, 4)).at(20, p -> look(p, 4, .2, 2)).shoot(6, 12, 18, 26, 44));
        s.add(new Scene("e07-hedge-inside", FIRST).hud().at(-1, crouch).tap(hedge).at(3, rise).at(20, p -> OvergrowthPreviewLink.age(p, ripe)).shoot(8, 60));
        // Tree
        s.add(new Scene("f01-tree", up).set(p -> look(p, 0, 0, 7)).tap(tree).at(50, p -> OvergrowthPreviewLink.age(p, grown)).at(90, p -> OvergrowthPreviewLink.age(p, ripe)).at(110, p -> foe(p, 1, 8, false)).tap(140, spring).shoot(3, 7, 14, 45, 75, 130, 144, 149, 153, 160));
        s.add(new Scene("f02-tree-night", up).time(NIGHT).set(p -> look(p, 0, 0, 7)).tap(tree).at(10, p -> OvergrowthPreviewLink.age(p, ripe)).shoot(60));
        s.add(new Scene("f03-tree-first", FIRST).hud().set(p -> look(p, 0, 0, 7)).tap(tree).at(40, p -> OvergrowthPreviewLink.age(p, ripe)).shoot(4, 10, 30, 80));
        s.add(new Scene("f04-lift", Lens.still(-15, 6, 5, 0, 5.5, 0)).hold(tree, 30).shoot(4, 12, 18, 24, 34, 44));
        s.add(new Scene("f05-timber", up).with(25, "overgrowth_timber").set(p -> { OvergrowthPreviewLink.tree(p, anchor.add(2, 0, 2)); foe(p, 2, 10, false); look(p, 2, 1, 10); }).at(-6, p -> OvergrowthPreviewLink.age(p, ripe)).tap(8, spring).shoot(6, 12, 18, 23, 26, 30, 44));
        s.add(new Scene("f06-hollow", Lens.still(-4, 2.2, 3, 0, 1.3, 0)).at(-1, crouch).tap(tree).at(3, rise).shoot(6, 14, 40, 104, 112));
        // Gone Wild
        s.add(new Scene("g01-wild", FRONT).with(20).at(-1, p -> charge(p)).at(0, p -> both(p, burr, tendril)).shoot(3, 7, 14, 40, 90, 150));
        s.add(new Scene("g02-wild-back", BACK).time(DUSK).hud().with(30).set(p -> foe(p, 0, 7, false)).at(-1, p -> charge(p)).at(0, p -> both(p, burr, tendril)).tap(30, burr).shoot(10, 33, 60, 140));
        s.add(new Scene("g03-pick-yourself", Lens.still(-7, 3, 4, 0, 1.2, 1)).with(20).set(p -> { foe(p, 0, 4, false); foe(p, 3, 2, false); }).at(-1, p -> charge(p)).at(0, p -> both(p, burr, tendril)).at(118, p -> CooldownService.clearAll(p)).tap(120, spring).shoot(118, 121, 123, 126, 132, 145));
        s.add(new Scene("g04-wooden", FRONT).with(20).at(0, OvergrowthPreviewLink::wooden).shoot(6, 14, 30, 60, 118, 124, 130, 140));
        s.add(new Scene("g05-wild-first", FIRST).hud().with(20).set(p -> foe(p, 0, 7, false)).at(-1, p -> charge(p)).at(0, p -> both(p, burr, tendril)).shoot(6, 60, 150, 190));
        // Runner and Dandelion
        s.add(new Scene("h01-runner", Lens.along(-6, 2.4, 2.4, 0, 1, .6)).at(0, Soaring::toggle).walk(4, 54).shoot(6, 14, 26, 40, 54));
        s.add(new Scene("h02-runner-back", BACK).time(DUSK).hud().at(0, Soaring::toggle).walk(4, 44).shoot(20, 40));
        s.add(new Scene("h03-dandelion", Lens.along(-5, 1.4, 3, 0, 1.6, 0)).with(12).at(0, p -> Casts.launch(p, new Vec3(0, 1.4, .3))).at(16, p -> OvergrowthPreviewLink.drift(p, true)).at(50, p -> OvergrowthPreviewLink.drift(p, false)).shoot(20, 28, 44, 53, 58));
        // What is learned
        s.add(new Scene("i01-quills", Lens.still(-4.4, 2, 2, 0, 1.1, .8)).with(12, "overgrowth_quills").set(p -> foe(p, 1, 2, false)).tap("overgrowth_quills").shoot(2, 4, 7));
        s.add(new Scene("i02-trellis", up).with(12, "overgrowth_trellis").set(p -> { for (int y = 0; y < 6; y++) for (int x = -2; x < 3; x++) block(p, x, y, 6, net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState()); look(p, 0, 3, 6); }).tap("overgrowth_trellis").shoot(6, 14, 40));
        s.add(new Scene("i03-poppies", mid).with(12, "overgrowth_poppies").set(p -> { foe(p, 0, 6, false); look(p, 0, 0, 6); }).tap("overgrowth_poppies").shoot(8, 24, 60, 110));
        s.add(new Scene("i04-mast-year", Lens.still(-5.5, 2.6, 2.4, 0, 1.2, 2.6)).with(30, "overgrowth_mast_year").set(p -> { foe(p, 0, 7, false); OvergrowthPreviewLink.burrs(p, anchor.add(0, 0, 4), 3, 2); }).tap("overgrowth_mast_year").shoot(6, 14, 28, 60));
        // Signatures and Supers
        Consumer<ServerPlayer> crowd = p -> { foe(p, 0, 8, false); foe(p, 1.8, 9.5, false); foe(p, -2, 9, false); look(p, 0, 0, 8); };
        s.add(new Scene("m01-seasons", Lens.still(-11, 6, 1, 0, 1.6, 8)).with(20).set(crowd).at(0, OvergrowthPreviewLink::seasons).shoot(8, 16, 22, 30, 44, 56, 68, 78, 90, 94, 102, 116));
        s.add(new Scene("m02-seasons-night", Lens.still(-11, 6, 1, 0, 1.6, 8)).time(NIGHT).with(20).set(crowd).at(0, OvergrowthPreviewLink::seasons).shoot(30, 56, 80, 92));
        s.add(new Scene("m03-seasons-first", FIRST).hud().with(20).set(crowd).at(0, OvergrowthPreviewLink::seasons).shoot(10, 26, 50, 76, 92));
        s.add(new Scene("m04-walks", Lens.still(-11, 5, 0, 0, 2.4, 7)).with(30).set(p -> { foe(p, 0, 12, false); foe(p, 2, 13, false); OvergrowthPreviewLink.tree(p, anchor.add(-2, 0, 5)); OvergrowthPreviewLink.tree(p, anchor.add(2.5, 0, 6)); look(p, 0, 1, 12); }).at(-6, p -> OvergrowthPreviewLink.age(p, ripe)).at(4, OvergrowthPreviewLink::walks).shoot(3, 10, 16, 22, 34, 48, 56, 64, 76, 90, 120));
        s.add(new Scene("m05-walks-first", FIRST).time(NIGHT).hud().with(30).set(p -> { foe(p, 0, 12, false); OvergrowthPreviewLink.tree(p, anchor.add(-2, 0, 5)); look(p, 0, 1, 12); }).at(-6, p -> OvergrowthPreviewLink.age(p, ripe)).at(4, OvergrowthPreviewLink::walks).shoot(16, 40, 70));
        s.add(new Scene("n01-flytrap", BACK).with(20).set(p -> foe(p, 0, 7, false)).at(0, p -> ultimate(p, "overgrowth_flytrap")).shoot(3, 6, 9, 11, 16, 24, 28, 40, 54, 58, 61, 68, 80, 92));
        s.add(new Scene("n02-flytrap-side", Lens.still(-9, 4.5, 5, 0, 1.4, 7)).time(NIGHT).with(20).set(p -> foe(p, 0, 7, false)).at(0, p -> ultimate(p, "overgrowth_flytrap")).shoot(6, 11, 24, 60));
        s.add(new Scene("n03-oak", Lens.still(-17, 7, 9, 0, 5, 0)).with(20).set(p -> { foe(p, 4, 2, false); foe(p, 0, 12, false); }).at(0, p -> ultimate(p, "overgrowth_old_oak")).at(50, p -> arrow(p, 0, 11)).shoot(6, 14, 22, 34, 53, 56, 60, 70, 236, 246, 256));
        s.add(new Scene("n04-oak-first", FIRST).hud().with(20).set(p -> foe(p, 0, 11, false)).at(0, p -> ultimate(p, "overgrowth_old_oak")).at(60, p -> arrow(p, 0, 10)).shoot(60, 64, 67));
        s.add(new Scene("n05-harvest", Lens.still(-7, 3, 5, .6, 2, 0)).with(20).set(p -> com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink.friend(p, anchor.add(3, 0, 2))).at(0, p -> ultimate(p, "overgrowth_harvest_home")).shoot(6, 14, 20, 24, 30, 44, 80, 206, 214));
        s.add(new Scene("n06-harvest-night", Lens.still(-5, 2.6, 4, 0, 2, 0)).time(NIGHT).with(20).at(0, p -> ultimate(p, "overgrowth_harvest_home")).shoot(60));
        s.add(new Scene("o01-awaken", Lens.still(-8, 4.6, 6, 0, 1.6, 0)).at(0, OvergrowthPreviewLink::awaken).shoot(6, 20, 40, 56, 76, 100, 140));
        s.add(new Scene("o02-burning", up).set(p -> { look(p, 0, .4, 6); OvergrowthPreviewLink.tree(p, anchor.add(3, 0, 8)); }).tap(hedge).at(6, p -> OvergrowthPreviewLink.age(p, ripe)).at(20, OvergrowthPreviewLink::burn).shoot(18, 30, 50, 70));
        s.add(new Scene("k01-style", Lens.still(-4.6, 1.8, 1.5, 0, 1.1, 1.3)).set(p -> foe(p, 0, 2.6, false)).at(0, NewPowersPreview::strike).at(9, NewPowersPreview::strike).at(18, NewPowersPreview::strike).at(27, NewPowersPreview::strike).shoot(1, 2, 4, 6, 10, 11, 13, 19, 21, 23, 28, 30, 33));
        s.add(new Scene("k02-style-first", FIRST).hud().set(p -> foe(p, 0, 2.6, false)).at(0, NewPowersPreview::strike).at(9, NewPowersPreview::strike).at(18, NewPowersPreview::strike).shoot(1, 3, 5, 10, 12, 20, 23));
        s.add(new Scene("k03-dodge", SIDE).set(p -> foe(p, 0, 3, false)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.BACK)).shoot(2, 4, 7, 11));
        s.add(new Scene("k04-dodge-left", Lens.still(2.2, 2.4, 7.5, 2.2, 1, 0)).set(p -> foe(p, 0, 4, false)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.LEFT)).shoot(2, 4, 7, 11));
        return s;
    }

    private static List<Scene> duplication() {
        String step = "duplication_step_out", all = "duplication_all_together", change = "duplication_change_places", fold = "duplication_fold_in", scatter = "duplication_scatter";
        Lens behind = Lens.still(-1.9, 1.75, -2.5, .15, 1.15, 0), beside = Lens.still(-5.4, 2.1, 2.2, 0, 1.1, 1.6), high = Lens.still(-7.5, 5.2, -1.5, 0, .8, 4), low = Lens.still(-6.5, 1.5, 1.2, 0, 1, 1.2);
        List<Scene> s = new ArrayList<>();
        // How they look: those still folded in, at each growth, by day and by night, and in their own view.
        for (int level : new int[]{1, 10, 20, 30}) s.add(new Scene("a01-pages-" + level, behind).with(level).shoot(10));
        s.add(new Scene("a02-pages-front", CLOSE).with(30).shoot(10));
        s.add(new Scene("a03-pages-night", behind).time(NIGHT).with(30).shoot(10));
        s.add(new Scene("a04-pages-turn", behind).with(30).at(0, p -> look(p, 6, 1.6, 0)).at(4, p -> look(p, 0, 1.6, -6)).shoot(1, 3, 5, 7, 9, 14));
        s.add(new Scene("a05-pages-reach", CLOSE).with(30).at(0, DuplicationPreviewLink::swing).shoot(1, 2, 3, 4, 5));
        s.add(new Scene("a06-hud", BACK).time(DUSK).hud().with(30).set(p -> { foe(p, 1, 6, false); DuplicationPreviewLink.out(p, 2); }).shoot(16, 30));
        s.add(new Scene("a07-hud-first", FIRST).hud().with(30).set(p -> { foe(p, 0, 4, false); DuplicationPreviewLink.out(p, 3); }).shoot(16, 30));
        s.add(new Scene("a08-armed", beside).with(30).set(p -> { p.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD)); p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE)); DuplicationPreviewLink.out(p, 2); }).shoot(3, 6, 20));
        for (boolean night : new boolean[]{false, true}) s.add(new Scene(night ? "a10-awakens-night" : "a09-awakens", Lens.still(-3.4, 1.9, 5.2, 0, 1.2, 0)).time(night ? NIGHT : NOON).set(p -> { foe(p, 1.5, 5, false); foe(p, -3, 3, false); }).at(0, NewPowersPreview::awakens)
                .shoot(4, 10, 16, 22, 27, 30, 32, 34, 37, 41, 46, 52, 58, 64, 70, 78));
        // Step Out
        s.add(new Scene("b01-step", low).tap(step).shoot(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 12, 20));
        s.add(new Scene("b02-step-night", low).time(NIGHT).tap(step).shoot(2, 4, 6, 9));
        s.add(new Scene("b03-step-first", FIRST).hud().tap(step).shoot(2, 4, 6, 9, 16));
        s.add(new Scene("b04-send", high).set(p -> { foe(p, 0, 8, false); look(p, 0, 1.2, 8); }).hold(step, 16).shoot(8, 14, 18, 20, 23, 26, 32, 50));
        s.add(new Scene("b05-send-first", FIRST).hud().set(p -> { foe(p, 0, 8, false); look(p, 0, 1.2, 8); }).hold(step, 16).shoot(8, 14, 18, 22, 28));
        s.add(new Scene("b06-off-shoulders", low).tap(-1, step).at(-3, p -> Casts.launch(p, new Vec3(0, .5, 0))).shoot(0, 1, 2, 4, 7, 12, 20));
        s.add(new Scene("b07-shoulder-first", SIDE).set(p -> foe(p, 0, 6, false)).at(-1, p -> p.setSprinting(true)).tap(step).shoot(1, 3, 5, 7, 10, 14, 20));
        s.add(new Scene("b08-sit", low).at(-1, p -> p.setShiftKeyDown(true)).tap(step).at(3, p -> p.setShiftKeyDown(false)).shoot(3, 6, 10, 20, 40));
        // All Together
        s.add(new Scene("c01-together", beside).with(20).set(p -> { foe(p, 0, 2.6, false); DuplicationPreviewLink.out(p, 3); }).tap(24, all).shoot(20, 26, 28, 30, 32, 33, 34, 35, 36, 38, 41, 46, 52));
        s.add(new Scene("c02-together-high", high).time(DUSK).with(30).set(p -> { foe(p, 0, 3, false); DuplicationPreviewLink.out(p, 4); }).tap(24, all).shoot(28, 33, 35, 37, 42));
        s.add(new Scene("c03-together-first", FIRST).hud().with(20).set(p -> { foe(p, 0, 2.6, false); DuplicationPreviewLink.out(p, 3); }).tap(24, all).shoot(20, 27, 31, 34, 36, 40));
        s.add(new Scene("c04-alone", beside).set(p -> foe(p, 0, 2.6, false)).tap(all).shoot(2, 5, 8, 10, 11, 13, 16, 20));
        s.add(new Scene("c05-lift", beside).with(20).set(p -> { foe(p, 0, 2.4, false); DuplicationPreviewLink.out(p, 3); }).at(20, p -> press(p, "lift", all)).at(64, p -> release(p, all)).shoot(24, 28, 31, 34, 44, 60, 66, 70, 76));
        s.add(new Scene("c06-stairs", SIDE).with(20).set(p -> foe(p, 0, 5, false)).at(-2, p -> Casts.launch(p, new Vec3(0, .5, 0))).tap(all).shoot(1, 3, 5, 8, 11, 14, 18, 24));
        s.add(new Scene("c07-shoulders", SIDE).with(20).set(p -> { foe(p, 0, 5, false); foe(p, 1.5, 6, false); }).at(-1, p -> p.setSprinting(true)).tap(all).shoot(2, 4, 6, 8, 11, 15, 20));
        s.add(new Scene("c08-trip", beside).with(20).set(p -> foe(p, 0, 2.4, false)).at(-1, p -> p.setShiftKeyDown(true)).tap(all).at(3, p -> p.setShiftKeyDown(false)).shoot(2, 4, 6, 9, 12, 16, 22));
        // Change Places
        s.add(new Scene("d01-change", SIDE).with(20).set(p -> { DuplicationPreviewLink.post(p, anchor.add(0, 0, 6)); look(p, 0, 1.2, 6); }).tap(20, change).shoot(19, 21, 23, 25, 28, 34));
        s.add(new Scene("d02-change-first", FIRST).hud().with(20).set(p -> { DuplicationPreviewLink.post(p, anchor.add(0, 0, 6)); look(p, 0, 1.2, 6); }).tap(20, change).shoot(19, 20, 21, 22, 23, 24, 25, 26, 30));
        s.add(new Scene("d03-eyes", FIRST).hud().with(20).set(p -> { DuplicationPreviewLink.post(p, anchor.add(0, 0, 9)); look(p, 0, 1.2, 9); }).at(20, p -> press(p, "eyes", change)).at(60, p -> release(p, change)).shoot(26, 29, 31, 34, 50, 61, 63, 66));
        s.add(new Scene("d04-both-ways", high).with(20).at(-1, p -> p.setSprinting(true)).tap(change).at(24, p -> { CooldownService.clearAll(p); press(p, "both", change); release(p, change); }).walk(0, 24).shoot(3, 8, 14, 22, 26, 30));
        s.add(new Scene("d05-shuffle", high).with(30).set(p -> { foe(p, 0, 5, false); DuplicationPreviewLink.out(p, 4); }).at(22, p -> p.setShiftKeyDown(true)).tap(23, change).at(26, p -> p.setShiftKeyDown(false)).shoot(24, 26, 28, 30, 33, 38));
        // Fold In
        s.add(new Scene("e01-fold", low).with(30).set(p -> DuplicationPreviewLink.out(p, 3)).tap(20, fold).shoot(20, 21, 22, 23, 24, 26, 28, 30, 34));
        s.add(new Scene("e02-through", beside).with(20).set(p -> { foe(p, 0, 3, false); DuplicationPreviewLink.post(p, anchor.add(0, 0, 6)); }).tap(20, fold).shoot(20, 22, 24, 26, 29, 34));
        s.add(new Scene("e03-fold-first", FIRST).hud().with(20).set(p -> { DuplicationPreviewLink.post(p, anchor.add(0, 0, 4)); }).tap(20, fold).shoot(20, 22, 24, 26, 29, 34));
        // Scatter
        s.add(new Scene("f01-scatter", FAR).with(10).set(p -> { foe(p, 1, 9, false); foe(p, -2, 10, false); DuplicationPreviewLink.post(p, anchor.add(0, 0, 8)); look(p, 0, 1.2, 8); }).tap(20, scatter).shoot(20, 21, 22, 23, 24, 26, 28, 32, 40, 43, 46, 50));
        s.add(new Scene("f02-scatter-near", Lens.still(-5, 3, 2.5, 0, .9, 8)).time(DUSK).with(10).set(p -> { foe(p, 1, 9, false); DuplicationPreviewLink.post(p, anchor.add(0, 0, 8)); look(p, 0, 1.2, 8); }).tap(20, scatter).shoot(22, 24, 27, 32, 42, 46));
        s.add(new Scene("f03-net", low).with(10).at(-3, p -> Casts.launch(p, new Vec3(0, .9, 0))).tap(scatter).shoot(1, 3, 6, 10, 16, 30, 60, 84, 88));
        s.add(new Scene("f04-row", WIDE).with(10).set(p -> foe(p, 0, 7, false)).at(-1, p -> p.setSprinting(true)).tap(scatter).shoot(1, 3, 6, 9, 12, 15, 18, 22));
        s.add(new Scene("f05-scatter-first", FIRST).hud().with(10).set(p -> { foe(p, 0, 8, false); DuplicationPreviewLink.post(p, anchor.add(0, 0, 6)); look(p, 0, 1.2, 6); }).tap(20, scatter).shoot(21, 24, 28, 36, 44));
        // A Full House, and the price of it
        Consumer<ServerPlayer> crowded = p -> { charge(p); foe(p, 0, 6, false); foe(p, 3, 7, false); DuplicationPreviewLink.out(p, 1); };
        s.add(new Scene("g01-house", FAR).with(20).set(crowded).at(14, p -> both(p, step, all)).at(80, DuplicationPreviewLink::home).shoot(16, 20, 26, 32, 40, 60, 78, 81, 84, 88, 94, 104, 130));
        s.add(new Scene("g02-house-near", Lens.still(-6, 3.4, -5, 0, 1, 1)).time(NIGHT).with(20).set(crowded).at(14, p -> both(p, step, all)).at(50, p -> { CooldownService.clearAll(p); press(p, "house-blow", all); release(p, all); }).shoot(30, 48, 58, 61, 64));
        s.add(new Scene("g03-house-first", FIRST).hud().with(20).set(crowded).at(14, p -> both(p, step, all)).at(80, DuplicationPreviewLink::home).shoot(18, 30, 60, 84, 90, 110));
        s.add(new Scene("g04-beside", CLOSE).with(20).set(crowded).at(14, p -> both(p, step, all)).at(30, DuplicationPreviewLink::home).walk(50, 70).shoot(40, 46, 52, 60));
        // Hurt
        s.add(new Scene("h01-struck", low).with(20).set(p -> { foe(p, 0, 5, false); DuplicationPreviewLink.out(p, 2); }).at(20, p -> DuplicationPreviewLink.hurt(p, 0, (LivingEntity) ACTORS.getFirst(), 3)).at(34, p -> DuplicationPreviewLink.hurt(p, 0, (LivingEntity) ACTORS.getFirst(), 60)).shoot(21, 24, 28, 35, 37, 40, 44, 50, 56));
        // The style
        s.add(new Scene("k01-style", beside).with(20).set(p -> { foe(p, 0, 2.6, false); DuplicationPreviewLink.out(p, 2); }).at(20, NewPowersPreview::strike).at(29, NewPowersPreview::strike).at(38, NewPowersPreview::strike).at(47, NewPowersPreview::strike).at(56, NewPowersPreview::strike).shoot(21, 23, 26, 30, 32, 39, 41, 44, 48, 50, 53, 57, 59, 62, 66));
        s.add(new Scene("k02-style-first", FIRST).hud().with(20).set(p -> foe(p, 0, 2.6, false)).at(0, NewPowersPreview::strike).at(9, NewPowersPreview::strike).at(18, NewPowersPreview::strike).at(27, NewPowersPreview::strike).at(36, NewPowersPreview::strike).shoot(1, 3, 10, 12, 19, 21, 28, 30, 37, 39, 42));
        s.add(new Scene("k03-dodge", beside).with(10).set(p -> foe(p, 0, 3, false)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.LEFT)).at(20, p -> FightingStyles.dodge(p, FightingStyles.Dodge.BACK)).shoot(1, 3, 6, 10, 21, 23, 26, 30));
        // Getting around
        s.add(new Scene("m01-leg-up", low).at(0, Soaring::toggle).shoot(1, 3, 5, 7, 10, 16));
        s.add(new Scene("m02-ladder", Lens.still(-6, 4.6, -4, 0, 4.4, .6)).with(10).set(p -> { for (int x = -2; x <= 2; x++) for (int y = 0; y < 12; y++) block(p, x, y, 1, net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState()); }).walk(0, 70).shoot(6, 14, 18, 22, 26, 30, 34, 40, 50, 60, 70));
        s.add(new Scene("m03-bridge", Lens.still(-9, 7, 6, 0, 3.4, 6)).with(20).set(p -> { for (int x = -1; x <= 1; x++) for (int z = -2; z <= 1; z++) block(p, x, 3, z, net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState()); for (int x = -1; x <= 1; x++) for (int z = 10; z <= 13; z++) block(p, x, 3, z, net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ.defaultBlockState()); p.teleportTo(p.serverLevel(), anchor.x, anchor.y + 4, anchor.z - 1, 0, 0); }).run(0, 60).shoot(6, 10, 14, 18, 24, 30, 40, 60, 90, 100, 106));
        s.add(new Scene("m04-leapfrog", Lens.still(-14, 5, 10, 0, 1, 10)).with(20).run(0, 60).jump(22).shoot(20, 23, 25, 28, 32, 36, 42));
        // The skills
        s.add(new Scene("n01-shield-wall", FRONT).with(20, "duplication_shield_wall").set(p -> { DuplicationPreviewLink.out(p, 3); foe(p, 0, 8, false); }).tap(20, "duplication_shield_wall").shoot(22, 25, 30, 60, 140, 144, 148));
        s.add(new Scene("n02-heave", beside).with(20, "duplication_heave").set(p -> { DuplicationPreviewLink.out(p, 2); foe(p, 0, 2.4, false); }).tap(20, all).shoot(22, 26, 30, 34, 40, 50, 60, 70, 76, 80, 84, 88, 94));
        s.add(new Scene("n03-chain", FAR).with(30, "duplication_chain_reaction").set(p -> { foe(p, 0, 7, false); foe(p, 4, 5, false); foe(p, -5, 4, false); }).tap("duplication_chain_reaction").shoot(2, 6, 10, 15, 20, 26, 32, 40, 48, 56, 62, 66, 68, 72, 78));
        s.add(new Scene("n04-chain-top", Lens.still(-9, 14, -9, 0, 0, 0)).time(NIGHT).with(30, "duplication_chain_reaction").tap("duplication_chain_reaction").shoot(14, 28, 40, 52, 64, 70));
        s.add(new Scene("n05-chain-first", FIRST).hud().with(30, "duplication_chain_reaction").set(p -> foe(p, 0, 7, false)).tap("duplication_chain_reaction").shoot(6, 16, 30, 46, 60, 70));
        s.add(new Scene("n06-as-one", beside).with(30, "duplication_as_one").set(p -> { foe(p, 0, 2.6, false); DuplicationPreviewLink.out(p, 4); }).tap(24, all).shoot(33, 36, 39, 42, 46, 52, 60));
        s.add(new Scene("n07-doubling", Lens.still(-15, 9, -7, 0, 0, 9)).with(30, "duplication_doubling").set(p -> { foe(p, 0, 12, false); foe(p, 4, 14, false); foe(p, -5, 16, false); }).tap("duplication_doubling").shoot(2, 5, 8, 14, 20, 26, 32, 37, 42, 48, 54, 60, 66, 72, 80, 90, 98));
        s.add(new Scene("n08-doubling-front", Lens.still(-7, 3, 26, 0, 1, 6)).time(DUSK).with(30, "duplication_doubling").set(p -> foe(p, 0, 12, false)).tap("duplication_doubling").shoot(20, 34, 40, 46, 52));
        s.add(new Scene("n09-doubling-first", FIRST).hud().with(30, "duplication_doubling").set(p -> foe(p, 0, 12, false)).tap("duplication_doubling").shoot(6, 20, 34, 46, 60, 80));
        s.add(new Scene("n10-two-places", high).with(30, "duplication_two_places").set(p -> { foe(p, 0, 7, false); foe(p, 2, 6, false); DuplicationPreviewLink.post(p, anchor.add(0, 0, 5)); look(p, 0, 1.2, 6); }).shoot(20, 30, 40, 52, 64, 80));
        s.add(new Scene("n11-everybody-now", high).with(30, "duplication_everybody_now").set(p -> { wolf(p, 2, 3); wolf(p, -2, 3); foe(p, 0, 4, false); }).tap("duplication_everybody_now").shoot(3, 8, 14, 20, 28));
        s.add(new Scene("n12-take-it", low).with(20, "duplication_take_it").set(p -> { wolf(p, 0, 3); look(p, 0, .5, 3); }).tap("duplication_take_it").shoot(3, 8, 14, 30));
        s.add(new Scene("n13-clap", beside).with(20, "duplication_clap").set(p -> { foe(p, 0, 3, false); foe(p, 1, 4, false); DuplicationPreviewLink.out(p, 1); }).tap(16, fold).shoot(18, 22, 26, 30, 34));
        s.add(new Scene("n14-even-shares", low).with(20, "duplication_even_shares").set(p -> { foe(p, 0, 6, false); DuplicationPreviewLink.out(p, 2); }).at(16, p -> DuplicationPreviewLink.hurt(p, 0, (LivingEntity) ACTORS.getFirst(), 4)).tap(20, "duplication_even_shares").shoot(18, 22, 26, 30, 36));
        s.add(new Scene("n15-homecoming", FAR).with(20, "duplication_homecoming").set(p -> { DuplicationPreviewLink.post(p, anchor.add(4, 0, 9)); }).at(18, p -> DuplicationPreviewLink.out(p, 1)).tap(30, fold).shoot(32, 36, 40, 46, 54));
        s.add(new Scene("n16-mind-elsewhere", beside).with(20, "duplication_mind_elsewhere").set(p -> { DuplicationPreviewLink.post(p, anchor.add(-1.6, 0, 9)); look(p, 0, 1.2, 1.8); foe(p, 0, 1.8, false); }).at(12, NewPowersPreview::strike).at(17, p -> look(p, -1.6, 1.2, 9)).tap(20, change).shoot(14, 19, 24, 30, 36, 42, 52, 60));
        s.add(new Scene("n17-facing-wrong", beside).with(20, "duplication_facing_wrong").set(p -> { foe(p, 0, 2.6, false); DuplicationPreviewLink.out(p, 1); }).tap(16, all).shoot(18, 22, 26, 32));
        s.add(new Scene("n18-eyes-back", FIRST).hud().with(20, "duplication_eyes_in_the_back").set(p -> { DuplicationPreviewLink.out(p, 1); foe(p, 1, -4, false); foe(p, -5, -2, false); }).shoot(20, 30));
        // The Supers
        s.add(new Scene("u01-pile-on", Lens.still(-8, 4.5, 1.5, 0, 1, 7)).with(20).set(p -> foe(p, 0, 7, false)).at(0, p -> ultimate(p, "duplication_pile_on")).shoot(6, 12, 16, 20, 26, 34, 42, 50, 58, 62, 66, 70, 76, 80, 84, 88, 94, 100));
        s.add(new Scene("u02-pile-first", FIRST).hud().with(20).set(p -> foe(p, 0, 7, false)).at(0, p -> ultimate(p, "duplication_pile_on")).shoot(10, 24, 40, 60, 66, 80, 90));
        s.add(new Scene("u03-pile-night", Lens.still(-8, 4.5, 1.5, 0, 1, 7)).time(NIGHT).with(20).set(p -> foe(p, 0, 7, false)).at(0, p -> ultimate(p, "duplication_pile_on")).shoot(30, 60, 80));
        s.add(new Scene("u04-arm-in-arm", Lens.still(-9, 6, -3, 0, 1, 0)).with(20).set(p -> { wolf(p, 1.2, 1); foe(p, 0, 9, false); }).at(0, p -> ultimate(p, "duplication_arm_in_arm")).at(40, p -> arrow(p, 0, 9)).shoot(3, 6, 9, 12, 16, 30, 43, 45, 48, 52, 100, 174, 178));
        s.add(new Scene("u05-arm-first", FIRST).hud().time(DUSK).with(20).set(p -> { wolf(p, 1.2, 1); foe(p, 0, 9, false); }).at(0, p -> ultimate(p, "duplication_arm_in_arm")).shoot(6, 14, 40));
        s.add(new Scene("u06-plus-one", beside).with(20).set(p -> wolf(p, 1.5, 3)).at(0, p -> ultimate(p, "duplication_plus_one")).shoot(3, 6, 10, 20, 60, 236, 241, 246));
        return s;
    }

    private static List<Scene> entropy() {
        String print = "entropy_handprint", hand = "entropy_bare_hand", give = "entropy_give_way", pass = "entropy_hand_it_on", ground = "entropy_old_ground";
        // Close enough to see the age itself, on the foe and on the hands.
        Lens near = Lens.still(-4.1, 1.8, 1.2, 0, 1, 1.15), hands = Lens.still(-1.45, 1.4, 1.35, 0, 1, .1), low = Lens.still(-7.5, 4.2, .4, 0, .3, 4.6), wall = Lens.still(-5.5, 2.4, -.6, 0, 1.4, 3.6), over = Lens.still(-7, 10.5, -1.5, 0, 0, 6);
        // The whole of both of them, from the side.
        Lens beside = Lens.still(-5.2, 1.9, 1.5, 0, 1.05, 1.6);
        List<Scene> s = new ArrayList<>();
        // The arms, at every growth
        s.add(new Scene("a01-arms-1", hands).with(1).shoot(6));
        s.add(new Scene("a02-arms-10", hands).with(10).shoot(6));
        s.add(new Scene("a03-arms-20", hands).with(20).shoot(6));
        s.add(new Scene("a04-arms-30", hands).with(30).shoot(6));
        s.add(new Scene("a05-arms-night", hands).time(NIGHT).with(30).shoot(6));
        s.add(new Scene("a06-arms-empty", hands).with(30).set(p -> com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.streaks(p, 0)).shoot(6));
        s.add(new Scene("a07-hud", BACK).time(DUSK).hud().with(20).set(p -> armed(p, 1, 5)).shoot(6));
        s.add(new Scene("a08-first", FIRST).hud().with(30).set(p -> armed(p, 0, 5)).shoot(6));
        // Handprint: the edge itself, from the touch to the last place
        s.add(new Scene("b01-print", near).with(16).set(p -> { armed(p, 0, 2.2); look(p, 0, 1.15, 2.2); }).tap(print).shoot(2, 4, 6, 9, 16, 26, 40, 60, 90, 130));
        s.add(new Scene("b02-print-side", beside).set(p -> { armed(p, 0, 2.2); look(p, 0, 1.15, 2.2); }).tap(print).shoot(1, 3, 4, 6, 9, 14));
        s.add(new Scene("b03-print-night", near).time(NIGHT).set(p -> { armed(p, 0, 2.2); look(p, 0, 1.15, 2.2); }).tap(print).shoot(8, 30, 70));
        s.add(new Scene("b04-print-first", FIRST).hud().set(p -> { armed(p, 0, 2.4); look(p, 0, 1.15, 2.4); }).tap(print).shoot(2, 4, 7, 12, 30, 60));
        s.add(new Scene("b05-keep", near).set(p -> { foe(p, 0, 2, false); look(p, 0, 1.15, 2); }).hold(print, 40).shoot(10, 24, 38));
        s.add(new Scene("b06-vault", beside).set(p -> { armed(p, 0, 2.8); look(p, 0, 1.6, 2.8); }).at(-3, p -> Casts.launch(p, new Vec3(0, .45, .1))).tap(print).shoot(2, 4, 6, 9, 13));
        s.add(new Scene("b07-trail", Lens.still(-7, 2.8, 4, 0, 1, 4)).set(p -> { foe(p, 1, 3, false); foe(p, 1, 5, false); foe(p, 1, 7, false); }).at(0, p -> p.setSprinting(true)).walk(0, 24).tap(print).shoot(3, 7, 12, 18));
        s.add(new Scene("b08-ground-print", low).set(p -> { ground(p); look(p, 0, 0, 2); }).tap(print).shoot(5, 12, 24));
        // Bare Hand
        s.add(new Scene("c01-catch", beside).set(p -> armed(p, 0, 2)).tap(hand).at(4, p -> com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.blow(p, (LivingEntity) ACTORS.getFirst())).shoot(2, 4, 6, 8, 12, 18));
        s.add(new Scene("c02-catch-first", FIRST).hud().set(p -> armed(p, 0, 2)).tap(hand).at(4, p -> com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.blow(p, (LivingEntity) ACTORS.getFirst())).shoot(2, 5, 7, 11));
        s.add(new Scene("c03-palms", SIDE).set(p -> foe(p, 0, 11, false)).hold(hand, 44).at(14, p -> arrow(p, 0, 9)).at(20, p -> arrow(p, .4, 9)).shoot(12, 19, 21, 23, 25, 28, 34));
        s.add(new Scene("c04-palms-first", FIRST).hud().set(p -> foe(p, 0, 11, false)).hold(hand, 40).at(14, p -> arrow(p, 0, 9)).shoot(10, 20, 23, 26, 32));
        s.add(new Scene("c05-soften", beside).at(-5, p -> p.teleportTo(p.serverLevel(), anchor.x, anchor.y + 7, anchor.z, 0, 0)).tap(hand).shoot(2, 6, 9, 12, 16));
        // Give Way
        s.add(new Scene("d01-knock", near).set(p -> { armed(p, 0, 2); com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.old(p, (LivingEntity) ACTORS.getFirst()); look(p, 0, 1.15, 2); }).tap(give).shoot(-2, 1, 3, 5, 7, 10, 15, 24, 40));
        s.add(new Scene("d02-knock-side", beside).set(p -> { armed(p, 0, 2); com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.old(p, (LivingEntity) ACTORS.getFirst()); look(p, 0, 1.15, 2); }).tap(give).shoot(1, 3, 5, 8, 12, 20));
        s.add(new Scene("d03-knock-first", FIRST).hud().set(p -> { armed(p, 0, 2.2); com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.old(p, (LivingEntity) ACTORS.getFirst()); look(p, 0, 1.15, 2.2); }).tap(give).shoot(-2, 2, 4, 7, 12, 20));
        s.add(new Scene("d04-through", wall).set(p -> { house(p, 4); look(p, 0, 1.4, 4); }).at(0, p -> p.setSprinting(true)).walk(0, 14).tap(give).shoot(2, 3, 4, 5, 6, 8, 10, 14, 20, 30));
        s.add(new Scene("d05-wall-old", wall).set(p -> { house(p, 3); look(p, 0, 1.4, 3); }).tap(print).tap(24, give).shoot(6, 12, 22, 27, 32, 40));
        s.add(new Scene("d06-lean", beside).set(p -> { armed(p, 0, 1.8); foe(p, 0, 3, false); foe(p, 0, 4.2, false); com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.old(p, (LivingEntity) ACTORS.getFirst()); look(p, 0, 1.15, 1.8); }).hold(give, 46).shoot(4, 10, 20, 30, 40));
        s.add(new Scene("d07-stomp", low).set(p -> { ground(p); foe(p, 1, 3, false); foe(p, -1, 4, false); look(p, 0, 0, 4); }).tap(ground).at(40, p -> Casts.launch(p, new Vec3(0, .6, .2))).tap(46, give).shoot(38, 50, 56, 62, 72, 90));
        s.add(new Scene("d08-hook", beside).set(p -> { armed(p, 0, 2); com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.old(p, (LivingEntity) ACTORS.getFirst()); look(p, 0, 1.15, 2); }).at(-1, p -> p.setShiftKeyDown(true)).tap(give).at(3, p -> p.setShiftKeyDown(false)).shoot(2, 5, 8, 14));
        // Hand It On
        s.add(new Scene("e01-throw", SIDE).set(p -> { armed(p, 0, 7); look(p, 0, 1.2, 7); }).tap(pass).shoot(2, 5, 8, 9, 10, 12, 16, 24));
        s.add(new Scene("e02-throw-first", FIRST).hud().set(p -> { armed(p, 0, 7); look(p, 0, 1.2, 7); }).tap(pass).shoot(3, 6, 9, 12, 18));
        s.add(new Scene("e03-walk", SIDE).set(p -> { foe(p, 0, 1.8, false); foe(p, 0, 6, false); foe(p, .8, 7, false); look(p, 0, 1.2, 2); }).hold(pass, 50).walk(8, 46).shoot(10, 24, 40, 50));
        s.add(new Scene("e04-scatter", WIDE).set(p -> { foe(p, 0, 4, false); foe(p, 2, 5, false); foe(p, -2, 5, false); look(p, 0, 0, 5); }).at(-5, p -> Casts.launch(p, new Vec3(0, .8, 0))).tap(pass).shoot(2, 5, 8, 12, 20));
        s.add(new Scene("e05-shoulder", SIDE).set(p -> { foe(p, 0, 3, false); foe(p, 0, 5, false); }).at(0, p -> p.setSprinting(true)).tap(pass).shoot(3, 6, 9, 14));
        s.add(new Scene("e06-take", beside).with(16).set(p -> { foe(p, 0, 2.4, false); com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.old(p, (LivingEntity) ACTORS.getFirst()); com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.streaks(p, 1); look(p, 0, 1.15, 2.4); }).at(-1, p -> p.setShiftKeyDown(true)).tap(pass).at(3, p -> p.setShiftKeyDown(false)).shoot(3, 8, 12, 18));
        // Old Ground
        s.add(new Scene("f01-fan", low).with(12).set(p -> { ground(p); foe(p, 0, 5, false); look(p, 0, .4, 5); }).tap(ground).shoot(3, 8, 14, 22, 34, 60, 90));
        s.add(new Scene("f02-fan-over", over).with(12).set(p -> look(p, 0, .4, 6)).tap(ground).shoot(6, 14, 26, 40));
        s.add(new Scene("f03-ring", over).with(12).set(p -> look(p, 0, .4, 6)).hold(ground, 50).shoot(12, 26, 46));
        s.add(new Scene("f04-fan-night", low).time(NIGHT).with(12).set(p -> { ground(p); look(p, 0, .4, 5); }).tap(ground).shoot(14, 34));
        s.add(new Scene("f05-first", FIRST).hud().with(12).set(p -> { foe(p, 0, 5, false); look(p, 0, .8, 5); }).tap(ground).shoot(3, 8, 16, 30));
        s.add(new Scene("f06-land", low).with(12).at(-8, p -> Casts.launch(p, new Vec3(0, .7, 0))).tap(ground).shoot(4, 10, 16, 24, 40, 70));
        s.add(new Scene("f07-road", over).with(22).set(p -> look(p, 0, 1.4, 8)).at(0, p -> p.setSprinting(true)).walk(0, 24).tap(ground).shoot(6, 14, 28));
        // The tree's own moves
        s.add(new Scene("g01-scrap", hands).with(12, "entropy_scrap").set(p -> spoils(p)).tap("entropy_scrap").shoot(6, 12, 18, 30));
        s.add(new Scene("g02-scrap-first", FIRST).hud().with(12, "entropy_scrap").set(p -> spoils(p)).tap("entropy_scrap").shoot(6, 12, 24));
        s.add(new Scene("g03-scrap-cut", beside).time(DUSK).with(12, "entropy_scrap").set(p -> { spoils(p); foe(p, 0, 2.4, false); }).tap("entropy_scrap").at(26, NewPowersPreview::strike).at(36, NewPowersPreview::strike).shoot(24, 28, 30, 38, 41));
        s.add(new Scene("g04-thin-wall", FIRST).hud().with(12, "entropy_thin_walls").set(p -> { house(p, 3); foe(p, 1, 7, false); foe(p, -1, 9, false); look(p, 0, 1.4, 3); }).tap("entropy_thin_walls").shoot(6, 14, 30, 60));
        s.add(new Scene("g05-thin-wall-side", wall).with(12, "entropy_thin_walls").set(p -> { house(p, 3); look(p, 0, 1.4, 3); }).tap("entropy_thin_walls").shoot(8, 30));
        s.add(new Scene("g06-undercut-tree", Lens.still(-14, 5, 6, 0, 3, 7)).with(12, "entropy_undercut").set(p -> { tree(p, 0, 3); foe(p, 0, 7, false); look(p, 0, .5, 3); }).tap("entropy_undercut").shoot(4, 10, 16, 22, 28, 32, 36, 44, 60));
        s.add(new Scene("g07-undercut-pillar", Lens.still(-14, 5, 6, 0, 3, 7)).time(DUSK).with(12, "entropy_undercut").set(p -> { for (int y = 0; y < 8; y++) { block(p, 0, y, 3, net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState()); block(p, 1, y, 3, net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState()); } foe(p, .5, 8, false); look(p, .2, .5, 3); }).tap("entropy_undercut").shoot(8, 18, 24, 28, 34, 44));
        s.add(new Scene("g08-good-soil", low).with(12, "entropy_good_soil").set(p -> { spoils(p); wolf(p, 1.5, 3); look(p, 0, 0, 3); }).tap("entropy_good_soil").shoot(8, 20, 40, 70, 120, 190));
        s.add(new Scene("g09-carrier", beside).with(16, "entropy_carrier").set(p -> { foe(p, 0, 2.4, false); foe(p, 1.5, 4, false); look(p, 0, 1.15, 2.4); }).tap("entropy_carrier").shoot(4, 10, 32, 36, 40, 46, 60, 80));
        s.add(new Scene("g10-ashfall", FAR).with(22, "entropy_ashfall").set(p -> { foe(p, 0, 7, false); foe(p, 3, 8, false); foe(p, -2, 9, false); look(p, 0, 0, 8); }).tap("entropy_ashfall").shoot(5, 14, 30, 70, 140));
        s.add(new Scene("g11-ashfall-first", FIRST).hud().with(22, "entropy_ashfall").set(p -> { foe(p, 0, 7, false); look(p, 0, .6, 7); }).tap("entropy_ashfall").shoot(8, 40, 90));
        // Signatures
        s.add(new Scene("h01-taken-apart", near).with(12, "entropy_taken_apart").set(p -> { armed(p, 0, 2); look(p, 0, 1.15, 2); }).tap("entropy_taken_apart").at(30, p -> com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.blow(p, (LivingEntity) ACTORS.getFirst())).shoot(4, 10, 20, 33, 38, 60, 100, 125));
        s.add(new Scene("h02-taken-first", FIRST).hud().with(12, "entropy_taken_apart").set(p -> { armed(p, 0, 2); look(p, 0, 1.15, 2); }).tap("entropy_taken_apart").shoot(4, 10, 24));
        s.add(new Scene("h03-handful", Lens.still(-13, 12, -1, 0, 0, 9)).with(26, "entropy_handful").set(p -> { foe(p, 0, 9, false); foe(p, 2, 8, false); foe(p, -3, 10, false); look(p, 0, 0, 9); }).tap("entropy_handful").shoot(6, 14, 24, 33, 36, 42, 60, 98, 102, 108, 120, 150));
        s.add(new Scene("h04-handful-first", FIRST).hud().with(26, "entropy_handful").set(p -> { foe(p, 0, 9, false); look(p, 0, .4, 9); }).tap("entropy_handful").shoot(6, 16, 28, 36, 60, 100, 110));
        s.add(new Scene("h05-handful-side", FAR).time(DUSK).with(26, "entropy_handful").set(p -> { foe(p, 0, 9, false); foe(p, 2, 8, false); look(p, 0, 0, 9); }).tap("entropy_handful").shoot(20, 36, 60, 102, 110));
        // Gone Grey, giving it away, and the price
        s.add(new Scene("j01-gone-grey", FRONT).with(20).at(0, p -> both(p, print, hand)).shoot(-2, 2, 5, 9, 16, 30));
        s.add(new Scene("j02-gone-grey-hud", BACK).time(DUSK).hud().with(20).set(p -> foe(p, 0, 6, false)).at(0, p -> both(p, print, hand)).walk(10, 40).shoot(8, 30, 44));
        s.add(new Scene("j03-given", beside).with(20).set(p -> { foe(p, 0, 2, false); look(p, 0, 1.15, 2); }).at(0, p -> both(p, print, hand)).at(24, p -> { CooldownService.clearAll(p); both(p, print, hand); }).shoot(22, 26, 30, 33, 38, 50, 70));
        s.add(new Scene("j04-worn", FRONT).with(20).set(p -> com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.wear(p)).shoot(6, 30));
        s.add(new Scene("j05-worn-first", FIRST).hud().with(20).set(p -> { foe(p, 0, 5, false); com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.wear(p); }).shoot(6, 30));
        s.add(new Scene("j06-grey-first", FIRST).hud().with(20).at(0, p -> both(p, print, hand)).shoot(3, 7, 14, 40));
        // Supers
        s.add(new Scene("k01-everything", FAR).with(20).set(p -> { foe(p, 0, 7, false); foe(p, 4, 10, false); tree(p, -4, 9); }).at(0, p -> ultimate(p, "entropy_everything_goes")).shoot(8, 16, 26, 40, 50, 58, 66, 76, 86, 100));
        s.add(new Scene("k02-everything-first", FIRST).hud().with(20).set(p -> { foe(p, 0, 7, false); foe(p, 4, 10, false); tree(p, -4, 9); }).at(0, p -> ultimate(p, "entropy_everything_goes")).shoot(6, 20, 40, 60, 80));
        s.add(new Scene("k03-everything-night", FAR).time(NIGHT).with(20).set(p -> foe(p, 0, 7, false)).at(0, p -> ultimate(p, "entropy_everything_goes")).shoot(24, 44, 64));
        s.add(new Scene("k04-nothing-lands", FAR).with(20).set(p -> foe(p, 0, 15, false)).at(0, p -> ultimate(p, "entropy_nothing_lands")).at(40, p -> arrow(p, 0, 14)).at(44, p -> arrow(p, 1, 14)).shoot(10, 30, 43, 46, 50, 90));
        s.add(new Scene("k05-nothing-first", FIRST).hud().time(DUSK).with(20).set(p -> foe(p, 0, 15, false)).at(0, p -> ultimate(p, "entropy_nothing_lands")).at(40, p -> arrow(p, 0, 14)).shoot(12, 30, 44, 60));
        Scene ring = new Scene("k07-nothing-walks", FAR).time(NIGHT).with(20).set(p -> { foe(p, 0, 15, false); house(p, 11); }).at(0, p -> ultimate(p, "entropy_nothing_lands"));
        for (int i = 20; i < 70; i++) ring.at(i, p -> p.teleportTo(p.getX() - .16, p.getY(), p.getZ()));
        s.add(ring.shoot(18, 40, 68, 176, 186, 196));
        s.add(new Scene("k06-good-as-new", SIDE).with(20).set(p -> { wolf(p, 2, 3); wolf(p, -2, 4); foe(p, 0, 7, false); ((LivingEntity) ACTORS.getFirst()).setHealth(3); look(p, 0, 1.2, 7); }).at(0, p -> ultimate(p, "entropy_good_as_new")).shoot(6, 16, 26, 40, 50, 55, 60, 70));
        // Open Hand
        s.add(new Scene("l01-style", beside).set(p -> armed(p, 0, 2.4)).at(0, NewPowersPreview::strike).at(9, NewPowersPreview::strike).at(18, NewPowersPreview::strike).at(27, NewPowersPreview::strike).at(36, NewPowersPreview::strike).shoot(2, 4, 11, 13, 20, 22, 29, 31, 38, 41));
        s.add(new Scene("l02-dodge-in", beside).set(p -> armed(p, 0, 3)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.FORWARD)).shoot(2, 5, 9));
        s.add(new Scene("l03-style-first", FIRST).hud().set(p -> armed(p, 0, 2.4)).at(0, NewPowersPreview::strike).at(9, NewPowersPreview::strike).at(18, NewPowersPreview::strike).shoot(2, 4, 11, 13, 20, 23));
        // Ash, and what stands after
        s.add(new Scene("m01-ash", near).with(20).set(p -> armed(p, 0, 2.4)).at(0, p -> com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.ash(p, (LivingEntity) ACTORS.getFirst())).shoot(1, 4, 8, 12, 18, 24, 30, 36, 44, 58));
        s.add(new Scene("m02-whats-left", beside).with(28, "entropy_whats_left").set(p -> { foe(p, 0, 2.6, false); foe(p, 0, 5, false); look(p, 0, 1.15, 2.6); }).at(0, p -> com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.ash(p, (LivingEntity) ACTORS.getFirst())).tap(50, give).shoot(6, 20, 45, 54, 60, 66, 72, 78, 90));
        s.add(new Scene("m03-ash-night", near).time(NIGHT).set(p -> foe(p, 0, 2.4, false)).at(0, p -> com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.ash(p, (LivingEntity) ACTORS.getFirst())).shoot(8, 22, 34));
        s.add(new Scene("m04-statue", near).at(0, p -> com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.still(p)).shoot(8, 24, 40, 64));
        // What it looks like on everything: bodies, armour, tools, blocks
        Lens row = Lens.still(0, 2.6, -1, 0, 1, 6);
        s.add(new Scene("o01-bodies", row).with(20).set(NewPowersPreview::bodies).at(0, p -> ACTORS.forEach(e -> com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.print(p, (LivingEntity) e, 2))).shoot(-2, 20, 44, 80, 130));
        s.add(new Scene("o02-armour", row).with(20).set(NewPowersPreview::armours).at(0, p -> ACTORS.forEach(e -> com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.print(p, (LivingEntity) e, 2))).shoot(-2, 24, 60, 110));
        s.add(new Scene("o03-blocks", Lens.still(0, 5, -2, 0, .5, 6)).with(30, "entropy_even_gold").set(p -> { blocks(p); look(p, 0, .4, 7); }).tap(ground).shoot(-2, 12, 24, 40, 60));
        s.add(new Scene("o04-bodies-night", row).time(NIGHT).with(20).set(NewPowersPreview::bodies).at(0, p -> ACTORS.forEach(e -> com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.old(p, (LivingEntity) e))).shoot(20));
        return s;
    }
    private static List<Scene> mirage() {
        String wolf = "mirage_cry_wolf", clap = "mirage_come_true", front = "mirage_false_front", coat = "mirage_turncoat", tale = "mirage_tall_tale";
        Lens near = Lens.still(-4.1, 1.8, 1.2, 0, 1, 1.15), body = Lens.still(-2.1, 1.5, 1.9, 0, 1, .1), low = Lens.still(-7.5, 4.2, .4, 0, .3, 4.6), lies = Lens.still(-4.8, 2.2, 1.6, .3, .7, 4.8), tall = Lens.still(-19, 6, -3, 0, 4.4, 10),
                over = Lens.still(-8, 9, -2, 0, 0, 7);
        Consumer<ServerPlayer> crouch = p -> p.setShiftKeyDown(true), rise = p -> p.setShiftKeyDown(false), run = p -> p.setSprinting(true), up = p -> Casts.launch(p, new Vec3(0, .55, 0)),
                dodge = p -> FightingStyles.dodge(p, FightingStyles.Dodge.LEFT);
        Consumer<ServerPlayer> crowd = p -> { foe(p, .4, 7, false); foe(p, 2.2, 8.5, false); foe(p, -1.8, 8, false); look(p, 0, 0, 4.2); };
        List<Scene> s = new ArrayList<>();
        // Their own slices, at every growth; what it costs; the air off them
        s.add(new Scene("a01-body-1", body).with(1).shoot(6, 16, 26));
        s.add(new Scene("a02-body-10", body).with(10).shoot(6, 20));
        s.add(new Scene("a03-body-20", body).with(20).shoot(6, 20));
        s.add(new Scene("a04-body-30", Lens.still(-3.1, 2, 2.9, 0, 1.4, .1)).with(30).shoot(6, 20, 34));
        s.add(new Scene("a05-body-night", body).time(NIGHT).with(30).shoot(6));
        s.add(new Scene("a06-hud", BACK).time(DUSK).hud().with(20).set(crowd).tap(wolf).shoot(10, 40));
        s.add(new Scene("a07-first", FIRST).hud().with(20).set(crowd).shoot(6));
        s.add(new Scene("a08-awakens", Lens.still(-3.6, 2, 3.4, 0, 1.2, .8)).at(0, MiragePreviewLink::awaken).shoot(4, 12, 24, 40, 54));
        // Cry Wolf
        s.add(new Scene("b01-wolf", lies).set(crowd).tap(wolf).at(20, p -> MiragePreviewLink.believed(p, 1.2)).at(40, p -> MiragePreviewLink.believed(p, 2.2)).at(60, p -> MiragePreviewLink.believed(p, 3)).tap(80, clap).shoot(2, 5, 9, 16, 34, 54, 76, 82, 85, 88, 91, 95, 100, 108));
        s.add(new Scene("b02-wolf-first", FIRST).hud().set(crowd).tap(wolf).at(20, p -> MiragePreviewLink.believed(p, 3)).tap(44, clap).shoot(3, 7, 16, 40, 46, 50, 54, 60));
        s.add(new Scene("b03-wolf-night", lies).time(NIGHT).set(crowd).tap(wolf).at(12, p -> MiragePreviewLink.believed(p, 2)).tap(40, clap).shoot(8, 36, 46, 52));
        s.add(new Scene("b04-found", lies).set(crowd).tap(wolf).at(20, p -> MiragePreviewLink.believed(p, 1.5)).at(30, p -> MiragePreviewLink.touch(p, (LivingEntity) ACTORS.getFirst())).shoot(28, 32, 35, 39, 45, 52));
        s.add(new Scene("b05-pack", lies).with(12, "mirage_wolf_pack").set(crowd).tap(wolf).at(14, p -> MiragePreviewLink.believed(p, 2)).tap(40, clap).shoot(8, 34, 46, 52));
        s.add(new Scene("b06-big", lies).with(12, "mirage_big_bad_wolf").set(crowd).tap(wolf).at(14, p -> MiragePreviewLink.believed(p, 2.6)).tap(40, clap).shoot(8, 34, 46, 52));
        s.add(new Scene("b07-wings", Lens.still(-14, 3.5, 5, 0, 3, 6)).set(crowd).at(-3, up).tap(wolf).shoot(4, 10, 14, 17, 20, 26, 34));
        s.add(new Scene("b08-cattle", Lens.still(-9, 5, 10, 0, 0, 4)).set(crowd).at(0, run).run(0, 30).tap(wolf).shoot(4, 10, 18, 28, 40));
        s.add(new Scene("b09-hiss", lies).set(crowd).at(-1, crouch).tap(wolf).at(3, rise).at(16, p -> MiragePreviewLink.believed(p, 1)).tap(26, clap).shoot(4, 12, 28, 31, 34, 38, 46));
        s.add(new Scene("b10-snake", near).set(p -> { foe(p, 0, 2.8, false); foe(p, 2, 4, false); look(p, 0, 1, 2.8); }).at(-3, dodge).tap(wolf).at(12, p -> MiragePreviewLink.believed(p, 1.4)).tap(24, clap).shoot(4, 10, 20, 28, 32, 38));
        // False Front
        s.add(new Scene("c01-wall", Lens.still(-7, 3, 8.5, 0, 1.2, 4)).set(p -> { foe(p, 0, 10, false); look(p, 0, 0, 5); }).tap(front).at(20, p -> MiragePreviewLink.believed(p, 2)).tap(44, clap).shoot(2, 5, 9, 14, 40, 46, 49, 53, 58, 66));
        s.add(new Scene("c02-wall-mine", FIRST).hud().set(p -> { foe(p, 0, 10, false); look(p, 0, 0, 5); }).tap(front).shoot(3, 8, 20));
        s.add(new Scene("c03-long", Lens.still(-10, 7, 0, 0, .6, 5)).with(12, "mirage_long_front").set(p -> look(p, 0, 0, 5)).tap(front).shoot(8, 24));
        s.add(new Scene("c04-hill", lies).set(p -> { foe(p, 0, 8, false); look(p, 0, 0, 5); }).at(-3, up).tap(front).shoot(4, 10, 24));
        s.add(new Scene("c05-door", Lens.still(-6, 2.6, 0, 0, 1.2, 5)).set(p -> { house(p, 6); look(p, 0, 1, 6); }).at(0, run).tap(front).shoot(4, 10, 24));
        s.add(new Scene("c06-pit", low).set(p -> { foe(p, 0, 5, false); foe(p, 1.2, 5.6, false); look(p, 0, 0, 5); }).at(-1, crouch).tap(front).at(3, rise).at(16, p -> MiragePreviewLink.believed(p, 2)).tap(40, clap).shoot(3, 7, 12, 30, 42, 46, 50, 60, 76, 90));
        s.add(new Scene("c07-pit-over", over).set(p -> look(p, 0, 0, 6)).at(-1, crouch).tap(front).at(3, rise).shoot(12));
        s.add(new Scene("c08-pit-first", FIRST).hud().set(p -> { foe(p, 0, 5, false); look(p, 0, 0, 5); }).at(-1, crouch).tap(front).at(3, rise).shoot(5, 14, 30));
        // Turncoat
        Consumer<ServerPlayer> two = p -> { foe(p, -1, 4.4, false); foe(p, 1.2, 4.8, false); look(p, -1, 1.2, 4.4); };
        s.add(new Scene("d01-turncoat", Lens.still(-4.6, 2, 1.6, 0, 1, 4.4)).set(two).tap(coat).at(12, p -> MiragePreviewLink.believed(p, 2)).tap(34, clap).shoot(3, 7, 14, 28, 38, 41, 45, 52));
        s.add(new Scene("d02-turncoat-first", FIRST).hud().set(two).tap(coat).shoot(3, 8, 16));
        s.add(new Scene("d03-arrow", Lens.still(-6, 2.4, 1.6, 0, 1, 4.4)).set(two).at(-3, up).tap(coat).shoot(3, 6, 10, 16));
        // Tall Tale
        Consumer<ServerPlayer> far = p -> { foe(p, 0, 14, false); foe(p, 3, 15, false); foe(p, -3, 14, false); look(p, 0, 0, 13); };
        s.add(new Scene("e01-tale", tall).set(far).hold(tale, 70).at(14, p -> MiragePreviewLink.believed(p, 1)).at(30, p -> MiragePreviewLink.believed(p, 2)).at(48, p -> MiragePreviewLink.believed(p, 3)).shoot(3, 10, 24, 44, 60, 74, 82, 86, 89, 92, 97, 106));
        s.add(new Scene("e02-tale-first", FIRST).hud().set(far).hold(tale, 70).at(14, p -> MiragePreviewLink.believed(p, 1)).at(30, p -> MiragePreviewLink.believed(p, 3)).shoot(10, 24, 60, 86, 92, 100));
        s.add(new Scene("e03-tale-night", tall).time(NIGHT).set(far).tap(tale).at(4, p -> MiragePreviewLink.believed(p, 3)).tap(40, clap).shoot(30, 50, 56));
        s.add(new Scene("e04-long", Lens.still(-26, 8, -5, 0, 7, 12)).with(16, "mirage_long_story").set(far).tap(tale).at(4, p -> MiragePreviewLink.believed(p, 3)).shoot(30, 60));
        s.add(new Scene("e05-short", tall).with(16, "mirage_short_story").set(far).tap(tale).shoot(4, 10, 16, 20, 24, 30));
        s.add(new Scene("e06-hand", Lens.still(-9, 4, 2, 0, 2, 6)).set(crowd).at(-3, up).tap(tale).at(8, p -> MiragePreviewLink.believed(p, 2)).tap(26, clap).shoot(4, 12, 22, 30, 34, 38, 46));
        s.add(new Scene("e07-boot", Lens.still(-9, 5, 0, 0, 2, 4)).set(crowd).at(-3, dodge).tap(tale).shoot(3, 7, 11, 15, 22));
        // The tree's own, and both Signatures
        s.add(new Scene("f01-lava", Lens.still(-12, 7, -3, 0, 0, 6)).with(12, "mirage_the_floor_is_lava").set(p -> { crowd.accept(p); house(p, 11); }).tap("mirage_the_floor_is_lava").tap(80, "mirage_the_floor_is_lava").shoot(4, 12, 30, 70, 82, 86, 90, 98, 110));
        s.add(new Scene("f02-lava-first", FIRST).hud().with(12, "mirage_the_floor_is_lava").set(p -> { crowd.accept(p); house(p, 11); }).tap("mirage_the_floor_is_lava").shoot(8, 30));
        s.add(new Scene("f03-lava-night", Lens.still(-12, 7, -3, 0, 0, 6)).time(NIGHT).with(12, "mirage_the_floor_is_lava").set(crowd).tap("mirage_the_floor_is_lava").shoot(30));
        s.add(new Scene("f04-town", Lens.still(-24, 8, -8, 0, 8, 10)).with(26, "mirage_fata_morgana").set(p -> { house(p, 3); far.accept(p); }).tap("mirage_fata_morgana").at(20, p -> MiragePreviewLink.believed(p, 3)).tap(64, "mirage_fata_morgana").shoot(6, 16, 34, 60, 70, 78, 84, 88, 93, 102));
        s.add(new Scene("f05-town-first", FIRST).hud().with(26, "mirage_fata_morgana").set(p -> { far.accept(p); look(p, 0, 5, 13); }).tap("mirage_fata_morgana").at(20, p -> MiragePreviewLink.believed(p, 3)).tap(64, "mirage_fata_morgana").shoot(16, 50, 74, 84, 92));
        s.add(new Scene("f06-straight-face", near).with(12, "mirage_straight_face").set(p -> { foe(p, 0, 2, false); look(p, 0, 1.2, 2); }).hold("mirage_straight_face", 40).at(16, p -> p.hurt(p.damageSources().mobAttack((LivingEntity) ACTORS.getFirst()), 4)).shoot(6, 14, 17, 20, 24, 30));
        s.add(new Scene("f07-further", near).with(12, "mirage_further_than_you_look").set(p -> foe(p, 0, 3, false)).tap("mirage_further_than_you_look").at(16, p -> p.hurt(p.damageSources().mobAttack((LivingEntity) ACTORS.getFirst()), 4)).shoot(6, 14, 18, 22, 30));
        s.add(new Scene("f08-touch-it", lies).with(22, "mirage_go_on_touch_it").set(crowd).tap(wolf).tap(12, "mirage_go_on_touch_it").shoot(14, 18, 24, 34));
        s.add(new Scene("f09-blame", Lens.still(-4.6, 2, 1.6, 0, 1, 4.4)).with(12, "mirage_take_the_blame").set(two).at(-3, MiragePreviewLink::struck).tap("mirage_take_the_blame").shoot(4, 10, 20));
        s.add(new Scene("f10-vacant", Lens.still(-10, 5, -2, 0, 1, 7)).with(12, "mirage_vacant_lot").set(p -> { house(p, 5); look(p, 0, 1, 5); }).tap("mirage_vacant_lot").shoot(4, 12, 26, 44, 60));
        s.add(new Scene("f11-image", Lens.still(-10, 5, -2, 0, 1, 7)).with(12, "mirage_spitting_image").set(p -> { house(p, 5); look(p, 0, 1, 5); }).tap("mirage_spitting_image").shoot(4, 12, 26));
        // Footing lost: every way of it
        s.add(new Scene("g01-stumbles", near).set(p -> { foe(p, 0, 2.4, false); }).at(0, p -> MiragePreviewLink.show(p, Piece.MIR_STUMBLE, at(0), at(0).add(0, 0, -1), 1, one(0), 20)).shoot(2, 5, 9, 14, 20));
        s.add(new Scene("g02-flat", near).set(p -> { foe(p, 0, 2.4, false); }).at(0, p -> MiragePreviewLink.show(p, Piece.MIR_FLAT, at(0), at(0).add(0, 0, -1), 1, one(0), 30)).shoot(2, 5, 9, 14, 26, 32));
        s.add(new Scene("g03-doubts", near).set(p -> { foe(p, -.8, 2.4, false); foe(p, 1.4, 3, false); }).at(0, p -> { MiragePreviewLink.doubts(p, one(0)); MiragePreviewLink.givesUp(p, one(1)); }).shoot(5, 14, 24, 36, 60));
        // Heat, and Only Light
        s.add(new Scene("h01-heat", FRONT).with(20).at(-1, MiragePreviewLink::hot).at(0, p -> both(p, wolf, clap)).shoot(3, 7, 14, 24, 40));
        s.add(new Scene("h02-heat-lies", BACK).hud().with(20).set(crowd).at(-1, MiragePreviewLink::hot).at(0, p -> both(p, wolf, clap)).at(20, p -> CooldownService.clearAll(p)).tap(22, wolf).shoot(10, 24, 28, 32, 38));
        s.add(new Scene("h03-only-light", FRONT).hud().with(20).at(0, MiragePreviewLink::breaks).shoot(3, 8, 16, 34));
        s.add(new Scene("h04-light-first", FIRST).hud().with(20).set(crowd).at(0, MiragePreviewLink::breaks).shoot(4, 14, 30));
        // Supers
        s.add(new Scene("k01-nothing", Lens.still(-17, 9, -2, 0, 0, 8)).with(20).set(crowd).at(0, p -> ultimate(p, "mirage_nothing_under_them")).shoot(6, 16, 24, 32, 50, 80, 110, 118, 123, 127, 133, 142));
        s.add(new Scene("k02-nothing-first", FIRST).hud().with(20).set(crowd).at(0, p -> ultimate(p, "mirage_nothing_under_them")).shoot(10, 28, 60, 100, 124, 130));
        s.add(new Scene("k03-nothing-night", Lens.still(-17, 9, -2, 0, 0, 8)).time(NIGHT).with(20).set(crowd).at(0, p -> ultimate(p, "mirage_nothing_under_them")).shoot(50, 90));
        s.add(new Scene("k04-safe", Lens.still(-15, 7, 9, 0, 2, 0)).with(20).set(p -> foe(p, 0, 11, false)).at(0, p -> ultimate(p, "mirage_safe_as_houses")).at(50, p -> arrow(p, 0, 10)).shoot(4, 10, 16, 22, 34, 54, 57, 60, 212, 220, 228));
        s.add(new Scene("k05-safe-inside", FIRST).hud().with(20).set(p -> foe(p, 0, 11, false)).at(0, p -> ultimate(p, "mirage_safe_as_houses")).shoot(20, 40));
        s.add(new Scene("k06-fine", Lens.still(-6, 2.8, 5, 0, 1.2, 1)).with(20).set(p -> { com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink.friend(p, anchor.add(2, 0, 2)); foe(p, 0, 6, false); }).at(0, p -> ultimate(p, "mirage_youre_fine"))
                .at(40, p -> p.hurt(p.damageSources().mobAttack((LivingEntity) ACTORS.getFirst()), 6)).shoot(6, 14, 26, 42, 46, 54, 198, 204, 210, 216));
        // Misdirection
        s.add(new Scene("l01-style", Lens.still(-4.6, 1.8, 1.5, 0, 1.1, 1.3)).set(p -> foe(p, 0, 2.4, false)).at(0, NewPowersPreview::strike).at(9, NewPowersPreview::strike).at(18, NewPowersPreview::strike).at(27, NewPowersPreview::strike).at(36, NewPowersPreview::strike).at(45, NewPowersPreview::strike)
                .shoot(1, 3, 5, 8, 10, 12, 15, 19, 21, 24, 28, 30, 33, 37, 39, 42, 46, 48, 51, 54));
        s.add(new Scene("l02-style-first", FIRST).hud().set(p -> foe(p, 0, 2.4, false)).at(0, NewPowersPreview::strike).at(9, NewPowersPreview::strike).at(18, NewPowersPreview::strike).at(27, NewPowersPreview::strike).shoot(1, 3, 5, 10, 12, 19, 22, 28, 31));
        s.add(new Scene("l03-dodge", Lens.still(-10, 3.2, -1, 0, .8, -1)).set(p -> foe(p, 0, 3, false)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.BACK)).shoot(2, 4, 7, 11));
        s.add(new Scene("l04-feints", near).set(p -> { foe(p, 0, 2.4, false); look(p, 0, 1.2, 2.4); }).at(0, p -> MiragePreviewLink.feint(p, one(0), 0)).at(16, p -> MiragePreviewLink.feint(p, one(0), 1)).at(32, p -> MiragePreviewLink.feint(p, one(0), 3)).shoot(2, 4, 6, 9, 18, 21, 34, 37, 41));
        // Walking on nothing, and finds
        s.add(new Scene("m01-air", Lens.along(-6, 1.6, 2.4, 0, .6, .6)).with(12).set(p -> { for (int z = -1; z <= 1; z++) for (int x = -1; x <= 1; x++) for (int y = 0; y < 3; y++) block(p, x, y, z, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()); p.teleportTo(p.serverLevel(), anchor.x, anchor.y + 3, anchor.z, 0, 0); }).walk(4, 40).shoot(4, 12, 20, 30, 38));
        s.add(new Scene("m02-air-first", FIRST).hud().with(12).set(p -> { for (int z = -1; z <= 1; z++) for (int x = -1; x <= 1; x++) for (int y = 0; y < 3; y++) block(p, x, y, z, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()); p.teleportTo(p.serverLevel(), anchor.x, anchor.y + 3, anchor.z, 0, 30); }).walk(4, 30).shoot(20, 28));
        s.add(new Scene("m03-crow", Lens.still(-11, 2, -3, 4, 4.6, 0)).time(NIGHT).set(p -> { foe(p, EntityType.ZOMBIE, 5, 3, false); p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.EGG)); }).tap(wolf).shoot(10, 40, 90, 150, 198));
        s.add(new Scene("m04-reactions", near).set(p -> { foe(p, 0, 2.4, false); }).at(0, p -> { MiragePreviewLink.show(p, Piece.MIR_HAY, anchor.add(0, 0, 1.4), anchor.add(0, 1, 1.4), 1.4, null, 0); }).shoot(2, 8, 20, 44, 54, 62));
        // What a stranger is shown: told by somebody else, who is no friend
        for (boolean theirs : new boolean[]{true, false}) s.add(new Scene(theirs ? "n01-theirs" : "n02-mine", Lens.still(-5.5, 2.6, -1.5, .4, 1, 6)).with(12).set(p -> { if (theirs) stranger(p); }).at(2, p -> {
            ServerPlayer by = theirs ? Mates.one(0) : p;
            MiragePreviewLink.wolf(by, anchor.add(-1.5, 0, 4), 2); MiragePreviewLink.wolf(by, anchor.add(1.5, 0, 6), .4); MiragePreviewLink.giant(by, anchor.add(4, 0, 16), 180, 2.2);
        }).each(-9, 60, p -> { if (theirs) shimmers(Mates.one(0)); }).shoot(20, 40));
        s.add(new Scene("n03-theirs-true", Lens.still(-5.5, 2.6, -1.5, .4, 1, 6)).with(12).set(NewPowersPreview::stranger).at(2, p -> MiragePreviewLink.wolf(Mates.one(0), anchor.add(-1.5, 0, 4), 2)).at(20, p -> MiragePreviewLink.truth(Mates.one(0))).each(-9, 40, p -> shimmers(Mates.one(0))).shoot(16, 22, 26, 30));
        return s;
    }
    private static LivingEntity one(int i) { return (LivingEntity) ACTORS.get(i); }
    private static Vec3 at(int i) { return ACTORS.get(i).position(); }
    /** A Mirage who is nobody's friend, a little way behind what they tell. */
    private static void stranger(ServerPlayer p) { ServerPlayer mate = Mates.join(p, NewPowers.MIRAGE, anchor.add(2.4, 0, 9), 180, false); MiragePreviewLink.wield(mate, 20); }
    private static void shimmers(ServerPlayer mate) {
        int id = mate.getId();
        Minecraft.getInstance().execute(() -> com.jayptucker.heroesevolved.client.ClientReserves.update(new com.jayptucker.heroesevolved.network.ReserveStatePayload(id, "mirage", 5, 7, 2, 0, NewPowers.growth(20), 0, 0)));
    }
    /** Space-Time and Hiro's sword: the dial, the second taken, every press of the five moves, the cuts and everything in the tree. */
    private static List<Scene> time() {
        String fold = "time_blink", slow = "time_slow", rewind = "time_rewind", trade = "time_trade_places", other = "time_second_self";
        Lens behind = Lens.still(-1.7, 2.2, -3.1, 0, 1.25, 0), near = Lens.still(-4.4, 2, 2.2, 0, 1.1, 1.6), long_ = Lens.still(-11, 4.4, 5, 0, 1, 5), face = Lens.still(-2.2, 1.7, 3.4, 0, 1.2, 0);
        ArmPose[] chain = {ArmPose.KATANA_KESA, ArmPose.KATANA_KIRIAGE, ArmPose.KATANA_YOKO, ArmPose.KATANA_KARATAKE};
        List<Scene> s = new ArrayList<>();
        for (boolean night : new boolean[]{false, true}) {
            int at = night ? NIGHT : NOON; String n = night ? "-night" : "";
            s.add(new Scene("a01-dial" + n, behind).time(at).with(20).set(p -> TimePreviewLink.seconds(p, 9)).at(4, p -> TimePreviewLink.seconds(p, 1)).shoot(2, 6, 9, 14));
            s.add(new Scene("a02-thirteenth" + n, behind).time(at).with(20).set(p -> TimePreviewLink.seconds(p, 13)).shoot(4, 14));
            s.add(new Scene("b01-take" + n, near).time(at).with(20).set(p -> foe(p, 0, 2.4, false)).at(0, p -> TimePreviewLink.take(p, (LivingEntity) ACTORS.getFirst())).shoot(1, 3, 5, 8, 12, 17, 21, 24));
            s.add(new Scene("d01-slow" + n, long_).time(at).with(12).set(p -> { foe(p, 0, 6, false); foe(p, 3, 8, false); }).tap(slow).at(16, p -> arrow(p, 1, 11)).shoot(2, 5, 9, 14, 22, 34));
            s.add(new Scene("d05-freeze" + n, long_).time(at).with(12).set(p -> { TimePreviewLink.seconds(p, 6); foe(p, 0, 6, false); foe(p, 3, 8, false); arrow(p, 1.4, 9); }).at(2, TimePreviewLink::freeze).at(40, TimePreviewLink::go).shoot(3, 6, 10, 20, 38, 42, 46));
            s.add(new Scene("h01-cuts" + n, near).time(at).with(20).set(p -> { TimePreviewLink.sword(p); TimePreviewLink.seconds(p, 12); foe(p, 0, 2, false); })
                    .at(0, p -> TimePreviewLink.cut(p, chain[0])).at(12, p -> TimePreviewLink.cut(p, chain[1])).at(24, p -> TimePreviewLink.cut(p, chain[2])).at(36, p -> TimePreviewLink.cut(p, chain[3])).at(52, TimePreviewLink::away)
                    .shoot(3, 6, 10, 15, 18, 27, 30, 40, 46, 56, 60, 64, 66, 67, 68, 70, 73, 78));
        }
        s.add(new Scene("a03-dial-4", behind).with(1).set(p -> TimePreviewLink.seconds(p, 2)).shoot(8));
        s.add(new Scene("a04-dial-hud", BACK).time(DUSK).with(20).hud().set(p -> { TimePreviewLink.seconds(p, 7); foe(p, 1, 6, false); }).shoot(8));
        s.add(new Scene("a05-dial-sword", behind).with(20).set(p -> { TimePreviewLink.sword(p); TimePreviewLink.seconds(p, 12); }).shoot(8));
        s.add(new Scene("b02-take-first", FIRST).hud().with(20).set(p -> { TimePreviewLink.seconds(p, 3); foe(p, 0, 2.4, false); }).at(0, p -> TimePreviewLink.take(p, (LivingEntity) ACTORS.getFirst())).shoot(1, 3, 5, 8, 12, 20));
        s.add(new Scene("b03-give", near).with(20).set(p -> { TimePreviewLink.seconds(p, 5); wolf(p, 0, 2); }).at(0, p -> TimePreviewLink.give(p, (LivingEntity) ACTORS.getFirst())).at(30, p -> ((LivingEntity) ACTORS.getFirst()).hurt(p.damageSources().generic(), 2)).shoot(2, 5, 9, 14, 26, 32, 35, 40));
        s.add(new Scene("c01-fold", long_).set(p -> look(p, 0, .2, 9)).tap(fold).shoot(1, 2, 4, 6, 9, 13));
        s.add(new Scene("c02-fold-behind", Lens.still(-5, 2.2, 5, 0, 1, 5)).set(p -> { foe(p, 0, 6, false); look(p, 0, 1.2, 6); }).tap(fold).shoot(1, 2, 4, 6, 9, 14, 20));
        s.add(new Scene("c03-fold-held", long_).set(p -> { foe(p, 0, 6, false); look(p, 0, 1.2, 6); }).hold(fold, 34).shoot(9, 14, 22, 32, 36, 40));
        s.add(new Scene("c04-fold-run", Lens.still(-12, 5, 8, 0, 1, 8)).set(p -> { foe(p, 1, 6, false); foe(p, -2, 10, false); foe(p, 2, 14, false); look(p, 1, 1.2, 6); }).at(0, p -> pressed("run", TimePreviewLink.fold(p, Press.SPRINT), p)).shoot(1, 3, 4, 6, 7, 9, 12, 18));
        s.add(new Scene("c05-fold-dodge", near).set(p -> foe(p, 0, 2, false)).each(-9, -1, p -> {}).at(0, p -> { TimePreviewLink.evaded(p, (LivingEntity) ACTORS.getFirst()); pressed("dodge", TimePreviewLink.fold(p, Press.DODGE), p); }).shoot(1, 3, 6, 10));
        s.add(new Scene("c06-fold-first", FIRST).hud().set(p -> { foe(p, 0, 7, false); look(p, 0, 1.2, 7); }).tap(fold).shoot(1, 2, 3, 5, 8, 14));
        s.add(new Scene("c07-snap-shut", Lens.still(-5, 3, 1, 0, 1, 1)).with(12, "time_manipulation_snap_shut").set(p -> { foe(p, 1.6, 1, false); foe(p, -1.6, -1, false); look(p, 0, .2, 12); }).tap(fold).shoot(2, 5, 8, 11, 14, 18));
        s.add(new Scene("d02-grip", near).set(p -> { foe(p, 0, 5, false); look(p, 0, 1.2, 5); }).hold(slow, 50).shoot(8, 12, 20, 34, 48, 52, 56));
        s.add(new Scene("d02-grip-first", FIRST).hud().set(p -> { foe(p, 0, 4, false); look(p, 0, 1.2, 4); }).hold(slow, 50).shoot(8, 12, 30, 52));
        s.add(new Scene("d03-hang", Lens.still(-7, 4.5, 2, 0, 3, 2)).set(p -> foe(p, 0, 5, false)).at(-6, p -> Casts.launch(p, new Vec3(0, .9, 0))).at(4, p -> TimePreviewLink.hold(p, Press.AIR)).shoot(3, 6, 12, 30, 60, 68, 74));
        s.add(new Scene("d04-with-me", Lens.along(-6, 3, 1, 0, 1, 1)).set(p -> { foe(p, 1.5, 6, false); foe(p, -2, 11, false); }).at(0, p -> TimePreviewLink.hold(p, Press.SPRINT)).walk(2, 40).shoot(3, 8, 16, 26, 40));
        s.add(new Scene("d06-fist", near).set(p -> foe(p, 0, 2, false)).at(0, p -> { TimePreviewLink.evaded(p, (LivingEntity) ACTORS.getFirst()); TimePreviewLink.hold(p, Press.DODGE); }).shoot(2, 5, 10, 24, 48, 54));
        s.add(new Scene("d07-freeze-first", FIRST).hud().with(12).set(p -> { foe(p, 0, 6, false); arrow(p, 1.4, 9); }).at(2, TimePreviewLink::freeze).at(40, TimePreviewLink::go).shoot(4, 8, 14, 38, 42));
        s.add(new Scene("e01-rewind", long_).set(p -> foe(p, 0, 6, false)).walk(8, 88).tap(96, rewind).shoot(94, 98, 102, 107, 112, 118, 124, 136));
        s.add(new Scene("e02-dial", face).set(p -> foe(p, 0, 6, false)).at(110, p -> press(p, "dial", rewind)).at(150, p -> release(p, rewind)).shoot(114, 120, 134, 148, 154, 162));
        s.add(new Scene("e02-dial-first", FIRST).hud().set(p -> foe(p, 0, 6, false)).at(110, p -> press(p, "dial", rewind)).at(150, p -> release(p, rewind)).shoot(116, 134, 148, 156));
        s.add(new Scene("e03-road", Lens.still(-12, 5, 4, 0, 1, 4)).set(p -> foe(p, 0, -2, false)).walk(-12, 34).at(36, p -> pressed("road", TimePreviewLink.rewrite(p, "ROAD"), p)).shoot(34, 38, 42, 46, 50, 54, 60));
        s.add(new Scene("e04-self", Lens.still(-6, 2.6, 3, 0, 1, 3)).walk(80, 104).at(110, p -> { p.setRemainingFireTicks(60); pressed("self", TimePreviewLink.rewrite(p, "SELF"), p); }).shoot(108, 111, 114, 118, 124, 132));
        s.add(new Scene("e05-them", Lens.still(-7, 3, 5, 0, 1, 5)).set(p -> foe(p, 0, 8, false)).each(-12, 8, p -> ACTORS.getFirst().setPos(ACTORS.getFirst().position().add(0, 0, -.28))).at(12, p -> { look(p, 0, 1.2, 2.4); TimePreviewLink.evaded(p, (LivingEntity) ACTORS.getFirst()); pressed("them", TimePreviewLink.rewrite(p, "THEM"), p); }).shoot(12, 14, 18, 24, 32));
        s.add(new Scene("f01-trade", long_).set(p -> { foe(p, 1, 8, false); look(p, 1, 1.2, 8); }).tap(trade).shoot(1, 3, 5, 8, 12, 18));
        s.add(new Scene("f02-trade-two", long_).set(p -> { foe(p, 2, 8, false); foe(p, -2, 6, true); look(p, 2, 1.2, 8); }).at(0, p -> press(p, "two", trade)).at(14, p -> look(p, -2, 1.2, 6)).at(24, p -> release(p, trade)).shoot(4, 10, 18, 26, 29, 34));
        s.add(new Scene("f03-trade-thing", long_).set(p -> { block(p, 0, 0, 7, net.minecraft.world.level.block.Blocks.BARREL.defaultBlockState()); look(p, 0, .5, 7); }).at(0, p -> pressed("thing", TimePreviewLink.trade(p, Press.SNEAK), p)).shoot(1, 3, 6, 10, 16));
        s.add(new Scene("f04-trade-dodge", near).set(p -> foe(p, 0, 2, false)).at(0, p -> { TimePreviewLink.evaded(p, (LivingEntity) ACTORS.getFirst()); pressed("swing", TimePreviewLink.trade(p, Press.DODGE), p); }).shoot(1, 3, 6, 10, 16));
        s.add(new Scene("f05-chairs", FAR).with(16, "time_manipulation_musical_chairs").set(p -> { foe(p, 0, 5, false); foe(p, 4, 4, true); foe(p, -4, 3, false); look(p, 0, 1.2, 5); }).tap(trade).shoot(1, 3, 6, 10));
        s.add(new Scene("g01-other", face).with(12).set(p -> foe(p, 0, 6, false)).tap(other).shoot(2, 5, 8, 12, 18, 26, 40));
        s.add(new Scene("g02-other-fights", long_).with(12).set(p -> { foe(p, 0, 5, false); look(p, 0, 1.2, 5); }).tap(other).at(24, p -> com.jayptucker.heroesevolved.time.SecondSelf.order(p)).shoot(22, 30, 40, 50, 60));
        s.add(new Scene("g03-other-first", FIRST).hud().with(12).set(p -> foe(p, 0, 6, false)).tap(other).shoot(3, 8, 14, 24));
        s.add(new Scene("g04-feed", face).with(20).set(p -> TimePreviewLink.seconds(p, 8)).tap(other).at(30, p -> press(p, "feed", other)).at(70, p -> release(p, other)).shoot(28, 38, 48, 58, 68, 74));
        s.add(new Scene("h02-cuts-first", FIRST).hud().with(20).set(p -> { TimePreviewLink.sword(p); TimePreviewLink.seconds(p, 12); foe(p, 0, 2.4, false); })
                .at(0, p -> TimePreviewLink.cut(p, chain[0])).at(12, p -> TimePreviewLink.cut(p, chain[1])).at(24, p -> TimePreviewLink.cut(p, chain[2])).at(40, TimePreviewLink::away).shoot(4, 9, 16, 21, 28, 34, 46, 52, 54, 55, 57, 61));
        s.add(new Scene("h03-folding-cut", long_).with(20).set(p -> { TimePreviewLink.sword(p); TimePreviewLink.seconds(p, 12); foe(p, 0, 3, false); foe(p, .3, 5.4, false); look(p, .8, .2, 10); }).tap(fold).at(24, TimePreviewLink::away).shoot(2, 5, 10, 20, 34, 37, 38, 40, 44));
        s.add(new Scene("h04-round-cut", Lens.still(-8, 5.5, 1, 0, 1, 1)).with(20).set(p -> { TimePreviewLink.sword(p); TimePreviewLink.seconds(p, 12); foe(p, 0, 4, false); foe(p, 4, 0, false); foe(p, -3.6, 1.6, false); }).tap(slow).at(30, TimePreviewLink::away).shoot(2, 6, 10, 20, 40, 43, 45, 50));
        s.add(new Scene("h05-stand-here", long_).with(20).set(p -> { TimePreviewLink.sword(p); TimePreviewLink.seconds(p, 12); foe(p, 0, 8, false); look(p, 0, 1.2, 8); }).tap(trade).at(20, TimePreviewLink::away).shoot(2, 5, 12, 30, 33, 35, 40));
        s.add(new Scene("h06-same-sword", near).with(20).set(p -> { TimePreviewLink.sword(p); TimePreviewLink.seconds(p, 12); foe(p, 0, 2.4, false); }).tap(other).at(24, p -> TimePreviewLink.cut(p, chain[0])).at(36, p -> TimePreviewLink.cut(p, chain[1])).at(52, TimePreviewLink::away).shoot(20, 28, 33, 40, 48, 62, 65, 67, 71));
        String seal = "time_manipulation_stasis_seal", clock = "time_manipulation_stopped_clock", mark = "time_manipulation_spatial_anchor", shortcut = "time_manipulation_shortcut", forward = "time_manipulation_fast_forward", thought = "time_manipulation_hold_that_thought", hole = "time_manipulation_singularity";
        s.add(new Scene("i01-seal", long_).with(20, seal).set(p -> foe(p, 0, 10, false)).tap(seal).at(14, p -> { arrow(p, 0, 10); arrow(p, .5, 11); arrow(p, -.5, 12); }).at(44, p -> { CooldownService.clearAll(p); press(p, "throw", seal); }).shoot(3, 8, 14, 24, 40, 46, 49, 54));
        s.add(new Scene("i02-stopped-clock", face).with(20, clock).set(p -> foe(p, 0, 4, false)).tap(clock).at(16, p -> arrow(p, 0, 7)).shoot(3, 8, 14, 22, 36, 54, 60, 64, 70));
        s.add(new Scene("i03-anchor", near).with(20, mark).at(0, p -> { if (AbilityUseService.activateAction(p, key(p, mark), true) != AbilityUseResult.SUCCESS) PreviewQuiet.report("NEW_POWERS FAIL anchor: not laid"); }).at(30, p -> { CooldownService.clearAll(p); p.teleportTo(p.serverLevel(), anchor.x, anchor.y, anchor.z + 8, 180, 0); }).at(40, p -> { press(p, "back", mark); }).shoot(3, 8, 16, 28, 42, 46, 52));
        s.add(new Scene("i04-shortcut", long_).with(20, shortcut).set(p -> { foe(p, 0, 9, false); look(p, 0, 1.2, 9); }).tap(shortcut).at(10, p -> { CooldownService.clearAll(p); press(p, "again", shortcut); }).at(22, p -> { CooldownService.clearAll(p); press(p, "again", shortcut); }).shoot(2, 4, 7, 12, 14, 18, 24, 28));
        s.add(new Scene("i05-forward", near).with(20, forward).set(p -> { foe(p, 0, 5, false); look(p, 0, 1.2, 5); }).tap(forward).shoot(3, 7, 12, 18, 26));
        s.add(new Scene("i06-thought", near).with(20, thought).set(p -> { wolf(p, 0, 4); foe(p, 0, 7, false); look(p, 0, .5, 4); }).tap(thought).shoot(3, 8, 14, 24, 40, 60));
        s.add(new Scene("i09-singularity-close", Lens.still(-8, 4, 5, 0, 3, 9)).with(20, hole).set(p -> { foe(p, 0, 8, false); foe(p, 3, 10, false); look(p, 0, 3, 9); }).tap(hole).shoot(5, 14, 30, 50, 80, 101, 104, 108, 114));
        s.add(new Scene("i10-singularity-night", Lens.still(-8, 4, 5, 0, 3, 9)).time(NIGHT).with(20, hole).set(p -> { foe(p, 0, 8, false); look(p, 0, 3, 9); }).tap(hole).shoot(14, 50, 104, 108));
        s.add(new Scene("i07-singularity", FAR).with(20, hole).set(p -> { foe(p, 0, 8, false); foe(p, 4, 10, false); look(p, 0, .5, 9); }).tap(hole).shoot(4, 12, 24, 40, 60, 80, 100));
        s.add(new Scene("i08-thousand", Lens.still(-14, 7, 8, 0, 1, 8)).with(20, "time_manipulation_thousand_cuts").set(p -> { TimePreviewLink.sword(p); TimePreviewLink.seconds(p, 12); for (int i = 0; i < 7; i++) foe(p, i % 2 == 0 ? 2.4 : -2, 4 + i * 1.7, false); look(p, 2.4, 1.2, 4); }).at(0, p -> pressed("thousand", TimePreviewLink.fold(p, Press.SPRINT), p)).shoot(2, 6, 10, 14, 18, 22, 26, 32, 38));
        s.add(new Scene("j01-ten-past-ten", FAR).with(20).set(p -> { foe(p, 0, 8, false); foe(p, 1.4, 8.6, false); look(p, 0, 1.2, 8); }).at(0, p -> ultimate(p, "hour_hand")).shoot(4, 10, 16, 24, 34, 46, 58, 66, 70, 73, 78, 90));
        s.add(new Scene("j02-ten-past-ten-sword", FAR).time(DUSK).with(20).set(p -> { TimePreviewLink.sword(p); foe(p, 0, 8, false); foe(p, 1.4, 8.6, false); look(p, 0, 1.2, 8); }).at(0, p -> ultimate(p, "hour_hand")).shoot(10, 16, 24, 34, 46, 58, 66, 70, 73, 78));
        s.add(new Scene("j03-lifeline", FAR).with(20).set(p -> { wolf(p, 2, 1); foe(p, 0, 6, false); }).at(0, p -> ultimate(p, "time_loop")).shoot(6, 14, 22, 40, 90));
        s.add(new Scene("j04-borrowed", FAR).with(20).set(p -> { wolf(p, 2, 1); foe(p, 0, 6, false); }).at(0, p -> ultimate(p, "borrowed_time")).shoot(6, 14, 22, 40, 90));
        s.add(new Scene("k01-style", near).with(20).set(p -> foe(p, 0, 2.4, true)).at(0, NewPowersPreview::strike).at(9, NewPowersPreview::strike).at(18, NewPowersPreview::strike).at(27, NewPowersPreview::strike).shoot(1, 3, 6, 11, 14, 20, 23, 29, 32));
        s.add(new Scene("k02-dodge", near).with(20).set(p -> foe(p, 0, 2.6, false)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.LEFT)).shoot(1, 3, 6, 10, 16));
        // A blast in time that has stopped, and in time that has slowed; then the same after dark
        for (boolean night : new boolean[]{false, true}) {
            Lens off = Lens.still(-11, 4, 2, 0, 2, 9);
            s.add(new Scene(night ? "m03-blast-held-night" : "m01-blast-held", off).time(night ? NIGHT : NOON).with(20).set(p -> foe(p, 0, 9, false)).at(0, TimePreviewLink::freeze).at(12, p -> boom(p, 9)).at(60, TimePreviewLink::go).shoot(16, 40, 61, 64, 70));
            s.add(new Scene(night ? "m04-blast-slow-night" : "m02-blast-slow", off).time(night ? NIGHT : NOON).with(20).set(p -> foe(p, 0, 9, false)).at(0, TimePreviewLink::slow).at(12, p -> boom(p, 9)).at(90, TimePreviewLink::go).shoot(14, 18, 24, 32, 42, 56));
        }
        // The same power in somebody else's hands
        for (String move : new String[]{"time_fold", "slow_time", "still_moment"})
            s.add(new Scene("n-" + move, Lens.still(-7, 3, 2.4, 0, 1.2, 2.4)).set(p -> { p.setInvulnerable(true); com.jayptucker.heroesevolved.gifted.TimeMobStage.gift((net.minecraft.world.entity.Mob) foe(p, 0, 5, false), p); })
                    .at(4, p -> com.jayptucker.heroesevolved.gifted.TimeMobStage.use((net.minecraft.world.entity.Mob) ACTORS.getFirst(), move, p)).at(110, p -> p.setInvulnerable(false)).shoot(6, 12, 15, 17, 20, 24, 30, 36, 42, 50, 56, 70, 74, 80, 90));
        s.add(new Scene("n-robbed", Lens.still(-5, 2.6, 2.4, 0, 1.2, 3.4)).set(p -> { foe(p, 0, 2, false); var thief = (net.minecraft.world.entity.Mob) foe(p, 0, 6, false); com.jayptucker.heroesevolved.gifted.TimeMobStage.gift(thief, (LivingEntity) ACTORS.getFirst()); })
                .at(4, p -> com.jayptucker.heroesevolved.gifted.TimeMobStage.use((net.minecraft.world.entity.Mob) ACTORS.get(1), "time_fold", (LivingEntity) ACTORS.getFirst()))
                .at(60, p -> com.jayptucker.heroesevolved.gifted.TimeMobStage.use((net.minecraft.world.entity.Mob) ACTORS.get(1), "still_moment", (LivingEntity) ACTORS.getFirst())).shoot(17, 20, 24, 30, 36, 50, 84, 90, 98, 112, 124, 130));
        s.add(new Scene("n-taken-first", FIRST).hud().set(p -> { p.setInvulnerable(true); com.jayptucker.heroesevolved.gifted.TimeMobStage.gift((net.minecraft.world.entity.Mob) foe(p, 0, 5, false), p); })
                .at(4, p -> com.jayptucker.heroesevolved.gifted.TimeMobStage.use((net.minecraft.world.entity.Mob) ACTORS.getFirst(), "still_moment", p)).at(110, p -> p.setInvulnerable(false)).shoot(20, 32, 44, 56, 74));
        s.add(new Scene("l01-hour", long_).time(DUSK).with(20).set(p -> { TimePreviewLink.sword(p); foe(p, 0, 5, false); foe(p, 2, 9, false); arrow(p, 1, 10); }).at(0, TimePreviewLink::hour).walk(8, 40).at(70, TimePreviewLink::owe).shoot(2, 6, 12, 20, 34, 50, 64, 74, 90, 110));
        s.add(new Scene("l02-hour-back", BACK).time(DUSK).hud().with(20).set(p -> { TimePreviewLink.sword(p); foe(p, 0, 7, false); }).at(0, TimePreviewLink::hour).walk(8, 40).shoot(6, 20, 50));
        return s;
    }
    /** A foe in iron with a sword in its hand: everything there is to age. */
    private static Mob armed(ServerPlayer p, double dx, double dz) { Mob foe = foe(p, EntityType.PIGLIN, dx, dz, true); foe.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD)); return foe; }
    /** Things already broken off somebody far to one side. */
    private static void spoils(ServerPlayer p) { Mob from = armed(p, 9, 3); com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.spoils(p, from); ACTORS.remove(from); from.discard(); }
    private static void ground(ServerPlayer p) {}
    /** A plank and brick wall with a floor behind it, {@code z} ahead. */
    private static void house(ServerPlayer p, int z) {
        for (int x = -4; x <= 4; x++) for (int y = 0; y < 4; y++) block(p, x, y, z, (y == 0 ? net.minecraft.world.level.block.Blocks.COBBLESTONE : Math.abs(x) == 4 ? net.minecraft.world.level.block.Blocks.OAK_LOG : y == 3 ? net.minecraft.world.level.block.Blocks.BRICKS : net.minecraft.world.level.block.Blocks.OAK_PLANKS).defaultBlockState());
    }
    private static void tree(ServerPlayer p, int x, int z) {
        for (int y = 4; y < 8; y++) for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++) if (Math.abs(a) + Math.abs(b) < (y > 5 ? 3 : 4)) block(p, x + a, y, z + b, net.minecraft.world.level.block.Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true));
        for (int y = 0; y < 7; y++) block(p, x, y, z, net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState());
    }
    private static void being(ServerPlayer p, EntityType<? extends Mob> type, double dx, double dz) {
        Mob m = type.create(p.serverLevel());
        m.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        m.setNoAi(true); m.setPersistenceRequired();
        m.moveTo(anchor.x + dx, anchor.y, anchor.z + dz, 180, 0); m.setYHeadRot(180); m.yBodyRot = 180;
        p.serverLevel().addFreshEntity(m);
        ACTORS.add(m);
    }
    private static void bodies(ServerPlayer p) {
        being(p, EntityType.HUSK, -4.5, 5); being(p, EntityType.STRAY, -3, 5); being(p, EntityType.CREEPER, -1.5, 5); being(p, EntityType.SPIDER, .4, 5); being(p, EntityType.IRON_GOLEM, 2.8, 5.5); being(p, EntityType.WITCH, 4.8, 5);
        being(p, EntityType.BLAZE, -5, 8); being(p, EntityType.SLIME, -2.5, 8); being(p, EntityType.ENDERMAN, -.6, 8); being(p, EntityType.RAVAGER, 2.6, 9); being(p, EntityType.PILLAGER, 5.6, 8);
    }
    private static void armours(ServerPlayer p) {
        net.minecraft.world.item.Item[][] sets = {{Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS, Items.WOODEN_AXE}, {Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE, Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS, Items.STONE_SWORD}, {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS, Items.IRON_SWORD},
                {Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS, Items.GOLDEN_AXE}, {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS, Items.DIAMOND_SWORD}, {Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS, Items.BOW}};
        for (int i = 0; i < sets.length; i++) {
            being(p, EntityType.HUSK, -4 + 1.6 * i, 5);
            LivingEntity z = (LivingEntity) ACTORS.getLast();
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND};
            for (int k = 0; k < slots.length; k++) z.setItemSlot(slots[k], new ItemStack(sets[i][k]));
        }
    }
    private static void blocks(ServerPlayer p) {
        var B = List.of(net.minecraft.world.level.block.Blocks.STONE_BRICKS, net.minecraft.world.level.block.Blocks.OAK_PLANKS, net.minecraft.world.level.block.Blocks.IRON_BLOCK, net.minecraft.world.level.block.Blocks.COPPER_BLOCK, net.minecraft.world.level.block.Blocks.BRICKS, net.minecraft.world.level.block.Blocks.WHITE_WOOL, net.minecraft.world.level.block.Blocks.GOLD_BLOCK, net.minecraft.world.level.block.Blocks.GLASS, net.minecraft.world.level.block.Blocks.OAK_LEAVES,
                net.minecraft.world.level.block.Blocks.OAK_STAIRS, net.minecraft.world.level.block.Blocks.STONE_SLAB, net.minecraft.world.level.block.Blocks.OAK_FENCE, net.minecraft.world.level.block.Blocks.LANTERN, net.minecraft.world.level.block.Blocks.FURNACE, net.minecraft.world.level.block.Blocks.BARREL, net.minecraft.world.level.block.Blocks.SAND, net.minecraft.world.level.block.Blocks.DIAMOND_BLOCK, net.minecraft.world.level.block.Blocks.DEEPSLATE_TILES);
        for (int i = 0; i < B.size(); i++) block(p, -4 + i % 9, i / 9, 6 + 2 * (i / 9) - (i / 9) * 2, B.get(i).defaultBlockState());
    }

    // ------------------------------------------------------------------ what a crowded fight costs

    /** Six fighters round the wielder, all using this power at once for five seconds: the pieces, without the damage. */
    private static Scene crowd() {
        Scene s = new Scene("z01-crowd", Lens.still(-17, 8, -6, 0, 2, 5)).time(DUSK).with(20).set(p -> { for (int i = 0; i < 6; i++) foe(p, 9 * Math.cos(i * Math.PI / 3), 5 + 9 * Math.sin(i * Math.PI / 3), false); });
        boolean sun = power().equals(NewPowers.SUNBORN);
        var often = sun ? List.of(Piece.SUN_MUZZLE, Piece.SUN_SLUG, Piece.SUN_HIT, Piece.SUN_FLASH, Piece.SUN_CRESCENT, Piece.SUN_RAY, Piece.SUN_STEP)
                : List.of(Piece.AURORA_REPULSE, Piece.AURORA_PULL, Piece.AURORA_HIT, Piece.AURORA_LASH, Piece.AURORA_WEB, Piece.AURORA_RIBBON, Piece.AURORA_DRIVER);
        var once = sun ? List.of(Piece.SUN_ULT_DAY, Piece.SUN_ZENITH, Piece.SUN_LAMP, Piece.SUN_POOL, Piece.SUN_ULT_AUREOLE)
                : List.of(Piece.AURORA_ULT_LIGHTS, Piece.AURORA_ULT_DOME, Piece.AURORA_SCRAPSTORM, Piece.AURORA_ULT_TIDE, Piece.AURORA_SHIFT);
        for (int t = 20; t < 120; t += 5) {
            int beat = t / 5;
            s.at(t, p -> {
                for (int i = 0; i < 6 && i < ACTORS.size(); i++) {
                    Entity by = ACTORS.get(i), foe = ACTORS.get((i + 2) % 6);
                    if (beat == 4 && i < once.size()) SetPiecePayload.sendSeeded(p.serverLevel(), once.get(i), by.position(), foe.position(), 7, by, 0, 0);
                    SetPiecePayload.sendSeeded(p.serverLevel(), often.get((beat + i) % often.size()), by.position().add(0, 1.2, 0), foe.position().add(0, 1.2, 0), 5, by, 0, 0);
                }
            });
        }
        return s.at(1, p -> { cost("nobody casting"); }).at(18, p -> cost(null)).at(24, p -> cost("six casting at once")).at(120, p -> cost(null)).shoot(40, 70, 100);
    }

    private static String costing;
    private static long cpu, gpu, wall, most, began, frameBegan;
    private static int frames, asked;
    private static final int[] QUERY = new int[2];
    private static boolean timed;
    /** Starts counting under a name, or (null) stops and says what it came to. */
    private static void cost(String name) {
        Minecraft.getInstance().execute(() -> {
            if (name == null && costing != null && frames > 0) PreviewQuiet.report(String.format("NEW_POWERS COST %s, %s: %d frames of %.1f ms; set pieces %.2f ms on the processor (worst %.2f), %.2f ms on the graphics card", power().getPath(), costing,
                    frames, wall / 1e6 / frames, cpu / 1e6 / frames, most / 1e6, asked == 0 ? 0 : gpu / 1e6 / asked));
            costing = name; cpu = gpu = wall = most = 0; frames = asked = 0; frameBegan = 0;
            Minecraft.getInstance().options.enableVsync().set(name == null);
            Minecraft.getInstance().options.framerateLimit().set(name == null ? 120 : 260);
        });
    }
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.HIGHEST) public static void before(net.neoforged.neoforge.client.event.RenderLevelStageEvent event) {
        if (costing == null || event.getStage() != net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        if (QUERY[0] == 0) org.lwjgl.opengl.GL15.glGenQueries(QUERY);
        // The one of two frames ago has its answer by now, so nothing waits for it.
        int q = QUERY[frames & 1];
        if (frames >= 2 && org.lwjgl.opengl.GL15.glGetQueryObjecti(q, org.lwjgl.opengl.GL15.GL_QUERY_RESULT_AVAILABLE) != 0) { gpu += org.lwjgl.opengl.GL33.glGetQueryObjecti64(q, org.lwjgl.opengl.GL15.GL_QUERY_RESULT); asked++; }
        org.lwjgl.opengl.GL15.glBeginQuery(org.lwjgl.opengl.GL33.GL_TIME_ELAPSED, q);
        timed = true;
        began = System.nanoTime();
        if (frameBegan != 0) wall += began - frameBegan;
        frameBegan = began;
    }
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST) public static void after(net.neoforged.neoforge.client.event.RenderLevelStageEvent event) {
        if (!timed || event.getStage() != net.neoforged.neoforge.client.event.RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        long took = System.nanoTime() - began;
        org.lwjgl.opengl.GL15.glEndQuery(org.lwjgl.opengl.GL33.GL_TIME_ELAPSED);
        timed = false;
        cpu += took; most = Math.max(most, took); frames++;
    }

    private static void hilt(ServerPlayer p, boolean drawn) { WorldwalkingPreviewLink.hilt(p, drawn); }
    private static void hang(ServerPlayer p, double x, double y, double z) { WorldwalkingPreviewLink.seam(p, anchor.add(x, y, z)); }
    private static void again(ServerPlayer p, String move) { CooldownService.clearAll(p); PlayerEnergyService.restore(p, 9999); press(p, "again", move); release(p, move); }
    /** A shard already out there, before the scene starts. */
    private static void throwAt(ServerPlayer p, String cut, double x, double y, double z) {
        look(p, x, y, z);
        WorldwalkingPreviewLink.seam(p, anchor.add(x, y, z));
    }

    // ------------------------------------------------------------------ on the server

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> PreviewQuiet.guard(index < 0 ? "start" : scenes.get(Math.min(index, scenes.size() - 1)).name, () -> action.accept(server.getPlayerList().getPlayer(id))));
    }

    private static String key(ServerPlayer p, String move) {
        return Loadout.available(p, power()).stream().filter(e -> e.action().definition().id().getPath().equals(move)).map(Loadout.Entry::key).findFirst().orElse(move);
    }
    static void press(ServerPlayer p, String scene, String move) {
        var result = AbilityUseService.activateAction(p, key(p, move), false);
        if (result != AbilityUseResult.SUCCESS) PreviewQuiet.report("NEW_POWERS FAIL " + scene + ": " + move + " refused: " + result);
    }
    static void release(ServerPlayer p, String move) { AbilityUseService.releaseAction(p, key(p, move)); }
    private static void boom(ServerPlayer p, double ahead) { p.serverLevel().explode(null, anchor.x, anchor.y + 2, anchor.z + ahead, 4, net.minecraft.world.level.Level.ExplosionInteraction.NONE); }
    /** The first of the two may have nothing to do by itself, so a refusal here is no fault. */
    static void both(ServerPlayer p, String a, String b) { for (String k : new String[] {a, b}) AbilityUseService.activateAction(p, key(p, k), false); release(p, a); release(p, b); }
    static void ultimate(ServerPlayer p, String mechanic) {
        if (!Ultimates.cast(new AbilityUseContext(p, power(), 5, false), mechanic)) PreviewQuiet.report("NEW_POWERS FAIL " + mechanic + " refused");
    }
    static void strike(ServerPlayer p) {
        LivingEntity foe = (LivingEntity) ACTORS.getFirst();
        FightingStyles.strikeInput(p, foe.getId());
    }
    static void charge(ServerPlayer p) {
        if (power().equals(NewPowers.AURORA)) { Lodes.LODES.fill(p); Lodes.LODES.glow(p, 1); Lodes.LODES.sync(p, true); }
        else if (power().equals(NewPowers.SUNBORN)) { Daylight.DAYLIGHT.fill(p); Daylight.DAYLIGHT.glow(p, 1); Daylight.DAYLIGHT.sync(p, true); }
        else if (power().equals(NewPowers.HEAVYWEIGHT)) HeavyweightPreviewLink.full(p);
        else if (power().equals(NewPowers.SHADE)) ShadePreviewLink.swell(p);
        else if (power().equals(NewPowers.OVERGROWTH)) OvergrowthPreviewLink.bloom(p);
        else if (power().equals(NewPowers.ENTROPY)) com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.streaks(p, 99);
        else if (power().equals(NewPowers.DUPLICATION)) DuplicationPreviewLink.full(p);
        else if (power().equals(NewPowers.MIRAGE)) MiragePreviewLink.hot(p);
        else if (power().equals(ModAbilities.ELECTROKINESIS_ID)) ElectroPreviewLink.ready(p);
        else if (power().equals(ModAbilities.PYROKINESIS_ID)) PyroPreviewLink.ready(p);
        else if (power().equals(ModAbilities.HYDROKINESIS_ID)) com.jayptucker.heroesevolved.hydro.HydroPreviewLink.ready(p);
        else if (power().equals(ModAbilities.VIBE_ID)) VibePreviewLink.bands(p, 9, true);
        else if (power().equals(ModAbilities.TIME_MANIPULATION_ID)) TimePreviewLink.seconds(p, 13);
        else WorldwalkingPreviewLink.crack(p);
    }
    static void look(ServerPlayer p, double x, double y, double z) {
        Vec3 to = anchor.add(x, y, z).subtract(anchor.add(0, p.getEyeHeight(), 0));
        float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z)), pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
        p.teleportTo(p.serverLevel(), anchor.x, anchor.y, anchor.z, yaw, pitch);
    }
    static void block(ServerPlayer p, int x, int y, int z, BlockState state) {
        BlockPos at = BlockPos.containing(anchor.add(x, y, z));
        p.serverLevel().setBlockAndUpdate(at, state);
        BLOCKS.add(at);
    }

    // ------------------------------------------------------------------ the newest five together

    /** What is about to be old: laid a moment after it is built, or there is nothing there yet for the paint to be on. */
    private static List<BlockPos> OLD = List.of();
    private static List<Scene> together() {
        String wake = "redshift_wake", stop = "redshift_dead_stop", hand = "shade_underhand", stay = "shade_stay_put", tree = "overgrowth_tree", hedge = "overgrowth_hedge", spring = "overgrowth_spring", print = "entropy_handprint",
                give = "entropy_give_way", hold = "heavyweight_take_hold", hurl = "heavyweight_hurl";
        var stone = net.minecraft.world.level.block.Blocks.STONE;
        Lens road = Lens.still(-8, 3, 7, 0, 1, 7), near = Lens.still(-5, 2.2, 9.6, 0, 1.1, 12), ground = Lens.still(-5, 4.6, 1, .6, 0, 4.6);
        List<Scene> s = new ArrayList<>();
        // Wait for It: a Heavyweight with six weights, down a runner's open road.
        for (boolean night : new boolean[]{false, true}) s.add(new Scene(night ? "a02-weights-night" : "a01-weights", Lens.still(-7, 3, 10.5, 0, 1.2, 12)).as(NewPowers.HEAVYWEIGHT).with(30).time(night ? NIGHT : NOON).set(p -> {
            ServerPlayer r = Mates.join(p, NewPowers.REDSHIFT, anchor.add(0, 0, 13), 0, true);
            RedshiftPreviewLink.ran(r, anchor.add(0, 0, -1.5), anchor.add(0, 0, 13));
            HeavyweightPreviewLink.load(p, stone, stone, stone, stone, stone);
            foe(p, 2.2, 13.4, false); foe(p, -2.4, 12, false); foe(p, 1.2, 6, false);
        }).at(-9, p -> Mates.press(p, 0, wake)).at(4, p -> { Mates.release(p, 0, wake); Mates.one(0).setPos(anchor.add(2.6, 0, 15)); }).shoot(8, 16, 24, 32, 36, 40, 46, 56, 66, 76, 84, 96, 120));
        // Hold That Pose: by day the images' own shadows, at night everyone else's.
        for (int time : new int[]{NOON, 10_600, NIGHT}) s.add(new Scene("b0" + (time == NOON ? 1 : time == NIGHT ? 3 : 2) + "-pose", time == NIGHT ? Lens.still(-6, 4, 2.4, 0, .4, 7) : Lens.still(-5.5, 5, 3, .6, .2, 7)).as(NewPowers.SHADE).with(20).time(time).set(p -> {
            ServerPlayer r = Mates.join(p, NewPowers.REDSHIFT, anchor.add(0, 0, 13), 0, true);
            RedshiftPreviewLink.ran(r, anchor.add(0, 0, 3), anchor.add(0, 0, 13));
            foe(p, 1.8, 3.2, false); foe(p, 1.8, 7.4, false); foe(p, 1.9, 11.4, false);
            look(p, 0, 1, 3);
        }).tap(hand).shoot(3, 7, 11, 14, 16, 18, 20, 22, 25, 28, 32, 40));
        // Before You Know It: as the foe it is meant for sees it, and as a friend does.
        s.add(new Scene("c01-knew-foe", Lens.still(-3.2, 3.2, -1.6, .2, .8, 5)).as(NewPowers.SHADE).set(p -> {
            Mates.war(p);
            ServerPlayer g = Mates.join(p, NewPowers.OVERGROWTH, anchor.add(6, 0, 9), 160, false), r = Mates.join(p, NewPowers.REDSHIFT, anchor.add(-6, 0, 4.4), 90, false);
            Mates.look(g, anchor.add(0, 0, 5)); Mates.press(p, 0, hedge); Mates.release(p, 0, hedge);
        }).at(4, p -> { RedshiftPreviewLink.ran(Mates.one(1), anchor.add(6, 0, 4.4), anchor.add(-6, 0, 4.4)); OvergrowthPreviewLink.passed(Mates.one(1)); }).at(6, p -> OvergrowthPreviewLink.age(Mates.one(0), 170))
                .at(30, p -> { Mates.press(p, 1, stop); Mates.release(p, 1, stop); }).shoot(2, 12, 26, 34, 37, 40, 43, 47, 54));
        s.add(new Scene("c02-knew-friend", Lens.still(-3.2, 3.2, -1.6, .2, .8, 5)).as(NewPowers.OVERGROWTH).set(p -> { Mates.join(p, NewPowers.REDSHIFT, anchor.add(-6, 0, 4.4), 90, true); look(p, 0, 0, 5); }).tap(hedge)
                .at(8, p -> { RedshiftPreviewLink.ran(Mates.one(0), anchor.add(6, 0, 4.4), anchor.add(-6, 0, 4.4)); OvergrowthPreviewLink.passed(Mates.one(0)); }).at(10, p -> OvergrowthPreviewLink.age(p, 170))
                .at(36, p -> { Mates.press(p, 0, stop); Mates.release(p, 0, stop); }).shoot(20, 32, 43, 47));
        // Stripped: a hand on a runner's back, and then on every image of them.
        for (boolean night : new boolean[]{false, true}) s.add(new Scene(night ? "d02-stripped-night" : "d01-stripped", Lens.still(-3.6, 2.7, .4, .4, .8, 7)).as(NewPowers.ENTROPY).with(20).time(night ? NIGHT : NOON).set(p -> {
            ServerPlayer r = Mates.join(p, NewPowers.REDSHIFT, anchor.add(0, 0, 2), 0, true);
            look(p, 0, 1.2, 2);
            Mob one = armed(p, .4, 8); one.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET)); one.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE)); one.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
        }).tap(print).each(8, 40, p -> RedshiftPreviewLink.tell(Mates.one(0))).at(18, p -> { ServerPlayer r = Mates.one(0); r.setPos(anchor.add(0, 0, 14)); RedshiftPreviewLink.ran(r, anchor.add(.2, 0, -7), anchor.add(0, 0, 14)); })
                .at(40, p -> { Mates.press(p, 0, stop); Mates.release(p, 0, stop); }).shoot(8, 14, 30, 43, 46, 48, 50, 52, 54, 57, 62, 70));
        s.add(new Scene("d03-print-back", Lens.still(-1.7, 1.7, .4, 0, 1.2, 2)).as(NewPowers.ENTROPY).with(20).set(p -> { Mates.join(p, NewPowers.REDSHIFT, anchor.add(0, 0, 2), 0, true); look(p, 0, 1.2, 2); }).tap(print).each(6, 24, p -> RedshiftPreviewLink.tell(Mates.one(0))).shoot(6, 12, 24));
        // Look Up: the shadow under a load at noon, taken, and thrown before it.
        for (int time : new int[]{NOON, NIGHT}) s.add(new Scene(time == NIGHT ? "e02-look-night" : "e01-look", Lens.still(-8, 5, 4, 0, .8, 5.4)).as(NewPowers.HEAVYWEIGHT).with(30).time(time).set(p -> {
            HeavyweightPreviewLink.slab(p);
            foe(p, 0, 10, false); foe(p, 1.6, 10.6, false); foe(p, -1.3, 9.4, false);
            ServerPlayer q = Mates.join(p, NewPowers.SHADE, anchor.add(-3.4, 0, -1.6), -60, true);
            Mates.look(q, anchor.add(0, 1.2, 0));
            look(p, 0, 1, 10);
        }).at(4, p -> { Mates.press(p, 0, stay); Mates.release(p, 0, stay); }).tap(30, hurl).shoot(0, 10, 20, 28, 34, 37, 39, 41, 43, 45, 47, 49, 51, 53, 55, 58, 64));
        // Growing on Me: it grows in the hands; swung, and thrown to take root.
        s.add(new Scene("f01-growing", Lens.still(-6.5, 3.2, 3, 0, 2.6, 0)).as(NewPowers.HEAVYWEIGHT).with(30).set(p -> { HeavyweightPreviewLink.load(p, stone); Mates.look(Mates.join(p, NewPowers.OVERGROWTH, anchor.add(3, 0, -2.4), 60, true), anchor.add(0, 1.4, 0)); })
                .at(0, p -> { Mates.press(p, 0, tree); Mates.release(p, 0, tree); }).at(14, p -> OvergrowthPreviewLink.age(Mates.one(0), 40)).at(26, p -> OvergrowthPreviewLink.age(Mates.one(0), 90)).at(40, p -> OvergrowthPreviewLink.age(Mates.one(0), 170)).walk(44, 60).shoot(4, 12, 22, 36, 43, 52, 58));
        s.add(new Scene("f02-thrown", Lens.still(-11, 4, 5, 0, 2.4, 5)).as(NewPowers.HEAVYWEIGHT).with(30).set(p -> { HeavyweightPreviewLink.load(p, stone); Mates.look(Mates.join(p, NewPowers.OVERGROWTH, anchor.add(3, 0, -2.4), 60, true), anchor.add(0, 1.4, 0)); foe(p, 0, 9, false); foe(p, 2, 10, false); look(p, 0, 1, 9); })
                .at(0, p -> { Mates.press(p, 0, tree); Mates.release(p, 0, tree); }).at(6, p -> OvergrowthPreviewLink.age(Mates.one(0), 170)).tap(20, hurl).shoot(18, 24, 25, 26, 27, 28, 29, 30, 31, 33, 36, 44));
        s.add(new Scene("f03-swung", Lens.still(-9, 5, -1, 0, 1.4, 0)).as(NewPowers.HEAVYWEIGHT).with(30).set(p -> { HeavyweightPreviewLink.load(p, stone); Mates.look(Mates.join(p, NewPowers.OVERGROWTH, anchor.add(7, 0, -6), 60, true), anchor.add(0, 1.4, 0)); foe(p, 1, 3, false); foe(p, -2.6, 2, false); foe(p, 2.6, -1, false); })
                .at(0, p -> { Mates.press(p, 0, tree); Mates.release(p, 0, tree); }).at(6, p -> OvergrowthPreviewLink.age(Mates.one(0), 170)).at(20, p -> press(p, "swung", hurl)).at(70, p -> release(p, hurl)).shoot(34, 40, 44, 48, 52, 58));
        s.add(new Scene("f04-stolen", Lens.still(-5, 2.4, 1.6, 0, 1.6, .4)).as(NewPowers.HEAVYWEIGHT).with(30).set(p -> { Mates.war(p); ServerPlayer g = Mates.join(p, NewPowers.OVERGROWTH, anchor.add(5, 0, 5), 120, false); OvergrowthPreviewLink.tree(g, anchor.add(0, 0, 2.2)); OvergrowthPreviewLink.age(g, 80); look(p, 0, 1, 2.2); })
                .tap(4, hold).shoot(10, 16, 24, 36, 48, 60, 70, 76, 80, 90));
        // Tread Lightly: four weights and more, walking past what is old.
        for (boolean night : new boolean[]{false, true}) s.add(new Scene(night ? "g02-tread-night" : "g01-tread", Lens.still(-6.5, 3.4, 3, 1.4, 1.4, 6)).as(NewPowers.HEAVYWEIGHT).with(30).time(night ? NIGHT : NOON).set(p -> {
            HeavyweightPreviewLink.load(p, stone, stone, stone, stone, stone);
            ServerPlayer e = Mates.join(p, NewPowers.ENTROPY, anchor.add(-3, 0, -3), -30, true);
            List<BlockPos> old = new ArrayList<>();
            for (int z = 4; z <= 13; z++) for (int y = 0; y < 4; y++) { block(p, 3, y, z, (y == 3 ? net.minecraft.world.level.block.Blocks.OAK_PLANKS : net.minecraft.world.level.block.Blocks.STONE_BRICKS).defaultBlockState()); old.add(BLOCKS.getLast()); }
            OLD = old;
            Mob one = armed(p, -1.6, 10); com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.old(e, one);
        }).at(-8, p -> com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.patch(Mates.one(0), OLD)).walk(24, 110).shoot(20, 40, 48, 54, 60, 66, 72, 80, 88, 96, 104));
        s.add(new Scene("g03-burst", Lens.still(-4.5, 2.2, 3, 0, 1.6, 0)).as(NewPowers.HEAVYWEIGHT).with(30).set(p -> { Mates.war(p); HeavyweightPreviewLink.slab(p); ServerPlayer e = Mates.join(p, NewPowers.ENTROPY, anchor.add(0, 0, 2.6), 180, false); Mates.look(e, anchor.add(0, 2.8, 0)); foe(p, 2, 2, false); })
                .at(4, p -> { Mates.press(p, 0, print); Mates.release(p, 0, print); }).at(64, p -> HeavyweightPreviewLink.blow(p, ACTORS.getFirst(), 2)).shoot(14, 30, 50, 62, 66, 68, 71, 75, 80, 90));
        // Pushing Up Daisies.
        for (boolean night : new boolean[]{false, true}) s.add(new Scene(night ? "h02-daisies-night" : "h01-daisies", Lens.still(-4.4, 1.9, 2.4, .2, 1, 5.4)).as(NewPowers.SHADE).with(20).time(night ? NIGHT : NOON).set(p -> {
            ServerPlayer g = Mates.join(p, NewPowers.OVERGROWTH, anchor.add(4, 0, 4), 90, true);
            OvergrowthPreviewLink.tree(g, anchor.add(1.6, 0, 7.4)); OvergrowthPreviewLink.age(g, 170);
            foe(p, 0, 5.4, false); look(p, 0, 1, 5.4);
        }).at(4, p -> press(p, "daisies", stay)).at(74, p -> release(p, stay)).at(130, p -> { Mates.look(Mates.one(0), anchor.add(0, .8, 5.4)); Mates.press(p, 0, spring); Mates.release(p, 0, spring); }).shoot(-1, 20, 50, 66, 74, 90, 110, 128, 133, 135, 137, 139, 142, 146, 152, 160));
        // Moth-Eaten, on evening shadows.
        s.add(new Scene("i01-moth", Lens.still(4.4, 4.6, -1.8, 4.1, 0, .9)).as(NewPowers.SHADE).with(20).time(11_300).set(p -> {
            ServerPlayer e = Mates.join(p, NewPowers.ENTROPY, anchor.add(1.2, 0, -1.8), 0, true);
            Mates.look(e, anchor.add(1.3, 0, 0));
            foe(p, 2.8, .3, true); foe(p, 5.4, .9, true); foe(p, 8, .4, true);
        }).at(4, p -> { Mates.press(p, 0, print); Mates.release(p, 0, print); }).shoot(2, 12, 18, 24, 30, 36, 44, 54, 66, 80, 100));
        // Come Up Roses.
        for (boolean night : new boolean[]{false, true}) s.add(new Scene(night ? "j02-roses-night" : "j01-roses", Lens.still(-4.4, 3.4, -.8, 1, .9, 6)).as(NewPowers.ENTROPY).with(20).time(night ? NIGHT : NOON).set(p -> {
            Mates.join(p, NewPowers.OVERGROWTH, anchor.add(-3.4, 0, -1), -30, true);
            List<BlockPos> old = new ArrayList<>();
            for (int x = 2; x <= 6; x++) for (int y = 0; y < 3; y++) { block(p, x, y, 7, net.minecraft.world.level.block.Blocks.STONE_BRICKS.defaultBlockState()); old.add(BLOCKS.getLast()); }
            OLD = old;
            for (double[] at : new double[][]{{0, 3}, {-1.4, 5}, {1, 6}}) com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.old(p, foe(p, at[0], at[1], true));
            look(p, 0, 1, 3);
        }).at(-8, p -> com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.patch(p, OLD)).tap(14, give).shoot(18, 21, 24, 28, 34, 42, 46, 48, 50, 53, 57, 62, 72, 84, 96));
        s.add(new Scene("j03-rose-close", Lens.still(-1.9, 1.3, 1.2, 0, .7, 3)).as(NewPowers.ENTROPY).with(20).set(p -> { Mates.join(p, NewPowers.OVERGROWTH, anchor.add(-4, 0, -2), -30, true); com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.old(p, foe(p, 0, 3, false)); look(p, 0, 1, 3); }).tap(14, give).shoot(22, 26, 32, 40, 46, 48, 50, 53));
        s.add(new Scene("j04-rotting-tree", Lens.still(-6, 3, 1, 0, 2, 4)).as(NewPowers.ENTROPY).with(20).set(p -> { Mates.war(p); ServerPlayer g = Mates.join(p, NewPowers.OVERGROWTH, anchor.add(4, 0, 6), 120, false); OvergrowthPreviewLink.tree(g, anchor.add(0, 0, 2.4)); OvergrowthPreviewLink.age(g, 80); look(p, 0, 1, 2.4); }).tap(6, print).shoot(4, 14, 22, 30, 38, 44, 52));
        // True Blue (combo/TrueBlue): a hand held out at 0 and taken at 10, so it fires at 11 + TrueBlueGeometry.FIRE.
        int fires = 11 + com.jayptucker.heroesevolved.combo.TrueBlueGeometry.FIRE, spent = 11 + com.jayptucker.heroesevolved.combo.TrueBlueGeometry.SPENT;
        s.add(blue("k01-blue-close", Lens.still(-.6, 3.3, 3.2, .95, 1.15, .1), NewPowers.AURORA).shoot(-2, 4, 8, 14, 18, 23, 28, 34, 40, 46, 52, 57, fires - 1, fires + 1, fires + 3, fires + 8, spent - 4, spent + 2, spent + 5, spent + 12));
        s.add(blue("k09-blue-shoulders", Lens.still(.95, 2.3, -2.7, .95, 1.3, 1.4), NewPowers.AURORA).time(DUSK).shoot(8, 20, 28, 36, 44, 52, 58, fires + 1, fires + 6, spent + 3));
        s.add(blue("k02-blue-close-night", Lens.still(3.4, 1.7, 2.6, .8, 1.15, .2), NewPowers.AURORA).time(NIGHT).shoot(8, 23, 30, 38, 46, 56, fires + 2, fires + 20, spent + 3));
        s.add(blue("k03-blue-side", Lens.still(-13, 5.5, 4, 0, 2, 11), NewPowers.AURORA).set(NewPowersPreview::hill).shoot(50, fires, fires + 1, fires + 2, fires + 4, fires + 8, fires + 16, fires + 30, spent - 2, spent + 2, spent + 6, spent + 14));
        s.add(blue("k04-blue-back-night", Lens.still(-4.5, 3.4, -5.5, .8, 1.8, 6), NewPowers.AURORA).time(NIGHT).set(NewPowersPreview::hill).shoot(30, 55, fires + 1, fires + 4, fires + 20, fires + 40, spent + 3));
        s.add(blue("k05-blue-first", FIRST, NewPowers.AURORA).hud().set(NewPowersPreview::hill).shoot(-2, 6, 14, 20, 30, 40, 50, 58, fires + 1, fires + 4, fires + 20, fires + 40, spent + 2, spent + 8));
        s.add(blue("k06-blue-first-sunborn", FIRST, NewPowers.SUNBORN).time(DUSK).hud().set(NewPowersPreview::hill).shoot(-2, 6, 14, 30, 50, fires + 4, fires + 30));
        s.add(blue("k07-blue-stopped", Lens.still(-7, 3.4, 9, 0, 1.6, 15), NewPowers.AURORA).time(DUSK).set(p -> { for (int x = -4; x <= 5; x++) for (int y = 0; y < 6; y++) block(p, x, y, 17, net.minecraft.world.level.block.Blocks.BEDROCK.defaultBlockState()); foe(p, .6, 12, false); })
                .shoot(56, fires + 3, fires + 8, fires + 20, fires + 40));
        s.add(blue("k08-blue-swung", Lens.still(-3, 9, -9, 3, 3, 10), NewPowers.AURORA).time(DUSK).at(fires + 8, p -> p.teleportTo(p.serverLevel(), p.getX(), p.getY(), p.getZ(), -40, -18)).shoot(fires + 4, fires + 12, fires + 20, fires + 40));
        // In several places at once: what is done to one of them is done to all of them.
        s.add(new Scene("t01-one-each", Lens.still(-11, 6, 2, 0, .8, 4)).as(NewPowers.DUPLICATION).with(20).set(p -> { ServerPlayer a = Mates.join(p, NewPowers.AURORA, anchor.add(1.6, 0, -.8), 0, true); Mates.look(a, anchor.add(1.6, 6, 0)); DuplicationPreviewLink.post(p, anchor.add(0, 0, 7)); DuplicationPreviewLink.post(p, anchor.add(4, 0, 9)); })
                .at(2, p -> Mates.press(p, 0, "aurora_field")).at(60, p -> Mates.release(p, 0, "aurora_field")).shoot(10, 18, 24, 30, 44, 58, 66, 76));
        s.add(new Scene("t02-pass-it-on", Lens.still(-10, 5, 4, 0, 1, 4)).as(NewPowers.DUPLICATION).with(20).set(p -> { ServerPlayer a = Mates.join(p, NewPowers.SUNBORN, anchor.add(1, 0, -6), 0, true); DuplicationPreviewLink.post(p, anchor.add(4, 0, 2)); DuplicationPreviewLink.post(p, anchor.add(-4, 0, 1)); foe(p, 5, 8, false); foe(p, 0, 9, false); foe(p, -5, 8, false); Mates.look(a, anchor.add(0, 1, 0)); })
                .at(12, p -> { Mates.press(p, 0, "sunborn_sunshot"); Mates.release(p, 0, "sunborn_sunshot"); }).shoot(12, 13, 14, 15, 16, 17, 18, 20, 23, 28));
        s.add(new Scene("t03-fashionably-late", Lens.still(-6, 3, 4, 0, 1, 6)).as(NewPowers.DUPLICATION).with(20).set(p -> { ServerPlayer r = Mates.join(p, NewPowers.REDSHIFT, anchor.add(3, 0, 13), 0, true); RedshiftPreviewLink.ran(r, anchor.add(3, 0, -1.5), anchor.add(3, 0, 13)); DuplicationPreviewLink.post(p, anchor.add(3.2, 0, 6)); }).shoot(6, 14, 22, 34, 50));
        s.add(new Scene("t04-on-three", Lens.still(-6, 2.6, -2.6, 0, 1.4, 0)).as(NewPowers.HEAVYWEIGHT).with(20).set(p -> { ServerPlayer d = Mates.join(p, NewPowers.DUPLICATION, anchor.add(4, 0, 2), 90, true); HeavyweightPreviewLink.load(p, stone, stone, stone, stone, stone, stone); DuplicationPreviewLink.post(d, anchor.add(0, 0, 1.5)); DuplicationPreviewLink.post(d, anchor.add(0, 0, -1.5)); }).shoot(10, 20, 30, 44));
        s.add(new Scene("t05-green-fingers", Lens.still(-6, 3, 1, 1, 1, 5)).as(NewPowers.DUPLICATION).with(20).set(p -> { ServerPlayer g = Mates.join(p, NewPowers.OVERGROWTH, anchor.add(4, 0, 1), 0, true); Mates.look(g, anchor.add(2, 0, 6)); Mates.press(p, 0, "overgrowth_tree"); Mates.release(p, 0, "overgrowth_tree"); DuplicationPreviewLink.post(p, anchor.add(.4, 0, 5)); }).shoot(16, 30, 50, 80, 110));
        // And what isn't there is there, as soon as one of them says so: a wolf scratched behind the ears, a wall leaned on.
        s.add(new Scene("t06-ask-anybody", Lens.still(-3.4, 2, .6, .2, .8, 3.6)).as(NewPowers.MIRAGE).with(20).set(p -> { ServerPlayer d = Mates.join(p, NewPowers.DUPLICATION, anchor.add(3, 0, 0), 0, true); foe(p, 0, 10, false); MiragePreviewLink.wolf(p, anchor.add(0, 0, 3.6), 0); DuplicationPreviewLink.post(d, anchor.add(.9, 0, 3.6)); }).shoot(4, 8, 14, 20, 28, 40));
        s.add(new Scene("t07-ask-anybody-wall", Lens.still(-5, 2.6, 1, 0, 1.2, 5)).as(NewPowers.MIRAGE).with(20).set(p -> { ServerPlayer d = Mates.join(p, NewPowers.DUPLICATION, anchor.add(3, 0, 0), 0, true); foe(p, 0, 12, false); look(p, 0, 0, 5); DuplicationPreviewLink.post(d, anchor.add(1, 0, 3.8)); }).tap("mirage_false_front").shoot(6, 14, 22, 30, 44));
        return s;
    }

    /** {@code power}'s holder with the other one of the pair on their left, both looking on: a hand held out, and taken ten ticks later. */
    private static Scene blue(String name, Lens lens, ResourceLocation power) {
        return new Scene(name, lens).as(power).with(30).set(p -> {
            Mates.join(p, power.equals(NewPowers.AURORA) ? NewPowers.SUNBORN : NewPowers.AURORA, anchor.add(1.9, 0, -.5), 0, true);
            foe(p, .4, 9, true); foe(p, 1.6, 11, false);
            com.jayptucker.heroesevolved.combat.PowerCombos.resetCooldown(p);
            Minecraft.getInstance().execute(() -> Minecraft.getInstance().gui.getChat().clearMessages(false));
        }).at(0, p -> pressed(name, com.jayptucker.heroesevolved.combo.TrueBlue.press(p), p)).at(10, p -> pressed(name, com.jayptucker.heroesevolved.combo.TrueBlue.press(Mates.one(0)), p))
                .each(-9, 140, p -> carries(Mates.one(0), power.equals(NewPowers.AURORA) ? NewPowers.SUNBORN : NewPowers.AURORA));
    }
    /** A mate isn't in the server's list, so nobody is told what they carry: this client is told here, or they'd stand there plain. */
    private static void carries(ServerPlayer mate, ResourceLocation power) {
        int full = power.equals(NewPowers.AURORA) ? 200 : 1000, id = mate.getId();
        Minecraft.getInstance().execute(() -> com.jayptucker.heroesevolved.client.ClientReserves.update(
                new com.jayptucker.heroesevolved.network.ReserveStatePayload(id, power.getPath(), full, full, 0, 0, NewPowers.growth(30), 0, 0)));
    }
    private static void pressed(String name, boolean did, ServerPlayer p) { if (!did) PreviewQuiet.report("NEW_POWERS FAIL " + name + ": the hand was refused"); }

    /** Rock with ore in it, for a beam to go through. */
    private static void hill(ServerPlayer p) {
        for (int x = -4; x <= 5; x++) for (int z = 15; z <= 22; z++) for (int y = 0; y < 6 - Math.abs(x) / 2; y++)
            block(p, x, y, z, ((x * 7 + z * 5 + y * 11) % 13 == 0 ? net.minecraft.world.level.block.Blocks.GOLD_ORE : (x + z * 3 + y) % 7 == 0 ? net.minecraft.world.level.block.Blocks.ANDESITE : net.minecraft.world.level.block.Blocks.STONE).defaultBlockState());
    }

    /** Someone who stands there with no plans of their own, but can be thrown, pulled and lifted. */
    static Mob foe(ServerPlayer p, double dx, double dz, boolean armoured) { return foe(p, EntityType.PILLAGER, dx, dz, armoured); }
    static Mob foe(ServerPlayer p, EntityType<? extends Mob> type, double dx, double dz, boolean armoured) {
        Mob foe = type.create(p.serverLevel());
        // A pillager wears no armour that shows; a piglin does, but thinks with its brain and turns out here.
        if (foe instanceof net.minecraft.world.entity.monster.piglin.Piglin piglin) { piglin.setImmuneToZombification(true); piglin.getBrain().removeAllBehaviors(); }
        foe.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        foe.goalSelector.removeAllGoals(g -> true);
        foe.targetSelector.removeAllGoals(g -> true);
        foe.setPersistenceRequired();
        float yaw = (float) Math.toDegrees(Math.atan2(dx, -dz));
        foe.moveTo(anchor.x + dx, anchor.y, anchor.z + dz, yaw, 0);
        foe.setYHeadRot(yaw); foe.yBodyRot = yaw;
        foe.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
        foe.setHealth(400);
        if (armoured) {
            foe.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
            foe.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
            foe.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
        }
        p.serverLevel().addFreshEntity(foe);
        ACTORS.add(foe);
        return foe;
    }
    static void wolf(ServerPlayer p, double dx, double dz) {
        Wolf wolf = EntityType.WOLF.create(p.serverLevel());
        wolf.moveTo(anchor.x + dx, anchor.y, anchor.z + dz, 180, 0);
        wolf.setTame(true, true); wolf.setOwnerUUID(p.getUUID()); wolf.setOrderedToSit(true); wolf.setInSittingPose(true);
        p.serverLevel().addFreshEntity(wolf);
        ACTORS.add(wolf);
    }
    /** One from anywhere round them, straight at the middle of them. */
    private static void arrowFrom(ServerPlayer p, double dx, double dz) {
        arrow(p, dx, dz);
        ACTORS.getLast().setDeltaMovement(new Vec3(-dx, 0, -dz).normalize().scale(1.1));
    }
    static void arrow(ServerPlayer p, double dx, double dz) {
        LivingEntity by = (LivingEntity) ACTORS.stream().filter(a -> a instanceof net.minecraft.world.entity.monster.Pillager).findFirst().orElse(null);
        Arrow arrow = new Arrow(p.serverLevel(), anchor.x + dx, anchor.y + 1.3, anchor.z + dz, new ItemStack(Items.ARROW), null);
        arrow.setOwner(by); arrow.setNoGravity(true);
        arrow.setDeltaMovement(0, 0, -1.1);
        p.serverLevel().addFreshEntity(arrow);
        ACTORS.add(arrow);
    }

    private static void reset(ServerPlayer p, Scene scene, int number) {
        // A Super still going refuses the next one, and its last blow would land in the next scene.
        Ultimates.stop(p);
        Casts.forget(p); com.jayptucker.heroesevolved.expansion.Signatures.forget(p); Soaring.stop(p, false); FightingStyles.forget(p);
        ACTORS.forEach(Entity::discard); ACTORS.clear();
        ServerLevel world = world(p);
        if (power().equals(NewPowers.HEAVYWEIGHT) || TOGETHER) HeavyweightPreviewLink.sweep(world, anchor);
        if (TOGETHER) {
            Mates.leave(p);
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power()).unlock(power()));
            p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power()));
        }
        // Whatever a move took out of the world or put in it is back first, or it would come back over a later scene.
        com.jayptucker.heroesevolved.cryo.TemporaryBlocks.meltAll();
        BLOCKS.forEach(b -> world.removeBlock(b, false)); BLOCKS.clear();
        // Real fire spreads from one scene's ground to the next one's.
        if (power().equals(ModAbilities.PYROKINESIS_ID)) for (BlockPos b : BlockPos.betweenClosed(STAGE - 40, floor(), STAGE - 40, STAGE + 2 * SPOT + 40, floor() + 3, STAGE + 2 * SPOT + 40))
            if (world.getBlockState(b).is(net.minecraft.tags.BlockTags.FIRE)) world.setBlock(b, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 18);
        CooldownService.clearAll(p);
        int slot = number % 9;
        anchor = new Vec3(STAGE + (slot % 3) * SPOT + .5, floor(), STAGE + (slot / 3) * SPOT + .5);
        p.getServer().getAllLevels().forEach(l -> l.setDayTime(scene.time));
        PlayerProgressionService.setPowerLevel(p, scene.level);
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(power().toString(), new SkillTreeData.Build(scene.level, Set.of(scene.nodes), Map.of(), 0)));
        p.teleportTo(world, anchor.x, anchor.y, anchor.z, 0, 0);
        p.setDeltaMovement(Vec3.ZERO); p.removeAllEffects(); p.setHealth(p.getMaxHealth()); p.setSprinting(false);
        // No objective over the photographs, and no word of rewards.
        for (String id : List.copyOf(com.jayptucker.heroesevolved.journal.Objectives.progress(p).done())) com.jayptucker.heroesevolved.journal.Objectives.claim(p, id);
        p.getInventory().clearContent();
        com.jayptucker.heroesevolved.journal.Objectives.track(p, com.jayptucker.heroesevolved.journal.Objectives.HIDDEN);
        PlayerEnergyService.restore(p, 9999);
        Lodes.LODES.clear(); Daylight.DAYLIGHT.clear();
        OvergrowthPreviewLink.clear();
        if (power().equals(NewPowers.AURORA)) Lodes.LODES.fill(p); else if (power().equals(NewPowers.SUNBORN)) Daylight.DAYLIGHT.fill(p);
        else if (power().equals(NewPowers.REDSHIFT)) RedshiftPreviewLink.reset(p);
        else if (power().equals(NewPowers.HEAVYWEIGHT)) HeavyweightPreviewLink.reset(p);
        else if (power().equals(NewPowers.SHADE)) ShadePreviewLink.reset(p);
        else if (power().equals(NewPowers.OVERGROWTH)) OvergrowthPreviewLink.reset(p);
        else if (power().equals(NewPowers.ENTROPY)) com.jayptucker.heroesevolved.entropy.EntropyPreviewLink.reset(p);
        else if (power().equals(NewPowers.DUPLICATION)) DuplicationPreviewLink.reset(p);
        else if (power().equals(NewPowers.MIRAGE)) { Mates.leave(p); MiragePreviewLink.reset(p); }
        else if (power().equals(ModAbilities.ELECTROKINESIS_ID)) ElectroPreviewLink.reset(p);
        else if (power().equals(ModAbilities.PYROKINESIS_ID)) PyroPreviewLink.reset(p);
        else if (power().equals(ModAbilities.HYDROKINESIS_ID)) com.jayptucker.heroesevolved.hydro.HydroPreviewLink.reset(p);
        else if (power().equals(ModAbilities.CRYOKINESIS_ID)) com.jayptucker.heroesevolved.cryo.CryoPreviewLink.reset(p);
        else if (power().equals(ModAbilities.FLIGHT_ID)) com.jayptucker.heroesevolved.flight.FlightPreviewLink.reset(p);
        else if (power().equals(ModAbilities.RADIATION_ID)) com.jayptucker.heroesevolved.radiation.RadiationPreviewLink.reset(p);
        else if (power().equals(ModAbilities.REGENERATION_ID)) com.jayptucker.heroesevolved.regeneration.RegenPreviewLink.reset(p);
        else if (power().equals(ModAbilities.SHAPESHIFTING_ID)) com.jayptucker.heroesevolved.shapeshift.ShapePreviewLink.reset(p);
        else if (power().equals(ModAbilities.SONIC_RESONANCE_ID)) com.jayptucker.heroesevolved.sonic.SonicPreviewLink.reset(p);
        else if (power().equals(ModAbilities.SUPERSPEED_ID)) { Mates.leave(p); com.jayptucker.heroesevolved.speed.SpeedPreviewLink.reset(p); }
        else if (power().equals(ModAbilities.TELEPATHY_ID)) { Mates.leave(p); com.jayptucker.heroesevolved.telepathy.TelepathyPreviewLink.reset(p); }
        else if (power().equals(ModAbilities.MATTER_ASSEMBLY_ID)) { Mates.leave(p); com.jayptucker.heroesevolved.assembly.AssemblyPreviewLink.reset(p); }
        else if (power().equals(ModAbilities.MIMICRY_ID)) { Mates.leave(p); com.jayptucker.heroesevolved.mimicry.MimicPreviewLink.reset(p); }
        else if (power().equals(ModAbilities.INVISIBILITY_ID)) com.jayptucker.heroesevolved.invisibility.ForcePreviewLink.reset(p);
        else if (power().equals(ModAbilities.PHASING_ID)) com.jayptucker.heroesevolved.phasing.GeoPreviewLink.reset(p);
        else if (power().equals(ModAbilities.VIBE_ID)) VibePreviewLink.reset(p);
        else if (power().equals(ModAbilities.TIME_MANIPULATION_ID)) TimePreviewLink.reset(p);
        else WorldwalkingPreviewLink.reset(p);
        com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
        scene.build.accept(p);
    }

    // ------------------------------------------------------------------ on the client

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!ON) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            // No story over the photographs: no Last Day, no bunker and its alarm.
            com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.prologueEnabled.set(false);
            com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.bunkerEnabled.set(false);
            mc.options.fov().set(70);
            mc.options.renderDistance().set(7);
            if (across()) mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            for (var rule : List.of(GameRules.RULE_DAYLIGHT, GameRules.RULE_DOMOBSPAWNING, GameRules.RULE_WEATHER_CYCLE)) rules.getRule(rule).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("New-" + System.currentTimeMillis(),
                    new LevelSettings("New Powers", GameType.CREATIVE, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(73L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(across() ? WorldPresets.NORMAL : WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        // Pocket is the one thing here that opens a window.
        if (mc.screen != null && !(mc.screen instanceof com.jayptucker.heroesevolved.gui.screen.EffectsSettingsScreen) && !(mc.screen instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen)) mc.setScreen(null);
        if (++age < 100) return;
        mc.getToasts().clear();
        if (age % 20 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        if (age == 104) {
            server(mc, p -> {
                CryoChamberService.release(p);
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power()).unlock(power()));
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power()));
                p.setData(ModDataAttachments.TIME_INTRO_SEEN, true);
                p.setGameMode(GameType.SURVIVAL);
                ServerLevel world = world(p);
                for (int cx = (STAGE - 32) >> 4; cx <= (STAGE + 3 * SPOT + 48) >> 4; cx++) for (int cz = (STAGE - 32) >> 4; cz <= (STAGE + 3 * SPOT + 48) >> 4; cz++) world.setChunkForced(cx, cz, true);
                if (across()) for (int x = -62; x <= 2 * SPOT + 62; x++) for (int z = -62; z <= 2 * SPOT + 62; z++) for (int y = 1; y <= 2; y++)
                    world.setBlock(new BlockPos(STAGE + x, floor() - y, STAGE + z), (y == 1 ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK : net.minecraft.world.level.block.Blocks.DIRT).defaultBlockState(), 2);
                p.teleportTo(world, STAGE + .5, floor(), STAGE + .5, 0, 0);
            });
            Pattern only = Pattern.compile(System.getProperty("heroes.newpowers.scenes", ".*"));
            int again = Integer.getInteger("heroes.newpowers.again", 1);
            List<Scene> all = TOGETHER ? together() : power().equals(NewPowers.AURORA) ? aurora() : power().equals(NewPowers.SUNBORN) ? sunborn()
                    : power().equals(ModAbilities.ELECTROKINESIS_ID) ? RemadeScenes.electro() : power().equals(ModAbilities.MIMICRY_ID) ? MimicryScenes.all() : power().equals(ModAbilities.PYROKINESIS_ID) ? PyroScenes.all() : power().equals(ModAbilities.PHASING_ID) ? GeoScenes.all() : power().equals(ModAbilities.CRYOKINESIS_ID) ? CryoScenes.all() : power().equals(ModAbilities.FLIGHT_ID) ? FlightScenes.all() : power().equals(ModAbilities.RADIATION_ID) ? RadiationScenes.all() : power().equals(ModAbilities.INVISIBILITY_ID) ? InvisibilityScenes.all() : power().equals(ModAbilities.REGENERATION_ID) ? RegenScenes.all() : power().equals(ModAbilities.SHAPESHIFTING_ID) ? ShapeScenes.all() : power().equals(ModAbilities.SONIC_RESONANCE_ID) ? SonicScenes.all() : power().equals(ModAbilities.SUPERSPEED_ID) ? SpeedScenes.all() : power().equals(ModAbilities.TELEPATHY_ID) ? TelepathyScenes.all() : power().equals(ModAbilities.MATTER_ASSEMBLY_ID) ? AssemblyScenes.all() : power().equals(ModAbilities.TELEKINESIS_ID) ? TelekinesisScenes.all() : power().equals(ModAbilities.HYDROKINESIS_ID) ? HydroScenes.all() : power().equals(ModAbilities.VIBE_ID) ? RemadeScenes.vibe()
                    : power().equals(NewPowers.ENTROPY) ? entropy() : power().equals(NewPowers.DUPLICATION) ? duplication() : power().equals(NewPowers.MIRAGE) ? mirage() : power().equals(NewPowers.REDSHIFT) ? redshift() : power().equals(NewPowers.HEAVYWEIGHT) ? heavyweight() : power().equals(NewPowers.SHADE) ? shade() : power().equals(NewPowers.OVERGROWTH) ? overgrowth() : power().equals(ModAbilities.TIME_MANIPULATION_ID) ? time() : worldwalking();
            if (power().equals(NewPowers.AURORA) || power().equals(NewPowers.SUNBORN)) all.add(crowd());
            scenes = all.stream().filter(s -> only.matcher(s.name).find()).flatMap(s -> java.util.stream.Stream.generate(() -> s).limit(again)).toList();
        }
        // The server is seconds behind after making two worlds, and hurries to catch up: a scene photographed meanwhile runs too fast.
        if (age < (across() ? 440 : 170)) return;
        if (index < 0) { index = 0; clock = -SETTLE; stage(mc); return; }
        if (index >= scenes.size()) return;
        Scene scene = scenes.get(index);
        // A Worldwalker's old land, theirs or a friend's, is read out of another dimension: nothing starts until it is there to be seen.
        if (clock == -2 && !scene.name.startsWith("w0") && (power().equals(NewPowers.WORLDWALKING) || scene.name.startsWith("r01")) && (power().equals(NewPowers.WORLDWALKING)
                ? !com.jayptucker.heroesevolved.client.effects.setpiece.OldLandView.ready(mc.player.getId())
                : com.jayptucker.heroesevolved.client.ClientSeams.all().stream().noneMatch(x -> com.jayptucker.heroesevolved.client.effects.setpiece.OldLandView.ready(x.land)))) {
            if (++waited > 900) { PreviewQuiet.report("NEW_POWERS FAIL " + scene.name + ": the old land never came; " + com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink.searching() + "; seen by the client: "
                        + com.jayptucker.heroesevolved.client.ClientSeams.all().stream().map(x -> "seam " + x.id + " land " + x.land + (com.jayptucker.heroesevolved.client.effects.setpiece.OldLandView.ready(x.land) ? " ready" : com.jayptucker.heroesevolved.client.effects.setpiece.OldLandView.known(x.land) ? " known" : " unknown")).toList()); waited = 0; ++clock; }
            lens(mc, scene);
            return;
        }
        waited = 0;
        ++clock;
        boolean walking = clock >= scene.forwardFrom && clock < scene.forwardTo;
        mc.options.keyUp.setDown(walking);
        mc.options.keySprint.setDown(walking && scene.sprints);
        mc.options.keyJump.setDown(scene.jumps >= 0 && clock >= scene.jumps && clock < scene.jumps + 2);
        lens(mc, scene);
        var act = scene.acts.get(clock);
        if (act != null) server(mc, act);
        // The server acts on its next tick, and its word reaches the client on the one after.
        if (Boolean.getBoolean("heroes.preview.trace") && clock > -9) server(mc, p -> trace(scene.name, clock, p));
        if (scene.shots.contains(clock - 1)) capture = scene.name + "-t" + String.format("%03d", clock - 1) + ".png";
        if (clock > scene.length()) {
            mc.options.keyUp.setDown(false);
            mc.options.keySprint.setDown(false);
            if (scene.name.startsWith("walk-")) BreachWalkMeter.report(scene.name);
            if (++index >= scenes.size()) { PreviewQuiet.report("NEW_POWERS " + scenes.size() + " scenes PASS"); PreviewQuiet.quit(); return; }
            clock = -SETTLE;
            stage(mc);
        }
    }

    /** Where the server has them, and everything of theirs, a line a tick: for a move that does one thing in a test and another here. */
    private static void trace(String scene, int tick, ServerPlayer p) {
        StringBuilder b = new StringBuilder("TRACE " + scene + " " + tick + " at " + short3(p.position().subtract(anchor)) + (p.onGround() ? " ground" : " air") + " going " + short3(p.getDeltaMovement()) + (p.isSprinting() ? " sprint" : ""));
        for (var h : p.serverLevel().getEntitiesOfClass(com.jayptucker.heroesevolved.entity.HeftEntity.class, p.getBoundingBox().inflate(64))) b.append(" | load mode ").append(h.mode()).append(" at ").append(short3(h.position().subtract(anchor)));
        var own = Minecraft.getInstance().player;
        if (own != null) b.append(" | own view ").append(short3(own.position().subtract(anchor))).append(own.isPassenger() ? " riding" : "");
        System.out.println(b);
    }
    private static String short3(Vec3 v) { return String.format("%.2f,%.2f,%.2f", v.x, v.y, v.z); }

    private static void stage(Minecraft mc) {
        Scene scene = scenes.get(index);
        int number = index;
        mc.options.setCameraType(scene.lens.type);
        // Nothing of the last scene goes on into this one.
        com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.clear();
        // First person needs the HUD on, or the hand is hidden with it.
        mc.options.hideGui = !scene.hud;
        // Neither the claims' chat nor a field note over the photographs (guidance-preview has the notes).
        mc.gui.getChat().clearMessages(true);
        if (com.jayptucker.heroesevolved.client.PlayerGuidance.enabled()) com.jayptucker.heroesevolved.client.PlayerGuidance.toggle();
        server(mc, p -> reset(p, scene, number));
    }

    private static void lens(Minecraft mc, Scene scene) {
        if (scene.lens.at == null) { TempestCamera.fix(null, null); return; }
        Vec3 from = scene.lens.follows ? mc.player.position() : anchor;
        TempestCamera.fix(from.add(scene.lens.at), from.add(scene.lens.to));
    }

    /** The colours along a line of sky and a line of ground, these last three frames, and what each frame was. */
    private static final int[][] LINES = new int[3][];
    private static final String[] FRAMES = new String[3];
    private static final java.nio.ByteBuffer LINE = org.lwjgl.BufferUtils.createByteBuffer(4096 * 4);
    /**
     * Photographs are a few frames of hundreds, so a view that flashes another colour for one frame slips between them:
     * this measures every frame, and tells of one unlike both its neighbours when those are like each other.
     */
    private static void flashes(Minecraft mc, String scene) {
        var target = mc.getMainRenderTarget();
        int w = Math.min(4096, target.width), n = 24;
        int[] line = new int[n * 2 * 3];
        target.bindWrite(false);
        for (int row = 0; row < 2; row++) {
            LINE.clear();
            org.lwjgl.opengl.GL11.glReadPixels(0, (int) (target.height * (row == 0 ? .72 : .3)), w, 1, org.lwjgl.opengl.GL11.GL_RGBA, org.lwjgl.opengl.GL11.GL_UNSIGNED_BYTE, LINE);
            for (int i = 0; i < n; i++) for (int k = 0; k < 3; k++) line[(row * n + i) * 3 + k] = LINE.get((i * (w - 1) / (n - 1)) * 4 + k) & 255;
        }
        System.arraycopy(LINES, 1, LINES, 0, 2); System.arraycopy(FRAMES, 1, FRAMES, 0, 2);
        LINES[2] = line; FRAMES[2] = scene + " tick " + clock + " frame " + mc.getFrameTimeNs() / 1000000 + " ms";
        if (LINES[0] == null || !FRAMES[0].startsWith(scene + " ")) return;
        double off = 0, apart = 0;
        for (int i = 0; i < line.length; i++) { off += Math.abs(LINES[1][i] - (LINES[0][i] + line[i]) / 2.0); apart += Math.abs(LINES[0][i] - line[i]); }
        off /= line.length; apart /= line.length;
        if (off > 9 && apart < off * .6) System.out.println("PREVIEW_FLASH " + FRAMES[1] + " off=" + Math.round(off) + " apart=" + Math.round(apart)
                + " left " + LINES[0][0] + "," + LINES[0][1] + "," + LINES[0][2] + " > " + LINES[1][0] + "," + LINES[1][1] + "," + LINES[1][2] + " > " + line[0] + "," + line[1] + "," + line[2]);
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if (FLASHES && scenes != null && index >= 0 && index < scenes.size() && clock >= 0) flashes(Minecraft.getInstance(), scenes.get(index).name);
        if (scenes != null && index >= 0 && index < scenes.size()) BreachWalkMeter.frame(clock >= 0 && scenes.get(index).name.startsWith("walk-"));
        if (capture == null) return;
        Minecraft mc = Minecraft.getInstance();
        Path path = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Files.createDirectories(path.getParent());
            image.writeToFile(path);
        } catch (Exception e) {
            throw new IllegalStateException("Could not capture the preview", e);
        } finally {
            capture = null;
        }
    }
}

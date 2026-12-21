package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.aurora.Lodes;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Soaring;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.Loadout;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.sunborn.Daylight;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Photographs Aurora or Sunborn (flag {@code heroes.preview.newpowers}, {@code tools/new-powers-preview.init.gradle}): a
 * list of scenes, each staged afresh in a flat world 150 blocks from the spawn bunker, pressing the real keys on the
 * server and shooting at set ticks after the press. To add a move, add a {@link Scene} to {@link #aurora} or
 * {@link #sunborn}; nothing else changes. A press that is refused fails the run.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class NewPowersPreview {
    private static final boolean ON = Boolean.getBoolean("heroes.preview.newpowers");
    private static final int STAGE = 150, SPOT = 14, SETTLE = 14, GAP = 4;
    private static final int NOON = 6000, DUSK = 12700, NIGHT = 18000;

    /** Where the photograph is taken from: at {@code at}, looking at {@code to}, both from the wielder's feet. */
    private record Lens(Vec3 at, Vec3 to, boolean follows, CameraType type) {
        static Lens still(double x, double y, double z, double lx, double ly, double lz) { return new Lens(new Vec3(x, y, z), new Vec3(lx, ly, lz), false, CameraType.THIRD_PERSON_BACK); }
        static Lens along(double x, double y, double z, double lx, double ly, double lz) { return new Lens(new Vec3(x, y, z), new Vec3(lx, ly, lz), true, CameraType.THIRD_PERSON_BACK); }
    }
    private static final Lens SIDE = Lens.still(-7, 2.4, 3.4, 0, 1.1, 3.4), WIDE = Lens.still(-13, 5, 5, 0, 2, 6), FAR = Lens.still(-20, 9, 4, 0, 4, 7),
            FRONT = Lens.still(-4.2, 2.1, 5.2, 0, 1.1, .8), CLOSE = Lens.still(-2.6, 1.7, 2.6, 0, 1.15, 0),
            BACK = new Lens(null, null, false, CameraType.THIRD_PERSON_BACK), FIRST = new Lens(null, null, false, CameraType.FIRST_PERSON);

    private static final class Scene {
        final String name; final Lens lens;
        int time = NOON, level = 12;
        String[] nodes = {};
        boolean hud;
        Consumer<ServerPlayer> build = p -> {};
        final TreeMap<Integer, Consumer<ServerPlayer>> acts = new TreeMap<>();
        final List<Integer> shots = new ArrayList<>();
        int forwardFrom = -1, forwardTo = -1;
        Scene(String name, Lens lens) { this.name = name; this.lens = lens; }
        Scene time(int t) { time = t; return this; }
        Scene hud() { hud = true; return this; }
        Scene with(int level, String... nodes) { this.level = level; this.nodes = nodes; return this; }
        Scene set(Consumer<ServerPlayer> b) { build = build.andThen(b); return this; }
        Scene at(int tick, Consumer<ServerPlayer> act) { acts.merge(tick, act, Consumer::andThen); return this; }
        Scene tap(String move) { return at(0, p -> { press(p, name, move); release(p, move); }); }
        Scene tap(int tick, String move) { return at(tick, p -> { press(p, name, move); release(p, move); }); }
        Scene hold(String move, int until) { return at(0, p -> press(p, name, move)).at(until, p -> release(p, move)); }
        Scene walk(int from, int to) { forwardFrom = from; forwardTo = to; return this; }
        Scene shoot(int... ticks) { for (int t : ticks) shots.add(t); return this; }
        int length() { return Math.max(shots.isEmpty() ? 0 : shots.getLast(), acts.isEmpty() ? 0 : acts.lastKey()) + GAP; }
    }

    private static final List<Entity> ACTORS = new ArrayList<>();
    private static final List<BlockPos> BLOCKS = new ArrayList<>();
    private static List<Scene> scenes;
    private static boolean started;
    private static int startup, age, index = -1, clock;
    private static String capture;
    private static Vec3 anchor = Vec3.ZERO;

    private static ResourceLocation power() { return ResourceLocation.fromNamespaceAndPath("heroesevolved", System.getProperty("heroes.newpowers.power", "aurora")); }

    // ------------------------------------------------------------------ the scenes

    private static List<Scene> aurora() {
        String pull = "aurora_pull", ribbons = "aurora_ribbons", volley = "aurora_volley", repulse = "aurora_repulse", field = "aurora_field";
        List<Scene> s = new ArrayList<>();
        s.add(new Scene("a01-orbit-noon", CLOSE).shoot(10));
        s.add(new Scene("a02-orbit-night", CLOSE).time(NIGHT).with(30).shoot(10));
        s.add(new Scene("a03-orbit-hud", BACK).time(DUSK).hud().set(p -> foe(p, 1, 6, true)).shoot(10));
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
        s.add(new Scene("j02-magnetosphere", FAR).with(20).set(p -> foe(p, 0, 9, true)).at(0, p -> ultimate(p, "aurora_magnetosphere")).at(30, p -> arrow(p, 0, 9)).shoot(10, 34, 42));
        s.add(new Scene("j03-northern-lights", Lens.still(-4, 1.5, -14, 0, 14, 10)).time(NIGHT).with(20).at(0, p -> ultimate(p, "aurora_northern_lights")).shoot(20, 60));
        s.add(new Scene("j04-northern-lights-noon", Lens.still(-4, 1.5, -14, 0, 12, 10)).with(20).at(0, p -> ultimate(p, "aurora_northern_lights")).shoot(60));
        s.add(new Scene("k01-style", SIDE).set(p -> foe(p, 0, 2.6, true)).at(0, NewPowersPreview::strike).at(9, NewPowersPreview::strike).at(18, NewPowersPreview::strike).at(27, NewPowersPreview::strike).at(36, NewPowersPreview::strike).shoot(2, 11, 20, 29, 38));
        s.add(new Scene("k02-dodge", SIDE).set(p -> foe(p, 0, 3, true)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.BACK)).shoot(2, 5, 9));
        return s;
    }

    private static List<Scene> sunborn() {
        String shot = "sunborn_sunshot", glass = "sunborn_burning_glass", flash = "sunborn_flash", spot = "sunborn_sunspot", prism = "sunborn_prism";
        List<Scene> s = new ArrayList<>();
        s.add(new Scene("a01-veins-noon", CLOSE).shoot(10));
        s.add(new Scene("a02-veins-night", CLOSE).time(NIGHT).with(30).shoot(10));
        s.add(new Scene("a03-veins-hud", BACK).time(DUSK).hud().set(p -> foe(p, 1, 6, false)).shoot(10));
        s.add(new Scene("b01-shot", SIDE).set(p -> foe(p, 0, 8, false)).tap(shot).shoot(1, 3, 4, 6, 9));
        s.add(new Scene("b02-heavy", SIDE).set(p -> foe(p, 0, 8, false)).hold(shot, 27).shoot(10, 25, 29, 31, 34));
        s.add(new Scene("b03-six-gun", SIDE).time(DUSK).with(12, "sunborn_six_gun").set(p -> foe(p, 0, 8, false)).hold(shot, 45).shoot(9, 11, 17, 22, 26, 29, 38));
        s.add(new Scene("b04-long-gun", WIDE).with(12, "sunborn_long_gun").set(p -> { foe(p, 0, 7, false); foe(p, 0, 12, false); }).hold(shot, 27).shoot(20, 29, 31, 33));
        s.add(new Scene("b05-shot-first", FIRST).hud().set(p -> foe(p, 0, 8, false)).tap(shot).shoot(1, 3, 5, 9));
        s.add(new Scene("b06-air-hang", SIDE).set(p -> foe(p, 0, 7, false)).at(-4, p -> Casts.launch(p, new Vec3(0, .75, 0))).tap(shot).shoot(2, 6, 10));
        s.add(new Scene("b07-halo", SIDE).with(12, "sunborn_halo_rounds").set(p -> foe(p, 0, 6, false)).tap(shot).at(12, p -> { CooldownService.clearAll(p); press(p, "halo", shot); release(p, shot); }).at(24, p -> { CooldownService.clearAll(p); press(p, "halo", shot); release(p, shot); }).shoot(8, 20, 27, 29, 32));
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
        s.add(new Scene("k01-style", SIDE).set(p -> foe(p, 0, 6, false)).at(0, NewPowersPreview::strike).at(9, NewPowersPreview::strike).at(18, NewPowersPreview::strike).at(27, NewPowersPreview::strike).at(36, NewPowersPreview::strike).shoot(1, 3, 11, 20, 29, 38));
        s.add(new Scene("k02-dodge", SIDE).set(p -> foe(p, 0, 4, false)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.LEFT)).shoot(2, 5, 9));
        return s;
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
    private static void press(ServerPlayer p, String scene, String move) {
        var result = AbilityUseService.activateAction(p, key(p, move), false);
        if (result != AbilityUseResult.SUCCESS) PreviewQuiet.report("NEW_POWERS FAIL " + scene + ": " + move + " refused: " + result);
    }
    private static void release(ServerPlayer p, String move) { AbilityUseService.releaseAction(p, key(p, move)); }
    /** The first of the two may have nothing to do by itself, so a refusal here is no fault. */
    private static void both(ServerPlayer p, String a, String b) { for (String k : new String[] {a, b}) AbilityUseService.activateAction(p, key(p, k), false); release(p, a); release(p, b); }
    private static void ultimate(ServerPlayer p, String mechanic) {
        if (!Ultimates.cast(new AbilityUseContext(p, power(), 5, false), mechanic)) PreviewQuiet.report("NEW_POWERS FAIL " + mechanic + " refused");
    }
    private static void strike(ServerPlayer p) {
        LivingEntity foe = (LivingEntity) ACTORS.getFirst();
        FightingStyles.strikeInput(p, foe.getId());
    }
    private static void charge(ServerPlayer p) {
        if (power().equals(NewPowers.AURORA)) { Lodes.LODES.fill(p); Lodes.LODES.glow(p, 1); Lodes.LODES.sync(p, true); }
        else { Daylight.DAYLIGHT.fill(p); Daylight.DAYLIGHT.glow(p, 1); Daylight.DAYLIGHT.sync(p, true); }
    }
    private static void look(ServerPlayer p, double x, double y, double z) {
        Vec3 to = anchor.add(x, y, z).subtract(anchor.add(0, p.getEyeHeight(), 0));
        float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z)), pitch = (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance()));
        p.teleportTo(p.serverLevel(), anchor.x, anchor.y, anchor.z, yaw, pitch);
    }
    private static void block(ServerPlayer p, int x, int y, int z, BlockState state) {
        BlockPos at = BlockPos.containing(anchor.add(x, y, z));
        p.serverLevel().setBlockAndUpdate(at, state);
        BLOCKS.add(at);
    }

    /** Someone who stands there with no plans of their own, but can be thrown, pulled and lifted. */
    private static Mob foe(ServerPlayer p, double dx, double dz, boolean armoured) {
        Mob foe = EntityType.PILLAGER.create(p.serverLevel());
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
    private static void wolf(ServerPlayer p, double dx, double dz) {
        Wolf wolf = EntityType.WOLF.create(p.serverLevel());
        wolf.moveTo(anchor.x + dx, anchor.y, anchor.z + dz, 180, 0);
        wolf.setTame(true, true); wolf.setOwnerUUID(p.getUUID()); wolf.setOrderedToSit(true); wolf.setInSittingPose(true);
        p.serverLevel().addFreshEntity(wolf);
        ACTORS.add(wolf);
    }
    private static void arrow(ServerPlayer p, double dx, double dz) {
        LivingEntity by = (LivingEntity) ACTORS.stream().filter(a -> a instanceof net.minecraft.world.entity.monster.Pillager).findFirst().orElse(null);
        Arrow arrow = new Arrow(p.serverLevel(), anchor.x + dx, anchor.y + 1.3, anchor.z + dz, new ItemStack(Items.ARROW), null);
        arrow.setOwner(by); arrow.setNoGravity(true);
        arrow.setDeltaMovement(0, 0, -1.1);
        p.serverLevel().addFreshEntity(arrow);
        ACTORS.add(arrow);
    }

    private static void reset(ServerPlayer p, Scene scene, int number) {
        Casts.forget(p); com.jayptucker.heroesevolved.expansion.Signatures.forget(p); Soaring.stop(p, false); FightingStyles.forget(p);
        ACTORS.forEach(Entity::discard); ACTORS.clear();
        ServerLevel world = p.getServer().overworld();
        BLOCKS.forEach(b -> world.removeBlock(b, false)); BLOCKS.clear();
        CooldownService.clearAll(p);
        int slot = number % 9;
        anchor = new Vec3(STAGE + (slot % 3) * SPOT + .5, -60, STAGE + (slot / 3) * SPOT + .5);
        world.setDayTime(scene.time);
        PlayerProgressionService.setPowerLevel(p, scene.level);
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(power().toString(), new SkillTreeData.Build(scene.level, Set.of(scene.nodes), Map.of(), 0)));
        p.teleportTo(world, anchor.x, anchor.y, anchor.z, 0, 0);
        p.setDeltaMovement(Vec3.ZERO); p.removeAllEffects(); p.setHealth(p.getMaxHealth()); p.setSprinting(false);
        PlayerEnergyService.restore(p, 9999);
        Lodes.LODES.clear(); Daylight.DAYLIGHT.clear();
        if (power().equals(NewPowers.AURORA)) Lodes.LODES.fill(p); else Daylight.DAYLIGHT.fill(p);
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
            mc.options.fov().set(70);
            mc.options.renderDistance().set(7);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            for (var rule : List.of(GameRules.RULE_DAYLIGHT, GameRules.RULE_DOMOBSPAWNING, GameRules.RULE_WEATHER_CYCLE)) rules.getRule(rule).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("New-" + System.currentTimeMillis(),
                    new LevelSettings("New Powers", GameType.CREATIVE, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(73L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen != null) mc.setScreen(null);
        if (++age < 100) return;
        mc.getToasts().clear();
        if (age % 20 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        if (age == 104) {
            server(mc, p -> {
                CryoChamberService.release(p);
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power()).unlock(power()));
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power()));
                p.setGameMode(GameType.SURVIVAL);
                ServerLevel world = p.getServer().overworld();
                for (int cx = (STAGE - 32) >> 4; cx <= (STAGE + 3 * SPOT + 48) >> 4; cx++) for (int cz = (STAGE - 32) >> 4; cz <= (STAGE + 3 * SPOT + 48) >> 4; cz++) world.setChunkForced(cx, cz, true);
                p.teleportTo(world, STAGE + .5, -60, STAGE + .5, 0, 0);
            });
            Pattern only = Pattern.compile(System.getProperty("heroes.newpowers.scenes", ".*"));
            scenes = (power().equals(NewPowers.AURORA) ? aurora() : sunborn()).stream().filter(s -> only.matcher(s.name).find()).toList();
        }
        if (age < 170) return;
        if (index < 0) { index = 0; clock = -SETTLE; stage(mc); return; }
        if (index >= scenes.size()) return;
        Scene scene = scenes.get(index);
        ++clock;
        boolean walking = scene.forwardFrom >= 0 && clock >= scene.forwardFrom && clock < scene.forwardTo;
        mc.options.keyUp.setDown(walking);
        lens(mc, scene);
        var act = scene.acts.get(clock);
        if (act != null) server(mc, act);
        // The server acts on its next tick, and its word reaches the client on the one after.
        if (scene.shots.contains(clock - 1)) capture = scene.name + "-t" + String.format("%03d", clock - 1) + ".png";
        if (clock > scene.length()) {
            mc.options.keyUp.setDown(false);
            if (++index >= scenes.size()) { PreviewQuiet.report("NEW_POWERS " + scenes.size() + " scenes PASS"); PreviewQuiet.quit(); return; }
            clock = -SETTLE;
            stage(mc);
        }
    }

    private static void stage(Minecraft mc) {
        Scene scene = scenes.get(index);
        int number = index;
        mc.options.setCameraType(scene.lens.type);
        // First person needs the HUD on, or the hand is hidden with it.
        mc.options.hideGui = !scene.hud;
        server(mc, p -> reset(p, scene, number));
    }

    private static void lens(Minecraft mc, Scene scene) {
        if (scene.lens.at == null) { TempestCamera.fix(null, null); return; }
        Vec3 from = scene.lens.follows ? mc.player.position() : anchor;
        TempestCamera.fix(from.add(scene.lens.at), from.add(scene.lens.to));
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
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

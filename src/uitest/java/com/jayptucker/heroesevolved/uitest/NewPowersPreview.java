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
import com.jayptucker.heroesevolved.shade.ShadePreviewLink;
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
import com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Photographs Aurora, Sunborn, Worldwalking or Shade (flag {@code heroes.preview.newpowers}, {@code tools/new-powers-preview.init.gradle}): a
 * list of scenes, each staged afresh in a flat world 150 blocks from the spawn bunker, pressing the real keys on the
 * server and shooting at set ticks after the press. To add a move, add a {@link Scene} to {@link #aurora} or
 * {@link #sunborn}, {@link #worldwalking} or {@link #shade}; nothing else changes. A press that is refused fails the run.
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
    private static int startup, age, index = -1, clock, waited;
    private static String capture;
    private static Vec3 anchor = Vec3.ZERO;

    /**
     * Worldwalking is photographed where it is used: over the new world, on a wide lawn high above it, with a real old
     * Overworld behind every seam. The others stand on a flat Overworld.
     */
    private static boolean across() { return power().equals(NewPowers.WORLDWALKING); }
    private static int floor() { return across() ? 220 : -60; }
    private static ServerLevel world(ServerPlayer p) { return across() ? com.jayptucker.heroesevolved.newworld.NewWorld.world(p.getServer()) : p.getServer().overworld(); }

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
        s.add(new Scene("r01-tow", WIDE).with(20).set(p -> { com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink.friend(p, anchor.add(-2.4, 0, .5), anchor.add(.5, 1.5, 12)); look(p, .5, 1.5, 12); }).tap(20, pull).shoot(16, 24, 30, 33, 36, 42, 50));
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
        s.add(new Scene("r01-through-seams", WIDE).with(20).set(p -> { foe(p, 4, 8, false); foe(p, -4, 9, false); foe(p, 0, 11, false); com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink.friend(p, anchor.add(-2.4, 0, .5), anchor.add(0, 1.5, 4), anchor.add(3.4, 1.6, 5), anchor.add(-3.4, 1.6, 6), anchor.add(.6, 2.8, 8)); look(p, 0, 1.5, 4); })
                .at(20, p -> press(p, "seam-beam", glass)).at(56, p -> release(p, glass)).at(70, p -> { CooldownService.clearAll(p); press(p, "seam-shot", shot); release(p, shot); }).shoot(16, 34, 44, 54, 71, 73, 75));
        s.add(new Scene("k01-style", SIDE).set(p -> foe(p, 0, 6, false)).at(0, NewPowersPreview::strike).at(9, NewPowersPreview::strike).at(18, NewPowersPreview::strike).at(27, NewPowersPreview::strike).at(36, NewPowersPreview::strike).shoot(1, 3, 11, 20, 29, 38));
        s.add(new Scene("k02-dodge", SIDE).set(p -> foe(p, 0, 4, false)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.LEFT)).shoot(2, 5, 9));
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
        // The whole sword, and Hiro's beside it to compare the hold and the edge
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
        s.add(new Scene("h15-whole-style", SIDE).with(22).set(p -> { hilt(p, true); foe(p, 0, 3.4, false); }).at(0, NewPowersPreview::strike).at(9, NewPowersPreview::strike).at(18, NewPowersPreview::strike).at(27, NewPowersPreview::strike).shoot(-2, 1, 2, 4, 10, 11, 13, 19, 20, 22, 28, 30, 40));
        s.add(new Scene("h16-whole-rest", blade).with(22).set(p -> hilt(p, true)).shoot(-4, 10));
        s.add(new Scene("h17-katana-rest", blade).with(22).set(WorldwalkingPreviewLink::katana).shoot(-4, 10));
        s.add(new Scene("h18-whole-rest-first", FIRST).hud().with(30).set(p -> hilt(p, true)).shoot(-4, 10));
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
        s.add(new Scene("m08-old-self-rings", FIRST).with(26).set(behind).at(0, p -> WorldwalkingPreviewLink.self(p, "quake")).shoot(20, 21, 22, 24, 27));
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
        s.add(new Scene("o03-in-tune", SIDE).with(20).set(p -> { hilt(p, false); WorldwalkingPreviewLink.crack(p); block(p, 0, 0, 2, net.minecraft.world.level.block.Blocks.BELL.defaultBlockState()); look(p, 0, .6, 2); }).at(0, p -> WorldwalkingPreviewLink.bell(p, BlockPos.containing(anchor.add(0, 0, 2)))).shoot(1, 4, 8, 14));
        s.add(new Scene("k01-style", SIDE).set(p -> foe(p, 0, 2.6, false)).at(0, NewPowersPreview::strike).at(9, NewPowersPreview::strike).at(18, NewPowersPreview::strike).at(27, NewPowersPreview::strike).shoot(1, 2, 4, 10, 11, 13, 19, 20, 22, 28, 30));
        s.add(new Scene("k02-dodge", Lens.still(-7, 2.4, -1, 0, 1, -1)).set(p -> foe(p, 0, 3, false)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.BACK)).shoot(1, 2, 4, 6, 9));
        s.add(new Scene("k03-dodge-left", Lens.still(2.2, 2.4, 7.5, 2.2, 1, 0)).set(p -> foe(p, 0, 4, false)).at(0, p -> FightingStyles.dodge(p, FightingStyles.Dodge.LEFT)).shoot(1, 2, 4, 6, 9));
        return s;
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
        else if (power().equals(NewPowers.SUNBORN)) { Daylight.DAYLIGHT.fill(p); Daylight.DAYLIGHT.glow(p, 1); Daylight.DAYLIGHT.sync(p, true); }
        else if (power().equals(NewPowers.SHADE)) ShadePreviewLink.swell(p);
        else WorldwalkingPreviewLink.crack(p);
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
        ServerLevel world = world(p);
        BLOCKS.forEach(b -> world.removeBlock(b, false)); BLOCKS.clear();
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
        if (power().equals(NewPowers.AURORA)) Lodes.LODES.fill(p); else if (power().equals(NewPowers.SUNBORN)) Daylight.DAYLIGHT.fill(p);
        else if (power().equals(NewPowers.SHADE)) ShadePreviewLink.reset(p);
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
        if (mc.screen != null && !(mc.screen instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen)) mc.setScreen(null);
        if (++age < 100) return;
        mc.getToasts().clear();
        if (age % 20 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        if (age == 104) {
            server(mc, p -> {
                CryoChamberService.release(p);
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power()).unlock(power()));
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power()));
                p.setGameMode(GameType.SURVIVAL);
                ServerLevel world = world(p);
                for (int cx = (STAGE - 32) >> 4; cx <= (STAGE + 3 * SPOT + 48) >> 4; cx++) for (int cz = (STAGE - 32) >> 4; cz <= (STAGE + 3 * SPOT + 48) >> 4; cz++) world.setChunkForced(cx, cz, true);
                if (across()) for (int x = -62; x <= 2 * SPOT + 62; x++) for (int z = -62; z <= 2 * SPOT + 62; z++) for (int y = 1; y <= 2; y++)
                    world.setBlock(new BlockPos(STAGE + x, floor() - y, STAGE + z), (y == 1 ? net.minecraft.world.level.block.Blocks.GRASS_BLOCK : net.minecraft.world.level.block.Blocks.DIRT).defaultBlockState(), 2);
                p.teleportTo(world, STAGE + .5, floor(), STAGE + .5, 0, 0);
            });
            Pattern only = Pattern.compile(System.getProperty("heroes.newpowers.scenes", ".*"));
            scenes = (power().equals(NewPowers.AURORA) ? aurora() : power().equals(NewPowers.SUNBORN) ? sunborn() : power().equals(NewPowers.SHADE) ? shade() : worldwalking()).stream().filter(s -> only.matcher(s.name).find()).toList();
        }
        if (age < 170) return;
        if (index < 0) { index = 0; clock = -SETTLE; stage(mc); return; }
        if (index >= scenes.size()) return;
        Scene scene = scenes.get(index);
        // A Worldwalker's old land, theirs or a friend's, is read out of another dimension: nothing starts until it is there to be seen.
        if (clock == -2 && (power().equals(NewPowers.WORLDWALKING) || scene.name.startsWith("r01")) && (power().equals(NewPowers.WORLDWALKING)
                ? !com.jayptucker.heroesevolved.client.effects.setpiece.OldLandView.ready(mc.player.getId())
                : com.jayptucker.heroesevolved.client.ClientSeams.all().stream().noneMatch(x -> com.jayptucker.heroesevolved.client.effects.setpiece.OldLandView.ready(x.land)))) {
            if (++waited > 900) { PreviewQuiet.report("NEW_POWERS FAIL " + scene.name + ": the old land never came; " + com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink.searching() + "; seen by the client: "
                        + com.jayptucker.heroesevolved.client.ClientSeams.all().stream().map(x -> "seam " + x.id + " land " + x.land + (com.jayptucker.heroesevolved.client.effects.setpiece.OldLandView.ready(x.land) ? " ready" : com.jayptucker.heroesevolved.client.effects.setpiece.OldLandView.known(x.land) ? " known" : " unknown")).toList()); waited = 0; ++clock; }
            lens(mc, scene);
            return;
        }
        waited = 0;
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

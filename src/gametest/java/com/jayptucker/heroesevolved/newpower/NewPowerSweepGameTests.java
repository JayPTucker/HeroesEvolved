package com.jayptucker.heroesevolved.newpower;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.progression.PowerLevels;
import com.jayptucker.heroesevolved.redshift.RedshiftFixture;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Every move of the new world's powers on every way to press it (tapped, held, in the air, sprinting, sneaking, right after a
 * dodge), with each of its evolutions, and every active of both trees: each casts, plays out and lets go of everything it
 * held. What each one does is tested in {@code AuroraGameTests}, {@code SunbornGameTests},
 * {@code WorldwalkingGameTests}, {@code RedshiftGameTests} and
 * {@code ShadeGameTests},
 * {@code EntropyGameTests},
 * {@code MirageGameTests}.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class NewPowerSweepGameTests {
    private static final Map<ResourceLocation, List<String>> MOVES = Map.of(
            NewPowers.AURORA, List.of("aurora_pull", "aurora_ribbons", "aurora_volley", "aurora_repulse", "aurora_field"),
            NewPowers.SUNBORN, List.of("sunborn_sunshot", "sunborn_burning_glass", "sunborn_flash", "sunborn_sunspot", "sunborn_prism"),
            NewPowers.WORLDWALKING, List.of("worldwalking_drawing_cut", "worldwalking_step_aside", "worldwalking_sheathe", "worldwalking_exile", "worldwalking_borrowed_ground"),
            NewPowers.REDSHIFT, List.of("redshift_flyby", "redshift_orbit", "redshift_dead_stop", "redshift_wake", "redshift_bow_shock"),
            NewPowers.HEAVYWEIGHT, List.of("heavyweight_take_hold", "heavyweight_hurl", "heavyweight_come_down", "heavyweight_barge", "heavyweight_got_it"),
            NewPowers.SHADE, List.of("shade_underhand", "shade_go_under", "shade_stay_put", "shade_lights_out", "shade_hand_shadows"),
            NewPowers.OVERGROWTH, List.of("overgrowth_burr", "overgrowth_tendril", "overgrowth_spring", "overgrowth_hedge", "overgrowth_tree"),
            NewPowers.ENTROPY, List.of("entropy_handprint", "entropy_bare_hand", "entropy_give_way", "entropy_hand_it_on", "entropy_old_ground"),
            NewPowers.DUPLICATION, List.of("duplication_step_out", "duplication_all_together", "duplication_change_places", "duplication_fold_in", "duplication_scatter"),
            NewPowers.MIRAGE, List.of("mirage_cry_wolf", "mirage_come_true", "mirage_false_front", "mirage_turncoat", "mirage_tall_tale"));
    /**
     * The old world's that were made again on the same kit ({@link Remade}): the same sweeps, a smaller tree. Rewrite the Moment is left
     * out: pressed here it would take every other test back with it ({@code time/SecondsGameTests} has its six).
     */
    private static final Map<ResourceLocation, List<String>> REMADE = Map.ofEntries(
            Map.entry(ModAbilities.ELECTROKINESIS_ID, List.of("electro_chain_lightning", "electro_ball_lightning", "electro_storm_surge", "electro_ride_the_lightning", "electro_thunderstrike")),
            Map.entry(ModAbilities.PYROKINESIS_ID, List.of("pyro_flare", "pyro_flame_palm", "pyro_ring_of_fire", "pyro_backdraft", "pyro_inferno")),
            Map.entry(ModAbilities.HYDROKINESIS_ID, List.of("hydro_water_whip", "hydro_wave_rider", "hydro_crashing_wave", "hydro_octopus_form", "hydro_maelstrom")),
            Map.entry(ModAbilities.PHASING_ID, List.of("phasing_shift", "phasing_reach", "phasing_sink", "phasing_embed", "phasing_hollow")),
            Map.entry(ModAbilities.CRYOKINESIS_ID, List.of("cryo_frost_bolt", "cryo_flash_freeze", "cryo_ice_wall", "cryo_glacial_spikes", "cryo_blizzard")),
            Map.entry(ModAbilities.VIBE_ID, List.of("vibe_blast", "vibe_breach", "vibe_read", "vibe_breach_guard", "vibe_frequency_lock")),
            Map.entry(ModAbilities.TIME_MANIPULATION_ID, List.of("time_blink", "time_slow", "time_trade_places", "time_second_self")));
    /** How many skills each tree has. */
    private static final Map<ResourceLocation, Integer> SKILLS = Map.ofEntries(Map.entry(NewPowers.AURORA, 37), Map.entry(NewPowers.SUNBORN, 37), Map.entry(NewPowers.WORLDWALKING, 33), Map.entry(NewPowers.REDSHIFT, 34),
            Map.entry(NewPowers.HEAVYWEIGHT, 34), Map.entry(NewPowers.SHADE, 32), Map.entry(NewPowers.OVERGROWTH, 36), Map.entry(NewPowers.ENTROPY, 32),
            Map.entry(NewPowers.DUPLICATION, 33), Map.entry(NewPowers.MIRAGE, 33), Map.entry(ModAbilities.ELECTROKINESIS_ID, 27), Map.entry(ModAbilities.PYROKINESIS_ID, 28), Map.entry(ModAbilities.HYDROKINESIS_ID, 29), Map.entry(ModAbilities.PHASING_ID, 30), Map.entry(ModAbilities.CRYOKINESIS_ID, 30), Map.entry(ModAbilities.VIBE_ID, 26), Map.entry(ModAbilities.TIME_MANIPULATION_ID, 26));

    private static Map<ResourceLocation, List<String>> all() { Map<ResourceLocation, List<String>> all = new java.util.LinkedHashMap<>(MOVES); all.putAll(REMADE); return all; }

    @GameTestGenerator
    public static List<TestFunction> everyMoveOnEveryPress() {
        List<TestFunction> tests = new ArrayList<>();
        all().forEach((power, moves) -> {
            for (String move : moves) for (Press how : Press.values()) for (boolean held : new boolean[] {false, true}) {
                String name = move + "." + how.name().toLowerCase() + (held ? ".held" : "");
                tests.add(new TestFunction("newpower.sweep." + move, "newpower.sweep." + name, "heroesevolved:rewind_empty", Rotation.NONE,
                        240, 0, true, false, 1, 1, false, h -> press(h, power, move, how, held, 12, name)));
            }
            // The evolutions change what a held or tapped move is.
            for (SkillCatalog.Node node : SkillCatalog.nodes(power.getPath())) if (node.evolution()) for (boolean held : new boolean[] {false, true}) for (String move : moves) {
                String name = node.id() + "." + move + (held ? ".held" : "");
                tests.add(new TestFunction("newpower.evolved." + node.id(), "newpower.evolved." + name, "heroesevolved:rewind_empty", Rotation.NONE,
                        240, 0, true, false, 1, 1, false, h -> press(h, power, move, Press.TAP, held, 30, name, node.id())));
            }
        });
        return tests;
    }

    private static void press(GameTestHelper h, ResourceLocation power, String move, Press how, boolean held, int level, String name, String... nodes) {
        NewHero hero = new NewHero(h, power, level, nodes);
        var foe = hero.foe(0, 4, false);
        foe.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        hero.foe(2, 6, true);
        wolf(hero);
        // Sneaking, Sheathe calls home only the seam they look at: one has to stand there first.
        boolean seam = move.equals("worldwalking_sheathe") && how == Press.SNEAK;
        Vec3 hung = hero.p.position().add(0, 1.4, 3);
        // Spring picks what is planted: a tendril takes hold of them first.
        boolean planted = move.equals("overgrowth_spring");
        if (planted) hero.check(() -> plant(hero, foe));
        if (seam) hero.check(() -> com.jayptucker.heroesevolved.worldwalking.Seams.open(hero.p, hung, new Vec3(0, 1, 0), 2.4, 1, false, 0, 200));
        // Lights Out needs a light to look at.
        if (move.equals("shade_lights_out")) h.setBlock(8, 3, 7, net.minecraft.world.level.block.Blocks.GLOWSTONE);
        // Hooked fingers want something old, and so does what is taken back; a hand on a wall wants the wall.
        if (power.equals(NewPowers.ENTROPY)) hero.check(() -> com.jayptucker.heroesevolved.entropy.EntropyFixtures.stage(hero, foe, move, how));
        // And only one that is already out can be changed with, folded in, or pop.
        if (power.equals(NewPowers.DUPLICATION)) hero.check(() -> com.jayptucker.heroesevolved.duplication.DupFixtures.stage(hero, foe, move, how));
        // Come True wants something somebody already believes, and a doorway a real wall.
        if (power.equals(NewPowers.MIRAGE)) hero.check(() -> com.jayptucker.heroesevolved.mirage.MirageFixtures.stage(hero, foe, move, how));
        // A palm on the floor closes a line: there has to be one.
        // A Rewrite wants a past to take back, and a trade with a thing wants the thing.
        if (power.equals(ModAbilities.TIME_MANIPULATION_ID)) hero.check(() -> com.jayptucker.heroesevolved.time.TimeFixtures.stage(hero, move, how));
        if (move.equals("electro_storm_surge")) hero.check(() -> com.jayptucker.heroesevolved.electro.Circuit.link(hero.p, foe, 1, false));
        // A snatching hand wants a fire to take, and a lid wants a ring to go on.
        if (power.equals(ModAbilities.PYROKINESIS_ID)) hero.check(() -> com.jayptucker.heroesevolved.pyro.PyroFixtures.stage(hero, foe, move, how));
        // A tide has to be out before it is called.
        if (power.equals(ModAbilities.HYDROKINESIS_ID)) hero.check(() -> com.jayptucker.heroesevolved.hydro.HydroFixtures.stage(hero, foe, move, how));
        // Everything of Geokinesis wants ground to lift.
        if (power.equals(ModAbilities.PHASING_ID)) hero.check(() -> com.jayptucker.heroesevolved.phasing.GeoFixtures.stage(hero, foe, move, how));
        // Something in the ice to let go of, and a wall to ride.
        if (power.equals(ModAbilities.CRYOKINESIS_ID)) hero.check(() -> com.jayptucker.heroesevolved.cryo.CryoFixtures.stage(hero, foe, move, how));
        Runnable cast = () -> {
            if (seam) hero.look(hung);
            // Redshift: they have run here, past the foe, and their light is still behind them.
            if (power.equals(NewPowers.REDSHIFT)) RedshiftFixture.ran(hero, 12);
            if (planted) { hero.ready(); hero.look(Casts.centre(foe)); }
            switch (how) {
                case AIR -> hero.lift(1.6);
                case SPRINT -> hero.p.setSprinting(true);
                case SNEAK -> hero.p.setShiftKeyDown(true);
                case DODGE -> Press.dodge(hero.p, foe);
                default -> {}
            }
            // A wolf stands to the side: Shelter's sneaking press looks for a friend.
            if (move.equals("aurora_field") && how == Press.SNEAK) hero.look(hero.p.position().add(-2.5, 1, 3));
            // Exile takes hold of whoever is in reach.
            if (move.equals("worldwalking_exile")) foe.setPos(hero.p.position().add(0, 0, 2.4));
            if (move.equals("worldwalking_exile") && how == Press.AIR) hero.look(Casts.centre(foe));
            if (REMADE.containsKey(power)) hero.look(Casts.centre(foe));
            // Friends are folded to a place, not to a foe.
            if (move.equals("time_blink") && how == Press.SNEAK) hero.look(foe.position());
            if (power.equals(NewPowers.HEAVYWEIGHT)) com.jayptucker.heroesevolved.heavyweight.HeavyFixture.ready(hero, move, how, foe);
            // Shade looks at a body, a light, or the shade it leaves its hands in.
            if (power.equals(NewPowers.SHADE)) hero.look(Casts.centre(foe));
            if (move.equals("shade_lights_out") && how != Press.DODGE) hero.look(h.absolutePos(new net.minecraft.core.BlockPos(8, 3, 7)).getCenter());
            if (move.equals("shade_stay_put") && how == Press.SNEAK) hero.look(foe.position());
            h.assertTrue(Press.of(hero.p) == how, name + ": fixture presses " + Press.of(hero.p));
            if (power.equals(NewPowers.ENTROPY)) com.jayptucker.heroesevolved.entropy.EntropyFixtures.aim(hero, foe, move, how);
            if (power.equals(NewPowers.MIRAGE)) com.jayptucker.heroesevolved.mirage.MirageFixtures.aim(hero, foe, move, how);
            AbilityUseResult result = hero.press(move);
            h.assertTrue(result == AbilityUseResult.SUCCESS, name + " casts: " + result);
            if (!held) hero.release(move);
        };
        if (seam) hero.after(4, cast);
        else if (planted) hero.after(16, cast);
        else hero.check(cast);
        if (held) hero.after(planted ? 56 : 40, () -> hero.release(move));
        hero.finish((held ? 120 : 90) + (planted ? 20 : 0), () -> {
            // Scatter is paid for in hearts: those the one that pops had, and no more.
            float spent = move.equals("duplication_scatter") ? hero.p.getMaxHealth() / 2 : 0;
            h.assertTrue(hero.p.isAlive() && hero.p.getHealth() >= hero.p.getMaxHealth() - spent, name + " never hurts its own caster: " + hero.p.getHealth());
            h.assertFalse(Press.held(hero.p, move), name + " knows its key is up");
            // One evolution brings a real storm with it: not over everybody else's tests.
            if (List.of(nodes).contains("electrokinesis_bring_the_weather")) h.getLevel().setWeatherParameters(6000, 0, false, false);
        });
    }

    /** A tendril of the hero's takes hold of {@code foe}. */
    private static void plant(NewHero hero, net.minecraft.world.entity.LivingEntity foe) {
        hero.look(Casts.centre(foe));
        hero.ok(hero.press("overgrowth_tendril") == AbilityUseResult.SUCCESS, "Fixture: a tendril reaches for them");
        hero.release("overgrowth_tendril");
    }

    private static Wolf wolf(NewHero hero) { return friend(hero, -2.5, 3); }
    /** A tame wolf of theirs, {@code x} to the side and {@code z} ahead: a friend a move can find. */
    public static Wolf friend(NewHero hero, double x, double z) {
        Wolf wolf = EntityType.WOLF.create(hero.h.getLevel());
        wolf.moveTo(hero.p.getX() + x, hero.p.getY(), hero.p.getZ() + z, 0, 0);
        wolf.setTame(true, false);
        wolf.setOwnerUUID(hero.p.getUUID());
        wolf.setNoAi(true);
        return hero.add(wolf);
    }

    @GameTestGenerator
    public static List<TestFunction> everyActiveOfBothTrees() {
        List<TestFunction> tests = new ArrayList<>();
        for (ResourceLocation power : all().keySet()) for (SkillCatalog.Node node : SkillCatalog.nodes(power.getPath())) if (node.active())
            tests.add(new TestFunction("newpower.active." + node.id(), "newpower.active." + node.id(), "heroesevolved:rewind_empty", Rotation.NONE,
                    400, 0, true, false, 1, 1, false, h -> active(h, power, node.id())));
        return tests;
    }

    private static void active(GameTestHelper h, ResourceLocation power, String node) {
        NewHero hero = new NewHero(h, power, Remade.is(power) ? 20 : 30, node);
        var foe = hero.foe(0, 4, false);
        foe.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        NewHero friend = node.equals("sunborn_share_the_sun") || node.equals("worldwalking_take_a_hand")
                || node.equals("heavyweight_up_you_get") || node.equals("redshift_there_and_back") || node.equals("shade_under_my_shadow") || node.equals("duplication_take_it")
                || node.equals("time_manipulation_hold_that_thought") ? new NewHero(h, power, 5, true) : null;
        hero.check(() -> {
            switch (node) {
                case "aurora_hang" -> Captives.hold(hero.p, foe, Captives.How.ROOTED, 60);
                case "aurora_anchor_friend" -> { wolf(hero); hero.look(hero.p.position().add(-2.5, .6, 3)); }
                case "worldwalking_take_a_hand" -> { friend.p.setPos(hero.p.position().add(-2, 0, 2)); hero.ally(friend); hero.look(friend.p.position().add(0, 1, 0)); }
                case "redshift_there_and_back" -> { friend.p.setPos(hero.p.position().add(-3, 0, 6)); hero.ally(friend); hero.look(friend.p.position().add(0, 1, 0)); }
                case "redshift_take_the_speed" -> hero.look(hero.arrow(foe, new Vec3(0, 1.4, 2.2), new Vec3(0, 0, -.2)).position());
                case "shade_under_my_shadow", "time_manipulation_hold_that_thought" -> { friend.p.setPos(hero.p.position().add(-2, 0, 4)); hero.ally(friend); hero.look(friend.p.position().add(0, 1, 0)); }
                case "sunborn_share_the_sun" -> { friend.p.setPos(hero.p.position().add(-2, 0, 4)); hero.ally(friend); hero.look(friend.p.position().add(0, 1, 0)); }
                case "sunborn_sun_walk", "aurora_solar_wind" -> h.assertTrue(Soaring.toggle(hero.p), "Fixture: it takes off");
                case "heavyweight_up_you_get" -> { friend.p.setPos(hero.p.position().add(-2, 0, 2)); hero.ally(friend); hero.look(friend.p.position().add(0, 1, 0)); }
                case "heavyweight_carry_this" -> { com.jayptucker.heroesevolved.heavyweight.HeavyFixture.load(hero.p, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()); hero.look(Casts.centre(foe)); }
                case "heavyweight_the_whole_house" -> com.jayptucker.heroesevolved.heavyweight.HeavyFixture.house(hero, new net.minecraft.core.BlockPos(4, 2, 4));
                case "overgrowth_pocket_seed" -> { wolf(hero); hero.look(hero.p.position().add(-2.5, .6, 3)); }
                case "overgrowth_trellis" -> { wall(hero, true); hero.look(hero.p.position().add(-3, 1.6, 0)); }
                case "overgrowth_knot" -> { plant(hero, foe); hero.ready(); }
                case "entropy_carrier", "entropy_taken_apart" -> { foe.setPos(hero.p.position().add(0, 0, 2)); hero.look(Casts.centre(foe)); }
                case "entropy_thin_walls", "entropy_undercut" -> com.jayptucker.heroesevolved.entropy.EntropyFixtures.post(hero, node.equals("entropy_undercut"));
                case "duplication_take_it" -> { friend.p.setPos(hero.p.position().add(-2, 0, 4)); hero.ally(friend); hero.look(friend.p.position().add(0, 1, 0)); }
                case "duplication_errand", "duplication_even_shares" -> com.jayptucker.heroesevolved.duplication.DupFixtures.node(hero, foe, node);
                // A plain press comes back to a clock already planted.
                case "time_manipulation_spatial_anchor" -> { hero.p.setOnGround(true); h.assertTrue(com.jayptucker.heroesevolved.time.SpaceTimeService.remember(hero.p), "Fixture: a clock is planted"); }
                case "electrokinesis_kill_switch", "electrokinesis_jump_start" -> {
                    var cell = new net.minecraft.core.BlockPos(5, 3, 5);
                    h.setBlock(cell, net.minecraft.world.level.block.Blocks.BARREL);
                    com.jayptucker.heroesevolved.grid.TestMachines.consumer(h.getBlockEntity(cell), 10_000, 0);
                    foe.setPos(hero.p.position().add(3, 0, 5)); hero.look(h.absolutePos(cell).getCenter());
                }
                case "hydro_change_places" -> com.jayptucker.heroesevolved.hydro.HydroFixtures.lay(hero.p, hero.p.position().add(-2, 0, 5));
                case "phasing_foxhole" -> { com.jayptucker.heroesevolved.phasing.GeoFixtures.stage(hero, foe, node, Press.TAP); wolf(hero).setOnGround(true); hero.look(hero.p.position().add(-2.5, .6, 3)); }
                // One star is no constellation.
                case "cryokinesis_brittle_constellation" -> { hero.foe(2, 5, true); hero.look(Casts.centre(foe)); }
                case "pyrokinesis_flashover" -> foe.setRemainingFireTicks(200);
                // One string takes two.
                case "vibe_same_wavelength" -> { hero.foe(2, 5, true); hero.look(Casts.centre(foe)); }
                default -> { if (power.equals(NewPowers.MIRAGE)) com.jayptucker.heroesevolved.mirage.MirageFixtures.active(hero, foe, node); else hero.look(Casts.centre(foe)); }
            }
            if (power.equals(ModAbilities.PHASING_ID) && !node.equals("phasing_foxhole")) com.jayptucker.heroesevolved.phasing.GeoFixtures.stage(hero, foe, node, Press.TAP);
            if (node.equals("overgrowth_knot")) return;
            AbilityUseResult result = hero.press(node);
            h.assertTrue(result == AbilityUseResult.SUCCESS, node + " casts: " + result);
        });
        if (node.equals("overgrowth_knot")) {
            // It ties two or more: a second tendril takes a second foe first.
            var other = hero.foe(2, 6, true);
            hero.after(12, () -> plant(hero, other));
            hero.after(26, () -> { hero.ready(); h.assertTrue(hero.press(node) == AbilityUseResult.SUCCESS, node + " casts"); });
        }
        hero.after(30, () -> hero.release(node));
        hero.finish(220, () -> {
            h.assertTrue(hero.p.isAlive() && hero.p.getHealth() == hero.p.getMaxHealth(), node + " never hurts its own caster: " + hero.p.getHealth());
            if (node.equals("overgrowth_trellis")) wall(hero, false);
            if (friend != null) friend.clean();
        });
    }

    /** A wall four high, three to the hero's right, for vines to climb. */
    private static void wall(NewHero hero, boolean up) {
        var foot = hero.p.blockPosition().west(3);
        for (int y = 0; y < 4; y++) for (int z = -1; z <= 1; z++) hero.h.getLevel().setBlockAndUpdate(foot.offset(0, y, z),
                (up ? net.minecraft.world.level.block.Blocks.STONE : net.minecraft.world.level.block.Blocks.AIR).defaultBlockState());
    }

    /** The trees: any earlier skill of a branch opens the next, one of each evolved pair, three capstones by Level 30. */
    @GameTest(template = "rewind_empty", batch = "newpower.tree")
    public static void aTreeOpensByItsOwnRules(GameTestHelper h) {
        for (ResourceLocation power : MOVES.keySet()) {
            String path = power.getPath();
            h.assertTrue(PowerLevels.top(path) == 30 && PowerLevels.top("phasing") == 20, "A power of the new world climbs to 30, an old one to 20");
            NewHero hero = new NewHero(h, power, 30);
            hero.check(() -> {
                var p = hero.p;
                h.assertTrue(PlayerProgressionService.getPowerLevel(p) == 30, "It stands at 30: " + PlayerProgressionService.getPowerLevel(p));
                h.assertTrue(SkillTreeService.purchase(p, SkillCatalog.styles(path).getFirst().id()), "A class is chosen first");
                for (int branch = 0; branch < 4; branch++) { int b = branch; h.assertTrue(SkillCatalog.nodes(path).stream().filter(n -> n.branch() == b).count() >= 7, path + ": a full branch " + b); }
                h.assertTrue(SkillCatalog.nodes(path).size() == SKILLS.get(power), path + ": " + SkillCatalog.nodes(path).size() + " skills");
                h.assertTrue(SkillCatalog.nodes(path).stream().filter(SkillCatalog.Node::capstone).count() == 4, "A capstone at the end of each branch");
                for (SkillCatalog.Node evolved : SkillCatalog.nodes(path)) if (evolved.evolution()) {
                    SkillCatalog.Node other = SkillCatalog.find(path, evolved.rival()).orElse(null);
                    h.assertTrue(other != null && evolved.id().equals(other.rival()) && other.opensAt() == evolved.opensAt(), evolved.id() + " and its other half name each other");
                }
                SkillCatalog.Node deep = SkillCatalog.nodes(path).stream().filter(n -> n.branch() == 0 && n.capstone()).findFirst().orElseThrow();
                h.assertFalse(SkillTreeService.purchase(p, deep.id()), "Nothing learned in a branch: its end stays shut");
                // Everything in order until the points run out.
                int learned = 0, capstones = 0;
                for (SkillCatalog.Node node : SkillCatalog.nodes(path).stream().sorted(java.util.Comparator.comparingInt(SkillCatalog.Node::opensAt)).toList()) {
                    boolean rivalled = node.evolution() && SkillTreeService.has(p, node.rival());
                    boolean bought = SkillTreeService.purchase(p, node.id());
                    if (rivalled) h.assertFalse(bought, node.id() + " can't join " + node.rival() + " in one build");
                    if (bought) { learned++; if (node.capstone()) capstones++; }
                }
                h.assertTrue(learned >= 15 && capstones <= 3, "Points buy a build, not the tree: " + learned + " skills, " + capstones + " capstones");
                h.assertTrue(SkillTreeService.build(p, power).earned() == 33, "33 points at Level 30: " + SkillTreeService.build(p, power).earned());
            });
            hero.clean();
        }
        h.succeed();
    }

    /** The old world's remade trees: three branches, the top at 20, a pair of evolutions each side of it, and an end to every branch. */
    @GameTest(template = "rewind_empty", batch = "newpower.tree")
    public static void aRemadeTreeKeepsTheOldWorldsMeasure(GameTestHelper h) {
        for (ResourceLocation power : REMADE.keySet()) {
            String path = power.getPath();
            h.assertTrue(PowerLevels.top(path) == 20 && !NewPowers.is(path) && Remade.kit(path), path + " climbs to 20, on the new kit, and is no power of the new world");
            NewHero hero = new NewHero(h, power, 20);
            hero.check(() -> {
                var p = hero.p;
                h.assertTrue(SkillTreeService.purchase(p, SkillCatalog.styles(path).getFirst().id()), "A class is chosen first");
                h.assertTrue(SkillCatalog.nodes(path).size() == SKILLS.get(power), path + ": " + SkillCatalog.nodes(path).size() + " skills");
                for (int branch = 0; branch < 3; branch++) {
                    int b = branch;
                    var line = SkillCatalog.nodes(path).stream().filter(n -> n.branch() == b).toList();
                    h.assertTrue(line.size() >= 7 && line.stream().filter(SkillCatalog.Node::capstone).count() == 1, path + ": a full branch " + b + " with one end");
                    h.assertTrue(line.stream().allMatch(n -> n.opensAt() <= 20) && line.stream().mapToInt(SkillCatalog.Node::opensAt).min().orElse(99) <= 3, path + ": branch " + b + " opens early and is done by 20");
                }
                for (SkillCatalog.Node evolved : SkillCatalog.nodes(path)) if (evolved.evolution()) {
                    SkillCatalog.Node other = SkillCatalog.find(path, evolved.rival()).orElse(null);
                    h.assertTrue(other != null && evolved.id().equals(other.rival()) && other.opensAt() == evolved.opensAt(), evolved.id() + " and its other half name each other");
                }
                int learned = 0, capstones = 0;
                for (SkillCatalog.Node node : SkillCatalog.nodes(path).stream().sorted(java.util.Comparator.comparingInt(SkillCatalog.Node::opensAt)).toList())
                    if (SkillTreeService.purchase(p, node.id())) { learned++; if (node.capstone()) capstones++; }
                h.assertTrue(learned >= 10 && learned < SKILLS.get(power) && capstones <= 2, "Points buy a build, not the tree: " + learned + " skills, " + capstones + " capstones");
            });
            hero.clean();
        }
        h.succeed();
    }

    /** Each pose the new powers show has a body. */
    @GameTest(template = "rewind_empty", batch = "newpower.tree")
    public static void everyGestureMovesTheWholeBody(GameTestHelper h) {
        for (ArmPose pose : ArmPose.values()) if (pose.name().startsWith("AURORA_") || pose.name().startsWith("SUN_") || pose.name().startsWith("WW_") || pose.name().startsWith("RS_")
                || pose.name().startsWith("HEAVY_") || pose.name().startsWith("SHADE_")
                || pose.name().startsWith("OG_") || pose.name().startsWith("DUP_") || pose.name().startsWith("ELECTRO_") || pose.name().startsWith("PYRO_") || pose.name().startsWith("WATER_") || pose.name().startsWith("TIME_")) {
            boolean moves = false;
            for (float age = 0; age < 30 && !moves; age += 1) moves = !com.jayptucker.heroesevolved.motion.Gestures.body(pose, age).equals(com.jayptucker.heroesevolved.motion.BodyPose.NONE);
            h.assertTrue(moves, pose + " moves more than its arms");
        }
        h.succeed();
    }
}

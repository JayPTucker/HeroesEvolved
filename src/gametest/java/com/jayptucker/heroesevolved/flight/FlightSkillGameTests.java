package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.ability.*;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.skills.Loadout;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Learned Flight skills are distinct combat, support and traversal mechanics, including their upgrades. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class FlightSkillGameTests {
    private static final String RESCUE = "flight_0_1", SANCTUARY = "flight_sky_catch",
            ROLL = "flight_1_1", JETSTREAM = "flight_tailwind", LANCE = "flight_2_1", CLAP = "flight_thunderclap";
    /** December 2026: the actives in the places of Safe Harbor, Vector Control and Rising Pressure (now rank rewards). */
    private static final String WINDBREAK = Windbreak.NODE, CUTBACK = Cutback.NODE, SHEAR = WindShear.NODE;
    private static final Set<String> ACTIVES = Set.of(RESCUE, SANCTUARY, ROLL, JETSTREAM, LANCE, CLAP, WINDBREAK, CUTBACK, SHEAR);

    private static ServerPlayer player(GameTestHelper h) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "flight-skills")) {
            // FakePlayer's connection deliberately ignores teleports; the rescue still needs a real position change.
            @Override public void teleportTo(ServerLevel level, double x, double y, double z, float yaw, float pitch) {
                absMoveTo(x, y, z, yaw, pitch);
            }
        };
        try {
            Connection connection = p.connection.getConnection();
            Field channel = Connection.class.getDeclaredField("channel"); channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 40, 3))));
        p.setYRot(0); p.setXRot(0); p.setOnGround(false);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                .assignDormant(ModAbilities.FLIGHT_ID).unlock(ModAbilities.FLIGHT_ID));
        PlayerProgressionService.setLevel(p, 5);
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        return p;
    }

    private static void learn(ServerPlayer p, String... upgrades) {
        var ids = new HashSet<>(ACTIVES);
        ids.remove(ROLL); // Innate: nobody buys it.
        ids.addAll(Set.of(upgrades));
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(ModAbilities.FLIGHT_ID.toString(),
                new SkillTreeData.Build(5, ids, Map.of(), 6)));
    }

    /** A rank reward's move used to Rank III, which is how its reward is earned now (it can't be bought). */
    private static void rank(ServerPlayer p, String move) {
        p.setData(ModDataAttachments.POWER_JOURNEY, p.getData(ModDataAttachments.POWER_JOURNEY)
                .withUses(ModAbilities.FLIGHT_ID.getPath(), move, com.jayptucker.heroesevolved.ability.service.AbilityRanks.RANK_THREE));
    }

    private static void cleanup(ServerPlayer p, Entity... targets) {
        PowerRules.rewinding(p, false);
        FlightSkillService.forget(p);
        FlightSkillPassives.forget(p);
        DiveBombService.forget(p);
        FlightService.stopForPowerRemoval(p);
        FlightService.forgetCruise(p);
        FlightDynamicsService.forget(p);
        for (Entity target : targets) target.discard();
    }

    private static AbilityUseContext context(ServerPlayer p) { return new AbilityUseContext(p, ModAbilities.FLIGHT_ID, 5, false); }
    private static AbilityAction action(String id) { return SkillCatalog.find("flight", id).orElseThrow().action(); }
    private static void cast(GameTestHelper h, ServerPlayer p, String id) {
        h.assertTrue(action(id).canUse(context(p)), "The fixture must be able to use " + id);
        h.assertTrue(action(id).activate(context(p)) == AbilityActivationResult.SUCCESS, "The learned skill must activate: " + id);
    }
    private static void tick(ServerPlayer p, int ticks) { for (int i = 0; i < ticks; i++) FlightSkillService.tick(p); }

    private static LivingEntity target(GameTestHelper h, Vec3 at) {
        var target = EntityType.PILLAGER.create(h.getLevel());
        target.setNoAi(true); target.setNoGravity(true); target.setPersistenceRequired();
        target.moveTo(at.x, at.y, at.z, 0, 0);
        h.getLevel().addFreshEntity(target);
        return target;
    }

    private static PlayerTeam team(ServerPlayer p, LivingEntity... friends) {
        var scoreboard = p.getScoreboard();
        var team = scoreboard.addPlayerTeam("air-" + UUID.randomUUID().toString().substring(0, 8));
        scoreboard.addPlayerToTeam(p.getScoreboardName(), team);
        for (var friend : friends) scoreboard.addPlayerToTeam(friend.getScoreboardName(), team);
        return team;
    }

    private static Arrow arrow(GameTestHelper h, Entity owner, Vec3 at, Vec3 velocity) {
        Arrow arrow = new Arrow(EntityType.ARROW, h.getLevel());
        arrow.setOwner(owner); arrow.setPos(at); arrow.setDeltaMovement(velocity);
        h.getLevel().addFreshEntity(arrow);
        return arrow;
    }

    private static void aim(ServerPlayer p, Vec3 point) {
        Vec3 delta = point.subtract(p.getEyePosition());
        p.setYRot((float) Math.toDegrees(Math.atan2(-delta.x, delta.z)));
        p.setXRot((float) -Math.toDegrees(Math.atan2(delta.y, delta.horizontalDistance())));
    }

    /** A bounded patch with an obvious top surface, centered six blocks ahead. */
    private static Vec3 ground(GameTestHelper h, ServerPlayer p) {
        BlockPos center = p.blockPosition().below().offset(0, 0, 6);
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++)
            h.getLevel().setBlock(center.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 3);
        Vec3 top = Vec3.atBottomCenterOf(center.above());
        aim(p, top);
        return top;
    }

    private static void clearGround(GameTestHelper h, Vec3 top) {
        BlockPos center = BlockPos.containing(top).below();
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++)
            h.getLevel().setBlock(center.offset(x, 0, z), Blocks.AIR.defaultBlockState(), 3);
    }

    @GameTest(template = "rewind_empty", batch = "flight.skills_persistence")
    public static void allEighteenNodesCanBePurchasedByBranchAndKeepSavedActionIds(GameTestHelper h) {
        var nodes = SkillCatalog.nodes("flight").stream().filter(n -> !n.signature()).toList();
        h.assertTrue(nodes.size() == 18 && nodes.stream().filter(SkillCatalog.Node::active)
                        .map(SkillCatalog.Node::id).collect(Collectors.toSet()).equals(ACTIVES),
                "The tree keeps eighteen nodes: the six existing loadout IDs and the three actives of December 2026");
        for (int branch = 0; branch < 3; branch++) {
            ServerPlayer p = player(h);
            try {
                com.jayptucker.heroesevolved.skills.ClassTestSupport.chooseClass(h, p);
                // A whole branch ends in its capstone, which opens at Power Level 18.
                com.jayptucker.heroesevolved.progression.PlayerProgressionService.setPowerLevel(p, 18);
                int slot = 0;
                for (var node : nodes) {
                    if (node.branch() != branch) continue;
                    if (node.innate()) {
                        h.assertTrue(!SkillTreeService.purchase(p, node.id()), "An innate node is never bought: " + node.id());
                        continue;
                    }
                    h.assertTrue(SkillTreeService.purchase(p, node.id()), "A complete single-branch build must remain purchasable: " + node.id());
                    if (node.active()) h.assertTrue(SkillTreeService.equip(p, AbilitySlot.values()[slot++], node.id()), "Purchased actions must equip");
                }
                var before = p.getData(ModDataAttachments.SKILL_TREES);
                var encoded = SkillTreeData.CODEC.encodeStart(JsonOps.INSTANCE, before).getOrThrow();
                var restored = SkillTreeData.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
                h.assertTrue(before.equals(restored), "The reworked purchases and keys must survive save/load");
                p.setData(ModDataAttachments.SKILL_TREES, restored);
                for (var entry : restored.build(ModAbilities.FLIGHT_ID.toString()).slots().entrySet())
                    h.assertTrue(SkillTreeService.actions(p, ModAbilities.FLIGHT_ID).get(AbilitySlot.valueOf(entry.getKey()))
                            .definition().id().getPath().equals(entry.getValue()), "Existing saved active IDs must resolve after the rework");
            } finally { cleanup(p); }
        }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "flight.skills_rejection")
    public static void missingRescueAndGroundTargetsDoNotSpendStamina(GameTestHelper h) {
        ServerPlayer p = player(h); learn(p);
        try {
            for (String id : new String[]{RESCUE, SANCTUARY, LANCE}) {
                h.assertTrue(SkillTreeService.equip(p, AbilitySlot.PRIMARY, id), "The learned test action must equip");
                int before = PlayerEnergyService.getEnergy(p);
                h.assertTrue(AbilityUseService.activateAssignedAction(p, AbilitySlot.PRIMARY, false) == AbilityUseResult.CANNOT_USE,
                        "A missing friend or ground point must reject before payment: " + id);
                h.assertTrue(PlayerEnergyService.getEnergy(p) == before, "Rejected actions cannot spend stamina");
            }
            h.assertTrue(!FlightSkillService.canUse(p, "flight_unknown") && !FlightSkillService.canUse(p, "phasing_0_1"),
                    "Unknown and foreign action IDs must not activate Flight skill state");
            h.succeed();
        } finally { cleanup(p); }
    }

    @GameTest(template = "rewind_empty", batch = "flight.rescue")
    public static void rescueRushFindsAFriendAndTandemLiftLaunchesBoth(GameTestHelper h) {
        ServerPlayer p = player(h); learn(p, "flight_0_2"); FlightService.toggleFlight(p);
        LivingEntity friend = target(h, p.position().add(0, -2, 10));
        LivingEntity enemy = target(h, p.position().add(0, 0, 3));
        var team = team(p, friend);
        try {
            Vec3 initial = p.position();
            cast(h, p, RESCUE);
            h.assertTrue(p.position().distanceTo(initial) > 5 && p.distanceTo(friend) < 4,
                    "Rescue Rush must close on the visible teammate rather than a nearer hostile");
            h.assertTrue(friend.hasEffect(MobEffects.SLOW_FALLING) && friend.hasEffect(MobEffects.ABSORPTION),
                    "The rescued friend receives real landing protection and temporary extra health");
            h.assertTrue(friend.getDeltaMovement().y >= .5 && p.getDeltaMovement().y >= .5,
                    "Tandem Lift adds an upward launch to the rescuer and the rescued friend");
            h.assertTrue(FlightDynamicsService.momentum(p) >= 15 && enemy.getDeltaMovement().equals(Vec3.ZERO),
                    "A successful upgraded rescue banks Momentum without affecting a hostile bystander");
            h.succeed();
        } finally { p.getScoreboard().removePlayerTeam(team); cleanup(p, friend, enemy); }
    }

    @GameTest(template = "rewind_empty", batch = "flight.sanctuary")
    public static void sanctuaryHealsOnceAndDeflectsOnlyHostileShots(GameTestHelper h) {
        ServerPlayer p = player(h); learn(p); rank(p, SANCTUARY); // Safe Harbor: Wind Sanctuary's Rank III reward
        Vec3 center = ground(h, p);
        LivingEntity friend = target(h, center.add(1, 0, 0)); friend.setHealth(10);
        LivingEntity enemy = target(h, center.add(-1, 0, 0));
        var team = team(p, friend);
        Arrow hostile = arrow(h, enemy, center.add(0, 1, 3), new Vec3(0, 0, -1));
        Arrow friendly = arrow(h, p, center.add(1, 1, 3), new Vec3(0, 0, -1));
        try {
            cast(h, p, SANCTUARY); tick(p, 6);
            h.assertTrue(friend.getHealth() == 12 && friend.hasEffect(MobEffects.DAMAGE_RESISTANCE)
                            && friend.hasEffect(MobEffects.SLOW_FALLING),
                    "Safe Harbor heals each friend once and gives the sanctuary's defensive buffs");
            h.assertTrue(hostile.getDeltaMovement().z > 0 && hostile.getDeltaMovement().length() < 1,
                    "A hostile shot entering the sanctuary is bent outward and loses speed");
            h.assertTrue(friendly.getDeltaMovement().z == -1 && friendly.getOwner() == p,
                    "Friendly projectiles must pass through their own sanctuary unchanged");
            friend.setHealth(10); tick(p, 24);
            h.assertTrue(friend.getHealth() == 10, "Repeated field ticks must not turn Safe Harbor into unlimited healing");
            h.succeed();
        } finally { p.getScoreboard().removePlayerTeam(team); clearGround(h, center); cleanup(p, friend, enemy, hostile, friendly); }
    }

    @GameTest(template = "rewind_empty", batch = "flight.barrel_roll")
    public static void barrelRollDeflectsHostileShotsAndEndsItsMovementState(GameTestHelper h) {
        ServerPlayer p = player(h); learn(p); FlightService.toggleFlight(p);
        LivingEntity shooter = target(h, p.position().add(0, 0, 5));
        Arrow hostile = arrow(h, shooter, p.position().add(0, 1, 1), new Vec3(0, 0, -1));
        Arrow friendly = arrow(h, p, p.position().add(.5, 1, 1), new Vec3(0, 0, -1));
        try {
            h.assertTrue(FlightSkillService.requestRoll(p, 1) == AbilityUseResult.SUCCESS, "A double-tapped Strafe Right rolls");
            h.assertTrue(FlightSkillService.isRolling(p), "Barrel Roll starts a distinct short movement state");
            tick(p, 3);
            h.assertTrue(p.getDeltaMovement().length() > .5 && FlightSkillService.rollProgress(p) > 0,
                    "The roll has real movement and progresses its animation");
            h.assertTrue(p.getDeltaMovement().x < -.01,
                    "Facing south at yaw zero, Strafe Right must roll toward negative X");
            h.assertTrue(hostile.getDeltaMovement().z > 0,
                    "The roll deflects an incoming hostile shot");
            h.assertTrue(friendly.getDeltaMovement().z == -1, "The roll must leave the caster's own shots alone");
            h.assertTrue(FlightDynamicsService.momentum(p) == 15,
                    "The first real projectile deflection rewards the pilot");
            tick(p, 16);
            h.assertTrue(!FlightSkillService.isRolling(p), "The roll must end instead of retaining forced movement indefinitely");
            CooldownService.clearAll(p);
            h.assertTrue(FlightSkillService.requestRoll(p, -1) == AbilityUseResult.SUCCESS, "A double-tapped Strafe Left rolls");
            tick(p, 3);
            h.assertTrue(p.getDeltaMovement().x > .01, "Strafe Left must roll the other way, toward positive X");
            tick(p, 16);
            h.assertTrue(!FlightSkillService.isRolling(p), "The left roll also finishes its movement state");
            h.succeed();
        } finally { cleanup(p, shooter, hostile, friendly); }
    }

    @GameTest(template = "rewind_empty", batch = "flight.roll_passive")
    public static void everyFlyerRollsWithoutBuyingItOrGivingUpAKey(GameTestHelper h) {
        ServerPlayer p = player(h);
        PlayerProgressionService.setLevel(p, 1);
        try {
            int points = SkillCatalog.available("flight", SkillTreeService.build(p, ModAbilities.FLIGHT_ID));
            h.assertTrue(!SkillTreeService.purchase(p, ROLL), "The roll is not for sale");
            h.assertTrue(SkillCatalog.available("flight", SkillTreeService.build(p, ModAbilities.FLIGHT_ID)) == points,
                    "Trying to buy it spends nothing");
            h.assertTrue(!SkillTreeService.equip(p, AbilitySlot.PRIMARY, ROLL), "The roll cannot take an ability key");
            h.assertTrue(Loadout.available(p, ModAbilities.FLIGHT_ID).stream().noneMatch(e -> e.key().equals(ROLL)),
                    "The roll is not listed among bindable abilities");
            h.assertTrue(AbilityUseService.activateAction(p, ROLL, false) == AbilityUseResult.ACTION_NOT_ASSIGNED,
                    "A forged cast by name cannot reach the roll");
            FlightService.toggleFlight(p);
            double before = PlayerEnergyService.getStamina(p);
            h.assertTrue(FlightSkillService.requestRoll(p, 1) == AbilityUseResult.SUCCESS && FlightSkillService.isRolling(p),
                    "A level-one flyer with no skills can roll");
            double afterRoll = PlayerEnergyService.getStamina(p);
            h.assertTrue(afterRoll < before, "The roll still pays its stamina");
            // Trello, November 2026: a little stamina each time and no cooldown.
            h.assertTrue(before - afterRoll <= 4.01, "A roll costs a little stamina: " + (before - afterRoll));
            var hud = com.jayptucker.heroesevolved.network.PlayerPowerSyncService.innate(p, ModAbilities.FLIGHT_ID);
            h.assertTrue(hud.size() == 1 && hud.get(0).actionKey().equals(ROLL) && hud.get(0).cooldownTicks() == 0,
                    "The HUD is told the roll has no cooldown");
            h.assertTrue(FlightSkillService.requestRoll(p, -1) == AbilityUseResult.CANNOT_USE,
                    "A tap while a roll is under way does nothing");
            h.assertTrue(PlayerEnergyService.getStamina(p) == afterRoll, "And costs nothing");
            tick(p, 16);
            h.assertTrue(!FlightSkillService.isRolling(p), "The roll ends");
            h.assertTrue(FlightSkillService.requestRoll(p, -1) == AbilityUseResult.SUCCESS && FlightSkillService.isRolling(p),
                    "With no cooldown, the next roll goes as soon as the last one ends");
            PlayerProgressionService.setLevel(p, 5);
            com.jayptucker.heroesevolved.skills.ClassTestSupport.chooseClass(h, p);
            h.assertTrue(!SkillTreeService.purchase(p, CUTBACK), "Cutback still needs Ram Air, above the innate roll");
            h.assertTrue(SkillTreeService.purchase(p, "flight_1_0") && SkillTreeService.purchase(p, CUTBACK),
                    "With Ram Air bought, the innate roll counts as Cutback's parent");
            h.succeed();
        } finally { cleanup(p); }
    }

    /** Trello, November 2026: triple-tap Back for a backflip, the roll's twin. */
    @GameTest(template = "rewind_empty", batch = "flight.backflip")
    public static void aBackflipLoopsBackOverItselfToTheHeightItStarted(GameTestHelper h) {
        ServerPlayer p = player(h);
        try {
            FlightService.toggleFlight(p);
            Vec3 start = p.position();
            h.assertTrue(FlightSkillService.requestRoll(p, 0) == AbilityUseResult.SUCCESS && FlightSkillService.isFlipping(p),
                    "A triple-tapped Back key backflips");
            double top = start.y;
            for (int i = 0; i < 16 && FlightSkillService.isRolling(p); i++) {
                FlightSkillService.tick(p);
                p.move(MoverType.SELF, p.getDeltaMovement());
                top = Math.max(top, p.getY());
            }
            h.assertTrue(!FlightSkillService.isRolling(p), "The flip ends");
            h.assertTrue(p.getZ() < start.z - 6, "It goes back, away from where the flyer faces: " + (p.getZ() - start.z));
            h.assertTrue(top > start.y + 1.5 && Math.abs(p.getY() - start.y) < 1, "Up over the top and down to the same height: top "
                    + (top - start.y) + ", end " + (p.getY() - start.y));
            h.succeed();
        } finally { cleanup(p); }
    }

    /**
     * Trello, November 2026: past the sound barrier a flyer's boom shatters the glass round them, once a crossing. December
     * 2026: a crossing only from real slow flight, never twice within the cooldown.
     */
    @GameTest(template = "rewind_empty", batch = "flight.sound_barrier", timeoutTicks = SoundBarrier.COOLDOWN + 60)
    public static void breakingTheSoundBarrierShattersTheGlassRoundYouOnce(GameTestHelper h) {
        ServerPlayer p = player(h);
        BlockPos near = BlockPos.containing(p.position()).east(3), far = BlockPos.containing(p.position()).east(12);
        Vec3 at = p.position();
        Runnable tidy = () -> {
            SoundBarrier.forget(p);
            for (BlockPos pos : new BlockPos[]{near, near.above(), far}) h.getLevel().removeBlock(pos, false);
            cleanup(p);
        };
        try {
            FlightService.toggleFlight(p);
            h.assertTrue(FlightSpeedControl.maximumStep(1) == 1 && FlightSpeedControl.cruise(1, 2) > 1,
                    "A new flyer can already cruise, and quickly");
            h.assertTrue(Math.abs(FlightService.drainPerSecond(true) - 4 * com.jayptucker.heroesevolved.ability.PowerBalance.costScale()) < .01
                            && FlightService.drainPerSecond(false) < FlightService.drainPerSecond(true) * .5,
                    "Flying forward costs 4 a second and hovering under half of that: "
                            + FlightService.drainPerSecond(true) + " / " + FlightService.drainPerSecond(false));
            h.getLevel().setBlockAndUpdate(near, Blocks.GLASS.defaultBlockState());
            h.getLevel().setBlockAndUpdate(near.above(), Blocks.GLASS_PANE.defaultBlockState());
            h.getLevel().setBlockAndUpdate(far, Blocks.GLASS.defaultBlockState());
            for (int i = 0; i < 5; i++) SoundBarrier.check(p, at, at.add(0, 0, 2));
            h.assertTrue(h.getLevel().getBlockState(near).is(Blocks.GLASS) && SoundBarrier.booms(p) == 0,
                    "Below the barrier nothing breaks");
            for (int i = 0; i < SoundBarrier.WINDOW; i++) SoundBarrier.check(p, at, at.add(0, 0, 3));
            h.assertTrue(h.getLevel().getBlockState(near).isAir() && h.getLevel().getBlockState(near.above()).isAir()
                            && SoundBarrier.booms(p) == 1, "Past it, glass blocks and panes nearby shatter");
            h.assertTrue(h.getLevel().getBlockState(far).is(Blocks.GLASS), "Glass farther than eight blocks is left");
            h.getLevel().setBlockAndUpdate(near, Blocks.GLASS.defaultBlockState());
            for (int i = 0; i < 10; i++) SoundBarrier.check(p, at, at.add(0, 0, 3));
            h.assertTrue(h.getLevel().getBlockState(near).is(Blocks.GLASS) && SoundBarrier.booms(p) == 1,
                    "Staying past it booms only once");
            // A tick without travel and then a tick of twice as much is the client's packets bunching up, not a crossing.
            for (int i = 0; i < 10; i++) SoundBarrier.check(p, at, at.add(0, 0, i % 2 == 0 ? 0 : 6));
            // Slowing to the lowest cruise speed (1.1) is not slow enough to break it again.
            for (int i = 0; i < 40; i++) SoundBarrier.check(p, at, at.add(0, 0, FlightSpeedControl.cruise(1, 2)));
            for (int i = 0; i < 10; i++) SoundBarrier.check(p, at, at.add(0, 0, 3));
            h.assertTrue(SoundBarrier.booms(p) == 1, "Packet gaps and a slower cruise never re-arm it: " + SoundBarrier.booms(p));
            // A real slow-down re-arms it, but within the cooldown the next crossing is still quiet.
            for (int i = 0; i < SoundBarrier.REARM_TICKS + SoundBarrier.WINDOW; i++) SoundBarrier.check(p, at, at.add(0, 0, .4));
            for (int i = 0; i < 10; i++) SoundBarrier.check(p, at, at.add(0, 0, 3));
            h.assertTrue(h.getLevel().getBlockState(near).is(Blocks.GLASS) && SoundBarrier.booms(p) == 1,
                    "A crossing within five seconds of the last boom is quiet");
        } catch (RuntimeException | AssertionError e) { tidy.run(); throw e; }
        h.runAfterDelay(SoundBarrier.COOLDOWN + 2, () -> {
            try {
                for (int i = 0; i < SoundBarrier.REARM_TICKS + SoundBarrier.WINDOW; i++) SoundBarrier.check(p, at, at.add(0, 0, .4));
                for (int i = 0; i < SoundBarrier.WINDOW; i++) SoundBarrier.check(p, at, at.add(0, 0, 3));
                h.assertTrue(h.getLevel().getBlockState(near).isAir() && SoundBarrier.booms(p) == 2,
                        "Slowing down and crossing it again after the cooldown booms again: " + SoundBarrier.booms(p));
                h.succeed();
            } finally { tidy.run(); }
        });
    }

    /**
     * December 2026, the user: "when I am flying and I scroll up to increase speed, I can keep scrolling and it makes a
     * sonic boom over and over." The wheel is spun past the top, rolled down a step or two and back, dropped to a hover
     * and brought straight back, while the client's movement packets arrive unevenly (a tick with none, then two): the
     * flyer breaks the barrier once, as they first speed up, and never again.
     */
    @GameTest(template = "rewind_empty", batch = "flight.sound_barrier_scroll", timeoutTicks = 320)
    public static void scrollingTheSpeedAtTheTopBreaksTheBarrierOnce(GameTestHelper h) {
        ServerPlayer p = player(h);
        int ticks = 220;
        // Looking straight up, the world ahead is the test's own loaded chunk, so the outrun cap never holds it back.
        p.setXRot(-90);
        FlightService.toggleFlight(p);
        FlightService.setForwardInput(p, true);
        for (int i = 0; i < 4; i++) FlightService.changeSpeed(p, 1);
        double[] fastest = {0};
        for (int i = 0; i < ticks; i++) {
            int tick = i;
            h.runAfterDelay(i + 1, () -> {
                try {
                    int scroll = tick < 20 ? 0
                            : tick < 70 ? 1                                              // spun past the top
                            : tick < 130 ? switch (tick % 8) { case 0, 2 -> -1; case 4, 6 -> 1; default -> 0; } // down two, back up
                            : tick == 130 ? -4 : tick == 134 ? 4                          // to a hover and straight back
                            : tick % 2 == 0 ? 1 : -1;                                     // rolled up and down every tick
                    for (int n = 0; n < Math.abs(scroll); n++) FlightService.changeSpeed(p, Integer.signum(scroll));
                    // Stand in for the client: it moves by the velocity it is sent, but its packets bunch up.
                    int packets = tick % 5 == 2 ? 0 : tick % 5 == 3 ? 2 : 1;
                    double speed = p.getDeltaMovement().length();
                    fastest[0] = Math.max(fastest[0], speed);
                    p.setPos(p.position().add((tick % 2 == 0 ? 1 : -1) * speed * packets, 0, 0));
                    if (tick % 40 == 0) PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
                    FlightService.tick(p);
                } catch (RuntimeException e) { cleanup(p); SoundBarrier.forget(p); throw e; }
            });
        }
        h.runAfterDelay(ticks + 2, () -> {
            try {
                h.assertTrue(fastest[0] > FlightSpeedControl.cruise(4, 2) - .2, "The flyer got up to speed: " + fastest[0]);
                h.assertTrue(SoundBarrier.booms(p) == 1, "Exactly one boom, as they first sped up: " + SoundBarrier.booms(p));
                h.succeed();
            } finally { SoundBarrier.forget(p); cleanup(p); }
        });
    }

    /**
     * December 2026: the top cruise is 40% faster (Flight has few moves for a fight), sent in full past vanilla's motion
     * packet limit, and held to the old top speed while the world ahead is still loading.
     */
    @GameTest(template = "rewind_empty", batch = "flight.top_speed")
    public static void theTopCruiseIsFasterButNeverOutrunsTheWorld(GameTestHelper h) {
        double configured = com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.flightCruiseSpeed.get();
        // The old top as players flew it: eased a fifth of the way to speed(4) a tick, with vanilla's air friction
        // (x0.91 a tick) taking its share in between, it settled at 2.2 blocks a tick, not 3.
        double oldTop = .2 * FlightSpeedControl.speed(4, configured) / (1 - .8 * .91);
        double top = FlightSpeedControl.cruise(4, configured);
        h.assertTrue(top >= 1.3 * oldTop && top <= 1.6 * oldTop,
                "The top step is 30 to 60% faster than the old top really flew: " + top + " against " + oldTop);
        h.assertTrue(FlightSpeedControl.cruise(1, configured) > SoundBarrier.REARM,
                "The slowest cruise never re-arms the barrier");
        h.assertTrue(FlightSpeedControl.cruise(2, configured) < SoundBarrier.BARRIER
                        && FlightSpeedControl.cruise(3, configured) > SoundBarrier.BARRIER,
                "Only the two top steps break the sound barrier");
        ServerPlayer p = player(h);
        Vec3 home = p.position();
        try {
            // Straight up, the world ahead is the test's own chunk, which is loaded; nor does a climb need new chunks.
            p.setXRot(-90);
            h.assertTrue(Math.abs(FlightService.cruiseSpeed(p, 4, p.getLookAngle()) - top) < 1e-6,
                    "With the world ahead loaded it flies at the top speed");
            FlightService.toggleFlight(p);
            FlightService.setForwardInput(p, true);
            for (int i = 0; i < 4; i++) FlightService.changeSpeed(p, 1);
            for (int i = 0; i < 40; i++) {
                PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
                FlightService.tick(p);
                // What the player's own tick does in play (a test player is never ticked by the level): vanilla's
                // air friction, 0.91 across and 0.6 up and down in creative-style flight. It held the old top to 2.2.
                p.setDeltaMovement(p.getDeltaMovement().multiply(.91, .6, .91));
            }
            double flown = p.getDeltaMovement().length() / .6;
            h.assertTrue(flown > .97 * top, "Friction no longer holds the cruise back: " + flown + " of " + top);
            // Anything else that slows the flyer (another power's drag, a hit) still holds: only friction is undone.
            p.setDeltaMovement(p.getDeltaMovement().scale(1 / .6 * .4));
            PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
            FlightService.tick(p);
            h.assertTrue(p.getDeltaMovement().length() < .6 * top, "A slow is kept: " + p.getDeltaMovement().length());
            p.setXRot(0);
            p.setPos(home.add(4_000_000, 0, 0));
            h.assertTrue(Math.abs(FlightService.cruiseSpeed(p, 4, p.getLookAngle()) - FlightSpeedControl.OUTRUN) < 1e-6,
                    "Where the world ahead has not loaded it is held to the old top speed");
            h.succeed();
        } finally {
            p.setPos(home);
            cleanup(p);
        }
    }

    @GameTest(template = "rewind_empty", batch = "flight.roll_refusals")
    public static void aDoubleTapThatCannotRollDoesNothing(GameTestHelper h) {
        ServerPlayer p = player(h);
        ServerPlayer other = player(h);
        other.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                .assignDormant(ModAbilities.PHASING_ID).unlock(ModAbilities.PHASING_ID));
        try {
            double full = PlayerEnergyService.getStamina(p);
            h.assertTrue(FlightSkillService.requestRoll(p, 1) == AbilityUseResult.CANNOT_USE && !FlightService.hasActiveSession(p),
                    "In the air without flying, a tap neither rolls nor starts a flight");
            h.assertTrue(PlayerEnergyService.getStamina(p) == full, "A refused tap costs nothing");
            h.assertTrue(FlightSkillService.requestRoll(other, 1) == AbilityUseResult.CANNOT_USE && !FlightSkillService.isRolling(other),
                    "A forged request from another power does nothing");
            FlightService.toggleFlight(p);
            p.setOnGround(true);
            h.assertTrue(FlightSkillService.requestRoll(p, 1) == AbilityUseResult.CANNOT_USE && !FlightSkillService.isRolling(p),
                    "A flyer standing on the ground cannot roll");
            p.setOnGround(false);
            h.assertTrue(FlightSkillService.requestRoll(p, 2) == AbilityUseResult.CANNOT_USE
                            && FlightSkillService.requestRoll(p, 7) == AbilityUseResult.CANNOT_USE && !FlightSkillService.isRolling(p),
                    "A forged direction is refused");
            PlayerEnergyService.consumeUpTo(p, PlayerEnergyService.getEnergy(p));
            float health = p.getHealth();
            h.assertTrue(FlightSkillService.requestRoll(p, 1) == AbilityUseResult.INSUFFICIENT_ENERGY && !FlightSkillService.isRolling(p),
                    "Without the stamina the roll is refused");
            h.assertTrue(p.getHealth() == health, "A movement key never overexerts");
            h.succeed();
        } finally { cleanup(p); cleanup(other); }
    }

    @GameTest(template = "rewind_empty", batch = "flight.roll_old_saves")
    public static void aSaveThatBoughtBarrelRollGetsItsPointsAndKeysBack(GameTestHelper h) {
        ServerPlayer p = player(h);
        String power = ModAbilities.FLIGHT_ID.toString();
        try {
            // Key 1 holds the roll, and key 1's own ability was moved to key 6.
            var old = new SkillTreeData.Build(5, Set.of("flight_1_0", ROLL, CUTBACK),
                    Map.of("PRIMARY", ROLL, "KEY6", "base:PRIMARY"), 6);
            int spentBefore = SkillCatalog.nodes("flight").stream().filter(n -> old.learned().contains(n.id()))
                    .mapToInt(SkillCatalog.Node::cost).sum();
            // Through the save format, as a real old world would arrive: with the removed ability wheel's layout in it.
            var encoded = SkillTreeData.CODEC.encodeStart(JsonOps.INSTANCE, SkillTreeData.empty().with(power, old)).getOrThrow();
            var wheel = new com.google.gson.JsonObject();
            wheel.addProperty("position_1", ROLL); wheel.addProperty("position_2", JETSTREAM); wheel.addProperty("tap", ROLL);
            encoded.getAsJsonObject().getAsJsonObject(power).add("wheel", wheel);
            p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow());
            var build = SkillTreeService.build(p, ModAbilities.FLIGHT_ID);
            h.assertTrue(build.learned().equals(Set.of("flight_1_0", CUTBACK)), "The purchase comes off, the others stay");
            h.assertTrue(SkillCatalog.spent("flight", build) == spentBefore - 2, "Its two points come back");
            h.assertTrue(p.getData(ModDataAttachments.SKILL_TREES).build(power).equals(build), "The cleaned build is saved");
            h.assertTrue(Loadout.binding(build, 1).isEmpty() && Loadout.keyOf(build, "base:PRIMARY") == 6,
                    "Key 1 empties rather than putting one ability on two keys");
            var simple = Loadout.without(Map.of("SECONDARY", ROLL), Set.of(ROLL));
            h.assertTrue(Loadout.binding(new SkillTreeData.Build(5, Set.of(), simple), 2).equals("base:SECONDARY"),
                    "A key whose own ability is free gets it back");
            FlightService.toggleFlight(p);
            h.assertTrue(FlightSkillService.requestRoll(p, 1) == AbilityUseResult.SUCCESS, "The old owner still rolls");
            h.succeed();
        } finally { cleanup(p); }
    }

    @GameTest(template = "rewind_empty", batch = "flight.jetstream")
    public static void jetstreamBuffsFriendsPushesFoesAndStopsAtAWall(GameTestHelper h) {
        ServerPlayer p = player(h); learn(p, "flight_jetstream"); FlightService.toggleFlight(p);
        LivingEntity friend = target(h, p.position().add(0, 0, 2));
        LivingEntity enemy = target(h, p.position().add(0, 0, 3));
        LivingEntity behind = target(h, p.position().add(0, 0, 7));
        var team = team(p, friend);
        BlockPos wall = p.blockPosition().offset(0, 0, 5);
        for (int x = -2; x <= 2; x++) for (int y = 0; y <= 4; y++)
            h.getLevel().setBlock(wall.offset(x, y, 0), Blocks.STONE.defaultBlockState(), 3);
        try {
            cast(h, p, JETSTREAM); tick(p, 6);
            h.assertTrue(friend.hasEffect(MobEffects.MOVEMENT_SPEED) && friend.hasEffect(MobEffects.JUMP),
                    "A friend riding the stream receives temporary traversal buffs");
            h.assertTrue(enemy.getDeltaMovement().z > 0, "The same current pushes foes along its direction");
            h.assertTrue(behind.getDeltaMovement().equals(Vec3.ZERO), "The wind lane must not continue through solid cover");
            double granted = FlightDynamicsService.momentum(p);
            h.assertTrue(granted >= 20, "Draft Rider rewards a real teammate entering the lane");
            tick(p, 30);
            h.assertTrue(FlightDynamicsService.momentum(p) == granted, "A teammate remaining in the lane awards its Momentum once per cast");
            h.succeed();
        } finally {
            p.getScoreboard().removePlayerTeam(team); cleanup(p, friend, enemy, behind);
            for (int x = -2; x <= 2; x++) for (int y = 0; y <= 4; y++)
                h.getLevel().setBlock(wall.offset(x, y, 0), Blocks.AIR.defaultBlockState(), 3);
        }
    }

    @GameTest(template = "rewind_empty", batch = "flight.thermal")
    public static void thermalLanceWarnsThenLiftsAndRisingPressureRepeats(GameTestHelper h) {
        ServerPlayer p = player(h); learn(p); rank(p, LANCE); // Rising Pressure: Thermal Lance's Rank III reward
        Vec3 center = ground(h, p);
        LivingEntity enemy = target(h, center);
        try {
            cast(h, p, LANCE); tick(p, 6);
            h.assertTrue(enemy.getHealth() == enemy.getMaxHealth() && enemy.getDeltaMovement().equals(Vec3.ZERO),
                    "Thermal Lance must visibly mark the ground before applying force");
            tick(p, 2);
            h.assertTrue(enemy.getHealth() < enemy.getMaxHealth() && enemy.getDeltaMovement().y > .5,
                    "The first thermal pulse damages and launches a foe");
            // Move the actual hitbox between pulses; leaving a stationary test mob at the mark hides range bugs.
            for (int i = 0; i < 7; i++) {
                enemy.move(MoverType.SELF, enemy.getDeltaMovement());
                enemy.setDeltaMovement(enemy.getDeltaMovement().add(0, -.08, 0).scale(.98));
                tick(p, 1);
            }
            h.assertTrue(enemy.getY() - center.y > 3.5,
                    "The first lift must have carried the foe above the old ground-centered sphere before pulse two");
            enemy.move(MoverType.SELF, enemy.getDeltaMovement());
            enemy.setDeltaMovement(enemy.getDeltaMovement().add(0, -.08, 0).scale(.98));
            double beforeSecondPulse = enemy.getDeltaMovement().y;
            enemy.invulnerableTime = 0;
            tick(p, 1);
            h.assertTrue(enemy.getDeltaMovement().y > .9 && enemy.getDeltaMovement().y > beforeSecondPulse + .3,
                    "Rising Pressure reaches the launched foe in the vertical column and renews its upward lift eight ticks later");
            h.succeed();
        } finally { clearGround(h, center); cleanup(p, enemy); }
    }

    @GameTest(template = "rewind_empty", batch = "flight.thermal_ride")
    public static void flyingCasterCanRideThermalOncePerCast(GameTestHelper h) {
        ServerPlayer p = player(h); learn(p); rank(p, LANCE); // Rising Pressure: Thermal Lance's Rank III reward
        Vec3 center = ground(h, p);
        try {
            FlightService.toggleFlight(p);
            cast(h, p, LANCE);
            p.setPos(center.add(0, 2, 0));
            tick(p, 8);
            h.assertTrue(p.getDeltaMovement().y > .8 && FlightDynamicsService.momentum(p) == 20,
                    "A pilot inside their own column should lift and bank Momentum");
            p.setDeltaMovement(Vec3.ZERO);
            tick(p, 8);
            h.assertTrue(p.getDeltaMovement().equals(Vec3.ZERO) && FlightDynamicsService.momentum(p) == 20,
                    "Rising Pressure cannot repeatedly boost the caster or award extra Momentum");
            h.succeed();
        } finally { clearGround(h, center); cleanup(p); }
    }

    @GameTest(template = "rewind_empty", batch = "flight.vacuum")
    public static void vacuumClapPullsBeforeItsBurstAndShiftCancelsIt(GameTestHelper h) {
        ServerPlayer p = player(h); learn(p, "flight_wider_clap");
        LivingEntity enemy = target(h, p.position().add(0, 0, 7.5));
        Arrow shot = arrow(h, enemy, p.position().add(0, 1, 2), new Vec3(0, 0, -1));
        try {
            FlightService.toggleFlight(p);
            FlightDynamicsService.addMomentum(p, 55);
            cast(h, p, CLAP); tick(p, 3);
            h.assertTrue(enemy.getHealth() == enemy.getMaxHealth() && enemy.getDeltaMovement().z < 0,
                    "Eye of Storm extends Vacuum Clap's gathering pull without dealing its burst early");
            h.assertTrue(shot.getDeltaMovement().length() < 1, "Eye of Storm brakes incoming hostile projectiles during the gather");
            h.assertTrue(action(CLAP).deactivate(context(p)), "Shift + Vacuum Clap can cancel its wind-up");
            h.assertTrue(FlightDynamicsService.momentum(p) == 55, "An aborted gather keeps the reserve");
            enemy.setDeltaMovement(Vec3.ZERO); tick(p, 12);
            h.assertTrue(enemy.getHealth() == enemy.getMaxHealth(), "A canceled clap never executes its delayed burst");
            cast(h, p, CLAP); tick(p, 10);
            h.assertTrue(FlightDynamicsService.momentum(p) == 0, "The committed pressure wave spends the reserve");
            h.assertTrue(enemy.getHealth() < enemy.getMaxHealth() && enemy.getDeltaMovement().z > 0,
                    "Finishing the gather changes the pull into a damaging outward pressure wave");
            h.succeed();
        } finally { cleanup(p, enemy, shot); }
    }

    @GameTest(template = "rewind_empty", batch = "flight.slipstream_echo")
    public static void chargedSkyburstLeavesAUsableSlipstreamEcho(GameTestHelper h) {
        ServerPlayer p = player(h); learn(p, "flight_pressure_front"); FlightService.toggleFlight(p);
        LivingEntity friend = target(h, p.position().add(0, 0, 4));
        var team = team(p, friend);
        try {
            FlightSkillService.onSkyburst(p, p.position(), new Vec3(0, 0, 1), 49); tick(p, 6);
            h.assertTrue(!friend.hasEffect(MobEffects.MOVEMENT_SPEED), "A weak burst does not leave a free wind lane");
            FlightSkillService.onSkyburst(p, p.position(), new Vec3(0, 0, 1), 60); tick(p, 6);
            h.assertTrue(friend.hasEffect(MobEffects.MOVEMENT_SPEED), "Spending enough Momentum leaves a current another player can ride");
            h.succeed();
        } finally { p.getScoreboard().removePlayerTeam(team); cleanup(p, friend); }
    }

    @GameTest(template = "rewind_empty", batch = "flight.sonic_bloom")
    public static void sonicBloomIsDelayedHalfStrengthAndCannotScheduleItself(GameTestHelper h) {
        ServerPlayer p = player(h); learn(p, "flight_sound_barrier");
        LivingEntity enemy = target(h, p.position().add(0, 0, 2));
        try {
            FlightSkillService.onMeteorImpact(p, p.position(), 5, 8); tick(p, 11);
            h.assertTrue(enemy.getHealth() == enemy.getMaxHealth(), "Sonic Bloom leaves a readable delay after the original impact");
            tick(p, 1);
            h.assertTrue(Math.abs(enemy.getMaxHealth() - enemy.getHealth() - 4) < .1,
                    "The echo applies half the supplied impact damage");
            enemy.setHealth(enemy.getMaxHealth()); enemy.invulnerableTime = 0; tick(p, 30);
            h.assertTrue(enemy.getHealth() == enemy.getMaxHealth(), "The echo must not schedule another echo recursively");
            h.succeed();
        } finally { cleanup(p, enemy); }
    }

    @GameTest(template = "rewind_empty", batch = "flight.aerodynamic_upgrades")
    public static void ramAirBuildsMoreMomentumAndVectorControlChargesFaster(GameTestHelper h) {
        ServerPlayer baseline = player(h); learn(baseline);
        ServerPlayer upgraded = player(h); learn(upgraded, "flight_1_0"); rank(upgraded, "flight_launch"); // Vector Control: Skyburst's
        try {
            for (ServerPlayer p : new ServerPlayer[]{baseline, upgraded}) {
                FlightService.toggleFlight(p); FlightService.setForwardInput(p, true); FlightService.changeSpeed(p, 1);
                for (int i = 0; i < 40; i++) {
                    p.setPos(p.position().add(0, 0, 1)); p.setDeltaMovement(new Vec3(0, 0, 1));
                    FlightDynamicsService.tick(p);
                }
            }
            h.assertTrue(FlightDynamicsService.momentum(upgraded) > FlightDynamicsService.momentum(baseline) * 1.25,
                    "Ram Air must improve Momentum earned from the same actual flight, rather than a generic damage bonus");
            FlightDynamicsService.consumeMomentum(baseline); FlightDynamicsService.consumeMomentum(upgraded);
            // The simulated cruise moves both fake players beyond the template's loaded chunks.
            h.getLevel().getChunkAt(baseline.blockPosition());
            h.getLevel().getChunkAt(baseline.blockPosition().south(12));
            for (ServerPlayer p : new ServerPlayer[]{baseline, upgraded}) {
                FlightDynamicsService.pressSkyburst(p);
                for (int i = 0; i < 18; i++) FlightDynamicsService.tick(p);
                FlightDynamicsService.releaseSkyburst(p);
            }
            h.assertTrue(upgraded.getDeltaMovement().length() > baseline.getDeltaMovement().length() + .4,
                    "Vector Control reaches a stronger Skyburst in the same eighteen-tick hold" + FlightReworkGameTests.why(baseline)
                            + FlightReworkGameTests.why(upgraded));
            h.succeed();
        } finally { cleanup(baseline); cleanup(upgraded); }
    }

    @GameTest(template = "rewind_empty", batch = "flight.fall_upgrades")
    public static void featherlightAndLastSecondSaveProtectTeammates(GameTestHelper h) {
        ServerPlayer p = player(h); learn(p, "flight_0_0", "flight_guardian_angel"); FlightService.toggleFlight(p);
        ServerPlayer teammate = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "falling-teammate"));
        teammate.setPos(p.position().add(0, 0, 3));
        h.getLevel().addNewPlayer(p);
        var team = team(p, teammate);
        try {
            FlightSkillPassives.handleFall(new LivingFallEvent(p, 25, 1));
            h.assertTrue(!CooldownService.isOnCooldown(p, FlightSkillPassives.LAST_SECOND_SAVE),
                    "An immune flier's own landing cannot spend the rescue cooldown");
            var shortFall = new LivingFallEvent(teammate, 8, 1);
            FlightSkillPassives.handleFall(shortFall);
            h.assertTrue(shortFall.getDamageMultiplier() == 0, "Featherlight absorbs a short fall without using the emergency rescue");
            h.assertTrue(!CooldownService.isOnCooldown(p, FlightSkillPassives.LAST_SECOND_SAVE),
                    "A short landing must not consume Last Second Save's cooldown");
            var emergency = new LivingFallEvent(teammate, 25, 1);
            FlightSkillPassives.handleFall(emergency);
            h.assertTrue(emergency.getDamageMultiplier() == 0 && teammate.hasEffect(MobEffects.SLOW_FALLING)
                            && FlightDynamicsService.momentum(p) == 25,
                    "Last Second Save prevents a heavy fall and banks its one-time rescue Momentum");
            h.assertTrue(CooldownService.isOnCooldown(p, FlightSkillPassives.LAST_SECOND_SAVE), "The rescue starts its real cooldown");
            var recovering = new LivingFallEvent(teammate, 25, 1);
            FlightSkillPassives.handleFall(recovering);
            h.assertTrue(recovering.getDamageMultiplier() == .5F && FlightDynamicsService.momentum(p) == 25,
                    "During cooldown only Featherlight's large-fall reduction remains; the rescue cannot fire twice");
            EclipseService.beginTotality(p.getServer());
            var suppressed = new LivingFallEvent(teammate, 8, 1);
            FlightSkillPassives.handleFall(suppressed);
            h.assertTrue(suppressed.getDamageMultiplier() == 1, "The Eclipse suppresses learned fall protection too");
            h.succeed();
        } finally {
            EclipseService.end(p.getServer());
            p.getScoreboard().removePlayerTeam(team);
            cleanup(p);
            h.getLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        }
    }

    @GameTest(template = "rewind_empty", batch = "flight.pressure_tap")
    public static void pressureTapRewardsAnActualAirbornePunchButNotAttributedPowerDamage(GameTestHelper h) {
        ServerPlayer p = player(h); learn(p, "flight_2_0"); FlightService.toggleFlight(p);
        LivingEntity enemy = target(h, p.position().add(0, 0, 2));
        try {
            enemy.hurt(p.damageSources().playerAttack(p), 2);
            h.assertTrue(FlightDynamicsService.momentum(p) == 0,
                    "Power damage attributed to the flier must not manufacture melee Momentum");
            enemy.invulnerableTime = 0;
            FlightSkillPassives.onAttack(new AttackEntityEvent(p, enemy));
            enemy.hurt(p.damageSources().playerAttack(p), 2);
            h.assertTrue(FlightDynamicsService.momentum(p) == 5,
                    "A real airborne attack followed by actual damage banks Pressure Tap Momentum");
            enemy.invulnerableTime = 0;
            FlightSkillPassives.onAttack(new AttackEntityEvent(p, enemy));
            enemy.hurt(p.damageSources().playerAttack(p), 2);
            h.assertTrue(FlightDynamicsService.momentum(p) == 5,
                    "Multiple hits inside the short Pressure Tap cooldown cannot stack free Momentum");
            h.succeed();
        } finally { cleanup(p, enemy); }
    }

    @GameTest(template = "rewind_empty", batch = "flight.skills_cleanup")
    public static void incapacitationAndRespecializingClearFieldsChannelsAndQueuedEchoes(GameTestHelper h) {
        ServerPlayer p = player(h); learn(p, "flight_sound_barrier"); FlightService.toggleFlight(p);
        LivingEntity friend = target(h, p.position().add(0, 0, 3));
        LivingEntity enemy = target(h, p.position().add(0, 0, 4));
        var team = team(p, friend);
        try {
            cast(h, p, JETSTREAM); tick(p, 6);
            h.assertTrue(friend.hasEffect(MobEffects.MOVEMENT_SPEED)
                            && friend.getEffect(MobEffects.MOVEMENT_SPEED).getDuration() < 100,
                    "Wind buffs must have a short real expiry instead of lasting indefinitely");
            PowerRules.rewinding(p, true); FlightSkillService.tick(p); PowerRules.rewinding(p, false);
            friend.removeAllEffects(); friend.setDeltaMovement(Vec3.ZERO); tick(p, 12);
            h.assertTrue(!friend.hasEffect(MobEffects.MOVEMENT_SPEED) && friend.getDeltaMovement().equals(Vec3.ZERO),
                    "Ending incapacitation cannot resurrect a removed wind field");
            cast(h, p, JETSTREAM); tick(p, 6);
            FlightSkillService.onMeteorImpact(p, p.position(), 5, 8);
            cast(h, p, CLAP);
            h.assertTrue(FlightSkillService.isChanneling(p) && friend.hasEffect(MobEffects.MOVEMENT_SPEED),
                    "The respecialization fixture contains a placed field, held channel and queued echo");
            h.assertTrue(SkillTreeService.respecialize(p), "A player out of combat can respecialize their learned Flight skills");
            friend.removeAllEffects(); friend.setDeltaMovement(Vec3.ZERO); enemy.setDeltaMovement(Vec3.ZERO);
            tick(p, 30);
            h.assertTrue(!FlightSkillService.isChanneling(p) && !friend.hasEffect(MobEffects.MOVEMENT_SPEED)
                            && enemy.getHealth() == enemy.getMaxHealth() && enemy.getDeltaMovement().equals(Vec3.ZERO),
                    "Respecializing must cancel existing fields, held attacks and future Sonic Bloom damage immediately");
            h.succeed();
        } finally { p.getScoreboard().removePlayerTeam(team); cleanup(p, friend, enemy); }
    }
}

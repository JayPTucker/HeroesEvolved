package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.cryo.CryoService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.UUID;

@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class PyroGameTests {
    private static ServerPlayer player(GameTestHelper h, int level) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "pyro-test")) {
            @Override public boolean isInvulnerableTo(DamageSource damage) { return false; }
            // A FakePlayer may harm no player; a real one may where PvP is on (vanilla's own team check).
            @Override public boolean canHarmPlayer(net.minecraft.world.entity.player.Player other) {
                return getServer().isPvpAllowed() && !isAlliedTo(other);
            }
        };
        try {
            Connection connection = p.connection.getConnection();
            Field channel = Connection.class.getDeclaredField("channel"); channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
            Field grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true); grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(3, 2, 3)))); p.setYRot(0); p.setXRot(0);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                .assignDormant(ModAbilities.PYROKINESIS_ID).unlock(ModAbilities.PYROKINESIS_ID));
        PlayerProgressionService.setLevel(p, level);
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        return p;
    }

    /**
     * A player who isn't a pyrokinetic, as a real one answers fire: immune to it where the {@code fireDamage} rule is off
     * (a FakePlayer is otherwise invulnerable to everything).
     */
    private static ServerPlayer bystander(GameTestHelper h, ServerPlayer near) {
        ServerPlayer b = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "pyro-bystander")) {
            @Override public boolean isInvulnerableTo(DamageSource damage) {
                return damage.is(net.minecraft.tags.DamageTypeTags.IS_FIRE)
                        && !level().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_FIRE_DAMAGE);
            }
            @Override public boolean canHarmPlayer(net.minecraft.world.entity.player.Player other) {
                return getServer().isPvpAllowed() && !isAlliedTo(other);
            }
        };
        try {
            Field grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true); grace.setInt(b, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        b.setPos(near.position().add(0, 0, 3));
        return b;
    }

    /**
     * Trello #285: Pyro's hits are its own damage, not vanilla fire, so what stops fire doesn't stop them: Fire
     * Resistance and the {@code fireDamage} rule a modpack or server turned off, and another pyrokinetic's immunity.
     * A creature made of fire still shrugs it off, and the mod's own fire rules (a cryokinetic's weakness) still apply.
     */
    @GameTest(template = "rewind_empty", batch = "pyro.lands")
    public static void pyroHitsLandWhateverStopsFire(GameTestHelper h) {
        var server = h.getLevel().getServer();
        boolean pvp = server.isPvpAllowed();
        var fireRule = h.getLevel().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_FIRE_DAMAGE);
        boolean fire = fireRule.get();
        ServerPlayer p = player(h, 5), rival = player(h, 5);
        rival.setPos(p.position().add(0, 0, -3));
        try {
            server.setPvpAllowed(true);
            fireRule.set(false, server);
            ServerPlayer b = bystander(h, p);
            b.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, 600));
            float before = b.getHealth();
            b.hurt(b.damageSources().inFire(), 3);
            h.assertTrue(b.getHealth() == before, "The setup must stop vanilla fire (Fire Resistance, fireDamage off)");
            PyroService.burn(p, b, 3, 0);
            h.assertTrue(b.getHealth() < before, "A Pyro hit lands on someone fire can't touch");

            float rivalBefore = rival.getHealth();
            rival.hurt(rival.damageSources().inFire(), 3);
            h.assertTrue(rival.getHealth() == rivalBefore, "A pyrokinetic still shrugs off ordinary fire");
            PyroService.burn(p, rival, 3, 0);
            h.assertTrue(rival.getHealth() < rivalBefore, "Another pyrokinetic's flames burn a pyrokinetic");

            var blaze = EntityType.BLAZE.create(h.getLevel());
            blaze.setNoAi(true); blaze.moveTo(p.getX() + 3, p.getY(), p.getZ(), 0, 0);
            h.getLevel().addFreshEntity(blaze);
            float blazeBefore = blaze.getHealth();
            PyroService.burn(p, blaze, 3, 0);
            h.assertTrue(blaze.getHealth() == blazeBefore, "A creature made of fire still shrugs Pyro off");

            // Fire-immune is not made of fire: vanilla's fireImmune() also covers these, and once spared them all.
            for (EntityType<? extends net.minecraft.world.entity.Mob> type : java.util.List.of(EntityType.WITHER_SKELETON, EntityType.WARDEN, EntityType.ZOMBIFIED_PIGLIN)) {
                var mob = type.create(h.getLevel());
                mob.setNoAi(true); mob.moveTo(p.getX() - 3, p.getY(), p.getZ() + 2, 0, 0);
                h.getLevel().addFreshEntity(mob);
                float mobBefore = mob.getHealth();
                PyroService.burn(p, mob, 3, 0);
                h.assertTrue(mob.getHealth() < mobBefore, type.getDescription().getString() + " is fire-immune, not made of fire: Pyro burns it");
                h.assertTrue(PyroCombat.STYLE.canStrike(p, mob), "Firebending can strike a " + type.getDescription().getString());
                mob.discard();
            }

            var pillager = target(h, p, 4);
            float pillagerBefore = pillager.getHealth();
            PyroService.burn(p, pillager, 3, 0);
            h.assertTrue(pillager.getHealth() < pillagerBefore, "A plain foe still burns");
            h.assertTrue(PyroService.fiery(pillager.getLastDamageSource()), "The mod's fire rules still see Pyro's hit as fire");
            h.succeed();
        } finally {
            server.setPvpAllowed(pvp);
            fireRule.set(fire, server);
            PyroService.forget(p);
            PyroService.forget(rival);
        }
    }

    private static LivingEntity target(GameTestHelper h, ServerPlayer p, double distance) {
        var target = EntityType.PILLAGER.create(h.getLevel());
        target.setNoAi(true); target.setNoGravity(true); target.setPersistenceRequired();
        target.moveTo(p.getX(), p.getY(), p.getZ() + distance, 180, 0);
        h.getLevel().addFreshEntity(target);
        return target;
    }

    @GameTest(template = "rewind_empty", batch = "pyro.immunity")
    public static void fireNeverHurtsAndLavaStopsHurtingAtLevelThree(GameTestHelper h) {
        ServerPlayer novice = player(h, 1);
        float health = novice.getHealth();
        novice.hurt(novice.damageSources().inFire(), 4);
        novice.hurt(novice.damageSources().onFire(), 4);
        h.assertTrue(novice.getHealth() == health, "Fire must never hurt a pyrokinetic");
        novice.invulnerableTime = 0;
        novice.hurt(novice.damageSources().lava(), 4);
        h.assertTrue(novice.getHealth() < health, "Lava still hurts below level three");
        ServerPlayer veteran = player(h, 3);
        float before = veteran.getHealth();
        veteran.hurt(veteran.damageSources().lava(), 4);
        h.assertTrue(veteran.getHealth() == before, "Lava must not hurt a level three pyrokinetic");
        PyroService.forget(novice); PyroService.forget(veteran);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "pyro.thermal")
    public static void fireOnAFrozenEnemyCausesThermalShock(GameTestHelper h) {
        ServerPlayer p = player(h, 3);
        try {
            var frozen = target(h, p, 3);
            var control = target(h, p, -3);
            h.assertTrue(CryoService.freezeSolid(frozen, 100, p), "The setup must actually freeze the target");
            PyroService.burn(p, frozen, 2, 0);
            PyroService.burn(p, control, 2, 0);
            h.assertTrue(!CryoService.isFrozen(frozen), "Thermal Shock consumes the freeze");
            h.assertTrue(frozen.getHealth() < control.getHealth(), "Thermal Shock adds a steam explosion on top of the burn");
            frozen.discard(); control.discard();
            h.succeed();
        } finally { PyroService.forget(p); }
    }

    @GameTest(template = "rewind_empty", batch = "pyro.flight")
    public static void flameFlightSteersBoostsAndRestoresPermissions(GameTestHelper h) {
        ServerPlayer p = player(h, 5);
        ServerPlayer cruise = player(h, 5);
        try {
            boolean couldFly = p.mayFly();
            h.assertTrue(PyroFlightService.toggle(p, 5) && PyroFlightService.isFlying(p), "Level five can ignite jets");
            h.assertTrue(p.mayFly() && p.getAbilities().flying, "Jets must authorize flight on the server");
            PyroFlightService.toggle(cruise, 5);
            h.getLevel().getChunkAt(p.blockPosition().south(8));
            for (int step = 0; step < 3; step++) {
                PyroFlightService.changeSpeed(p, 1);
                PyroFlightService.changeSpeed(cruise, 1);
            }
            PyroFlightService.input(cruise, 1, 0, false, false, false);
            PyroFlightService.input(p, 1, 0, false, false, true);
            int energy = PlayerEnergyService.getEnergy(p);
            for (int tick = 0; tick < 20; tick++) {
                PyroFlightService.tick(p);
                PyroFlightService.tick(cruise);
            }
            h.assertTrue(p.getDeltaMovement().z > cruise.getDeltaMovement().z * 1.15,
                    "A spooled boost must outrun ordinary cruise");
            h.assertTrue(p.getDeltaMovement().z > 3.9, "Top afterburner must exceed the vanilla motion packet's limit");
            h.assertTrue(PlayerEnergyService.getEnergy(p) < energy,
                    "Boosting is paid for with stamina");
            PyroFlightService.input(p, 0, 0, false, false, false);
            for (int tick = 0; tick < 15; tick++) PyroFlightService.tick(p);
            h.assertTrue(p.getDeltaMovement().length() < 0.01, "Releasing movement must settle into a hover");
            PyroFlightService.stop(p, true);
            h.assertTrue(!PyroFlightService.isFlying(p) && p.mayFly() == couldFly && !p.getAbilities().flying,
                    "Stopping removes only the flight permission granted by jets");
            h.assertTrue(p.hasEffect(net.minecraft.world.effect.MobEffects.SLOW_FALLING), "Stopping cushions the descent");
            h.succeed();
        } finally { PyroService.forget(p); PyroService.forget(cruise); }
    }

    @GameTest(template = "rewind_empty", batch = "pyro.flight_gate")
    public static void flameFlightRejectsNovicesAndStopsOnSuppression(GameTestHelper h) {
        ServerPlayer novice = player(h, 2);
        ServerPlayer veteran = player(h, 5);
        try {
            h.assertTrue(!PyroFlightService.toggle(novice, 5), "Packet tier cannot bypass the actual level requirement");
            PyroFlightService.toggle(veteran, 5);
            com.jayptucker.heroesevolved.ability.service.PowerRules.rewinding(veteran, true);
            PyroFlightService.tick(veteran);
            h.assertTrue(!PyroFlightService.isFlying(veteran) && !veteran.mayFly(),
                    "An immobilized player must lose propulsion and its flight permission");
            h.succeed();
        } finally {
            com.jayptucker.heroesevolved.ability.service.PowerRules.rewinding(veteran, false);
            PyroService.forget(novice); PyroService.forget(veteran);
        }
    }

    @GameTest(template = "rewind_empty", batch = "pyro.meteor")
    public static void meteorDiveCollidesWithGroundAndErupts(GameTestHelper h) {
        ServerPlayer p = player(h, 5);
        var victim = target(h, p, 2);
        h.getLevel().setBlock(p.blockPosition().below(), Blocks.STONE.defaultBlockState(), 3);
        p.setPos(p.position().add(0, 2, 0));
        p.setXRot(90);
        p.setOnGround(false);
        try {
            PyroFlightService.toggle(p, 5);
            h.assertTrue(PyroFlightService.dive(p) && PyroFlightService.isDiving(p),
                    "The key while airborne starts Meteor Dive");
            PyroFlightService.tick(p);
            h.assertTrue(!PyroFlightService.isPlunging(p) && p.getDeltaMovement().equals(Vec3.ZERO)
                    && victim.getHealth() == victim.getMaxHealth(), "Meteor Dive gathers flame before starting the plunge");
            for (int tick = 0; tick < 20 && PyroFlightService.isFlying(p); tick++) {
                PyroFlightService.tick(p);
                if (PyroFlightService.isFlying(p)) p.move(net.minecraft.world.entity.MoverType.SELF, p.getDeltaMovement());
            }
            h.assertTrue(!PyroFlightService.isFlying(p), "Contact must finish the dive");
            h.assertTrue(p.getY() >= h.absolutePos(new BlockPos(3, 2, 3)).getY(), "Dive cannot tunnel through the ground");
            h.assertTrue(victim.getHealth() < victim.getMaxHealth(), "Meteor impact burns nearby enemies");
            h.succeed();
        } finally { victim.discard(); PyroService.forget(p); }
    }

    @GameTest(template = "rewind_empty", batch = "pyro.hover_mastery")
    public static void hoverGrowsSteadierWithLevel(GameTestHelper h) {
        ServerPlayer novice = player(h, 3);
        ServerPlayer master = player(h, 5);
        try {
            PyroFlightService.toggle(novice, 3);
            PyroFlightService.toggle(master, 5);
            double noviceMotion = 0, masterMotion = 0;
            for (int tick = 0; tick < 45; tick++) {
                PyroFlightService.tick(novice);
                PyroFlightService.tick(master);
                if (tick > 15) {
                    noviceMotion += novice.getDeltaMovement().length();
                    masterMotion += master.getDeltaMovement().length();
                }
            }
            h.assertTrue(noviceMotion > 0.5 && masterMotion < 0.01,
                    "Level three must bob and sway while level five holds a steady hover");
            // Raising the same character's level takes effect without restarting flight.
            PlayerProgressionService.setLevel(novice, 4);
            PyroFlightService.tick(novice);
            h.assertTrue(novice.getDeltaMovement().length() < 0.12,
                    "Intermediate hover instability stays gentle and bounded");
            PyroFlightService.input(novice, 1, 0, false, false, false);
            for (int tick = 0; tick < 10; tick++) PyroFlightService.tick(novice);
            h.assertTrue(novice.getDeltaMovement().z > 0.4,
                    "Steering must remain responsive despite novice hover instability");
            h.succeed();
        } finally { PyroService.forget(novice); PyroService.forget(master); }
    }

    @GameTest(template = "rewind_empty", batch = "pyro.flight_speed")
    public static void flightWheelRespectsRealLevelAndCanBrakeToHover(GameTestHelper h) {
        ServerPlayer p = player(h, 3);
        p.setOnGround(false);
        try {
            PyroFlightService.toggle(p, 5);
            for (int notch = 0; notch < 20; notch++) PyroFlightService.changeSpeed(p, 1);
            // Flame Flight shares Flight's wheel: Level 3 opens the fourth setting (step 3), never the fifth.
            h.assertTrue(PyroFlightService.speedStep(p) == com.jayptucker.heroesevolved.flight.FlightSpeedControl.maximumStep(3)
                            && PyroFlightService.speedStep(p) < 4,
                    "A supplied tier cannot unlock speeds above the player's real level (" + PyroFlightService.speedStep(p) + ")");
            PlayerProgressionService.setLevel(p, 5);
            for (int notch = 0; notch < 20; notch++) PyroFlightService.changeSpeed(p, 1);
            h.assertTrue(PyroFlightService.speedStep(p) == 4, "Mastery unlocks all Flight speed settings");
            PyroFlightService.input(p, 1, 0, false, false, false);
            for (int tick = 0; tick < 20; tick++) PyroFlightService.tick(p);
            h.assertTrue(p.getDeltaMovement().length() > 1.5, "Top cruise must reach Flight-like speed");
            for (int notch = 0; notch < 20; notch++) PyroFlightService.changeSpeed(p, -1);
            PyroFlightService.input(p, 0, 0, false, false, false);
            for (int tick = 0; tick < 15; tick++) PyroFlightService.tick(p);
            h.assertTrue(PyroFlightService.speedStep(p) == 0 && p.getDeltaMovement().length() < 0.02,
                    "Scrolling down must shed cruise speed and settle into a hover");
            h.assertTrue(!PyroFlightService.visualPoseActive(p), "Hover returns from the streamlined pose");
            h.succeed();
        } finally { PyroService.forget(p); }
    }

    @GameTest(template = "rewind_empty", batch = "pyro.flight_friction")
    public static void flameFlightReallyFliesTheSpeedItAsksFor(GameTestHelper h) {
        double configured = com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.COMMON.flightCruiseSpeed.get();
        double top = com.jayptucker.heroesevolved.flight.FlightSpeedControl.speed(4, configured);
        // Afterburner at the top step with no Momentum banked: the test players never move, so none is built.
        double afterburner = top * 1.6 + .28;
        ServerPlayer level = player(h, 5);
        ServerPlayer climber = player(h, 5);
        ServerPlayer burner = player(h, 5);
        ServerPlayer slowed = player(h, 5);
        java.util.List<ServerPlayer> flyers = java.util.List.of(level, climber, burner, slowed);
        // The level flyers head south; the world a second of travel ahead must be loaded, or they are held back.
        net.minecraft.world.level.ChunkPos home = new net.minecraft.world.level.ChunkPos(level.blockPosition());
        java.util.List<net.minecraft.world.level.ChunkPos> forced = new java.util.ArrayList<>();
        for (int z = 0; z <= 9; z++) {
            net.minecraft.world.level.ChunkPos ahead = new net.minecraft.world.level.ChunkPos(home.x, home.z + z);
            if (h.getLevel().setChunkForced(ahead.x, ahead.z, true)) forced.add(ahead);
            h.getLevel().getChunk(ahead.x, ahead.z);
        }
        try {
            climber.setXRot(-90);
            for (ServerPlayer p : flyers) {
                p.setOnGround(false);
                PyroFlightService.toggle(p, 5);
                for (int notch = 0; notch < 4; notch++) PyroFlightService.changeSpeed(p, 1);
            }
            double[] flown = new double[3];
            for (int tick = 0; tick < 40; tick++) {
                PyroFlightService.input(level, 1, 0, false, false, false);
                PyroFlightService.input(climber, 1, 0, false, false, false);
                PyroFlightService.input(burner, 1, 0, false, false, true);
                PyroFlightService.input(slowed, 1, 0, false, false, false);
                for (int i = 0; i < flyers.size(); i++) {
                    ServerPlayer p = flyers.get(i);
                    PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
                    PyroFlightService.tick(p);
                    // What the client flies this tick: the velocity the jets just set.
                    if (i < 3) flown[i] = p.getDeltaMovement().length();
                    // What the player's own tick does in play (a test player is never ticked by the level): vanilla's
                    // air friction, 0.91 across and 0.6 up and down in creative-style flight.
                    p.setDeltaMovement(p.getDeltaMovement().multiply(.91, .6, .91));
                }
            }
            h.assertTrue(flown[0] > .97 * top && flown[1] > .97 * top && flown[2] > .97 * afterburner,
                    "Friction no longer holds the jets back: level " + flown[0] + ", climbing " + flown[1] + " of " + top
                            + "; afterburner " + flown[2] + " of " + afterburner);
            // Anything else that slows a flyer (another power's drag, a hit) still holds: only friction is undone.
            slowed.setDeltaMovement(slowed.getDeltaMovement().scale(.4));
            PlayerEnergyService.restore(slowed, PlayerEnergyService.getMaximumEnergy(slowed));
            PyroFlightService.tick(slowed);
            h.assertTrue(slowed.getDeltaMovement().length() < .6 * top, "A slow is kept: " + slowed.getDeltaMovement().length());
            h.succeed();
        } finally {
            for (ServerPlayer p : flyers) PyroService.forget(p);
            for (net.minecraft.world.level.ChunkPos ahead : forced) h.getLevel().setChunkForced(ahead.x, ahead.z, false);
        }
    }

    @GameTest(template = "rewind_empty", batch = "pyro.flight_momentum")
    public static void momentumRequiresTravelAndCruiseFollowsPitchedAim(GameTestHelper h) {
        ServerPlayer p = player(h, 5);
        p.setOnGround(false);
        try {
            PyroFlightService.toggle(p, 5);
            PyroFlightService.changeSpeed(p, 1);
            PyroFlightService.changeSpeed(p, 1);
            PyroFlightService.input(p, 1, 0, false, false, false);
            for (int tick = 0; tick < 20; tick++) PyroFlightService.tick(p);
            h.assertTrue(PyroFlightService.momentum(p) == 0,
                    "Holding Forward without displacement must not build Momentum");
            double cruise = p.getDeltaMovement().length();
            p.setXRot(-30);
            for (int tick = 0; tick < 16; tick++) {
                p.setPos(p.position().add(0, 0, 0.2));
                PyroFlightService.tick(p);
            }
            h.assertTrue(PyroFlightService.momentum(p) > 5,
                    "Real forward travel at cruise speed must build Momentum");
            h.assertTrue(p.getDeltaMovement().y > 0.3 && PyroFlightService.visualPoseActive(p),
                    "Looking up must steer cruise into a climb and activate Flight's body pose");
            h.assertTrue(p.getDeltaMovement().length() <= cruise + 0.3,
                    "Redirecting cruise must not create an unbounded acceleration");
            h.succeed();
        } finally { PyroService.forget(p); }
    }

    @GameTest(template = "rewind_empty", batch = "pyro.flight_stale")
    public static void invalidAndLostFlightInputCannotLeaveCruiseRunning(GameTestHelper h) {
        ServerPlayer p = player(h, 5);
        p.setOnGround(false);
        PyroFlightService.toggle(p, 5);
        PyroFlightService.input(p, Float.NaN, Float.POSITIVE_INFINITY, true, false, true);
        for (int tick = 0; tick < 10; tick++) PyroFlightService.tick(p);
        h.assertTrue(p.getDeltaMovement().horizontalDistance() < 0.01,
                "Non-finite movement input must never enter propulsion");
        PyroFlightService.input(p, 1, 0, false, false, false);
        for (int tick = 0; tick < 15; tick++) PyroFlightService.tick(p);
        double speed = p.getDeltaMovement().length();
        h.runAfterDelay(14, () -> {
            try {
                for (int tick = 0; tick < 15; tick++) PyroFlightService.tick(p);
                h.assertTrue(p.getDeltaMovement().length() < speed * 0.1 && !PyroFlightService.visualPoseActive(p),
                        "A lost input stream must brake into a hover rather than continuing to cruise");
                h.succeed();
            } finally { PyroService.forget(p); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "pyro.flight_nozzles")
    public static void flameNozzlesFollowThePitchedFlightBody(GameTestHelper h) {
        ServerPlayer p = player(h, 5);
        try {
            p.setYRot(0); p.yRotO = 0;
            p.setXRot(0); p.xRotO = 0;
            Vec3 standingFeet = PyroFlightGeometry.feet(p, false);
            Vec3 cruiseFeet = PyroFlightGeometry.feet(p, true);
            h.assertTrue(cruiseFeet.distanceTo(standingFeet) > 0.5 && cruiseFeet.z < p.getZ(),
                    "Cruise foot jets must move behind the torso rather than stay below the upright hitbox");
            Vec3 left = PyroFlightGeometry.palm(p, true, -1);
            Vec3 right = PyroFlightGeometry.palm(p, true, 1);
            h.assertTrue(left.distanceTo(right) > 0.5,
                    "The two hands must retain distinct flame origins in the streamlined pose");
            p.setXRot(-60); p.xRotO = -60;
            Vec3 climbingFeet = PyroFlightGeometry.feet(p, true);
            h.assertTrue(climbingFeet.y < cruiseFeet.y && climbingFeet.z > cruiseFeet.z,
                    "Jet anchors must tilt with a climb instead of trailing along a fixed world axis");
            h.succeed();
        } finally { PyroService.forget(p); }
    }

    @GameTest(template = "rewind_empty", batch = "helixite")
    public static void helixiteOreDropsShardsAndGeneratesUnderground(GameTestHelper h) {
        var tool = new ItemStack(Items.IRON_PICKAXE);
        BlockPos pos = h.absolutePos(new BlockPos(1, 1, 1));
        for (Block ore : new Block[] {ModBlocks.HELIXITE_ORE.get(), ModBlocks.DEEPSLATE_HELIXITE_ORE.get()}) {
            var drops = Block.getDrops(ore.defaultBlockState(), h.getLevel(), pos, null, null, tool);
            h.assertTrue(drops.size() == 1 && drops.getFirst().is(ModItems.HELIXITE_SHARD.get()),
                    "Mining Helixite with a pickaxe must drop one shard: " + drops);
            h.assertTrue(ore.defaultBlockState().getLightEmission() > 0, "Helixite glows faintly");
        }
        var placed = h.getLevel().registryAccess().registryOrThrow(Registries.PLACED_FEATURE);
        h.assertTrue(placed.containsKey(ResourceLocation.fromNamespaceAndPath("heroesevolved", "helixite_ore")),
                "The Helixite ore feature must be registered for world generation");
        h.succeed();
    }
}

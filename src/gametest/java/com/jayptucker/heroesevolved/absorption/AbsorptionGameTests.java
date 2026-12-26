package com.jayptucker.heroesevolved.absorption;

import com.jayptucker.heroesevolved.PowerOwnershipTestSupport;
import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.data.PowerOwnershipSavedData;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.formula.FormulaGameTests;
import com.jayptucker.heroesevolved.gifted.Gift;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gifted.Rarity;
import com.jayptucker.heroesevolved.mimicry.GiftedVillagers;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.flight.FlightService;
import com.jayptucker.heroesevolved.flight.FlightSkillService;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class AbsorptionGameTests {
    /** A survival player who owns {@code power}, awake, at Power Level {@code level}, {@code ahead} blocks along +x. */
    public static ServerPlayer hero(GameTestHelper h, String name, ResourceLocation power, int level, double ahead) {
        ServerPlayer p = player(h, name);
        p.setGameMode(GameType.SURVIVAL);
        // A test that failed before its clean-up may have left the power claimed in this world.
        var ownership = PowerOwnershipSavedData.get(h.getLevel().getServer());
        ownership.release(power);
        h.assertTrue(ownership.claim(power, p.getUUID()), "The test power is free: " + power);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
        PlayerProgressionService.setPowerLevel(p, level);
        p.setPos(p.position().add(ahead, 0, 0));
        // Facing +x, toward whoever stands ahead.
        p.setYRot(-90);
        p.setYHeadRot(-90);
        p.setXRot(0);
        return p;
    }

    /**
     * A fake player who may hurt other players where PvP allows (NeoForge's own never may, so every power would spare
     * it), as the other power tests make them.
     */
    public static ServerPlayer player(GameTestHelper h, String name) {
        ServerPlayer p = new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), name)) {
            @Override public boolean isInvulnerableTo(net.minecraft.world.damagesource.DamageSource damage) { return false; }
            @Override public boolean canHarmPlayer(net.minecraft.world.entity.player.Player other) { return !isAlliedTo(other); }
        };
        try {
            var connection = p.connection.getConnection();
            var channel = net.minecraft.network.Connection.class.getDeclaredField("channel");
            channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new io.netty.channel.embedded.EmbeddedChannel());
            var grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true);
            grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new net.minecraft.core.BlockPos(3, 2, 3))));
        return p;
    }

    /** The server's PvP before {@link #pvpOn} turned it on; {@link #cleanUp} puts it back. Each test is its own batch. */
    private static Boolean pvpBefore;

    /**
     * Turns the server's PvP on for one test. It must go back: with PvP off every other player is a friend
     * ({@code StyleOps.isFriend}), and the ally tests that run later count on that.
     */
    private static void pvpOn(GameTestHelper h) {
        var server = h.getLevel().getServer();
        if (pvpBefore == null) pvpBefore = server.isPvpAllowed();
        server.setPvpAllowed(true);
    }

    private static void cleanUp(ServerPlayer... players) {
        if (pvpBefore != null && players.length > 0 && players[0].getServer() != null) {
            players[0].getServer().setPvpAllowed(pvpBefore);
            pvpBefore = null;
        }
        for (ServerPlayer p : players) {
            AbsorptionService.letGo(p, "let_go");
            AbsorptionService.release(p);
            CooldownService.reset(p, AbsorptionService.STEAL);
            PowerOwnershipTestSupport.release(p);
        }
    }

    /** The refusal, for a failure message. */
    private static String why(ServerPlayer absorber, net.minecraft.world.entity.LivingEntity target) {
        var no = AbsorptionService.refusal(absorber, target);
        return no == null ? "no refusal" : no.getString();
    }

    private static boolean owns(ServerPlayer p, ResourceLocation power) {
        return com.jayptucker.heroesevolved.ability.service.PlayerAbilityService.getData(p).assignedPower()
                .filter(e -> e.getKey().equals(power) && e.getValue().isUnlocked()).isPresent();
    }

    @GameTest(template = "rewind_empty", batch = "absorption.draw", timeoutTicks = 200)
    public static void holdingTheKeyDrawsAPowerOutAndLettingGoGivesItBack(GameTestHelper h) {
        ServerPlayer absorber = hero(h, "absorb-drawer", ModAbilities.ABSORPTION_ID, 6, 0);
        ServerPlayer victim = hero(h, "absorb-victim", ModAbilities.PYROKINESIS_ID, 6, 2);
        pvpOn(h);
        try {
            h.assertTrue(AbsorptionService.isAbsorber(absorber) && AbsorptionService.held(absorber) == null, "An absorber, holding nothing yet");
            h.assertTrue(AbsorptionService.begin(absorber, victim) && AbsorptionService.drawing(absorber),
                    "Holding the key on them starts the draw: " + why(absorber, victim));
        } catch (RuntimeException e) {
            cleanUp(absorber, victim);
            throw e;
        }
        h.runAfterDelay(AbsorptionService.DRAW_TICKS / 2, () -> {
            try {
                h.assertTrue(AbsorptionService.drawing(absorber) && AbsorptionService.held(absorber) == null, "Half way, nothing is taken yet");
                h.assertTrue(victim.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "The pull slows them, never roots them");
            } catch (RuntimeException e) { cleanUp(absorber, victim); throw e; }
        });
        h.runAfterDelay(AbsorptionService.DRAW_TICKS + 4, () -> {
            try {
                h.assertTrue(!AbsorptionService.drawing(absorber), "The draw is over");
                h.assertTrue(ModAbilities.PYROKINESIS_ID.equals(AbsorptionService.held(absorber)), "The absorber holds Pyrokinesis");
                h.assertTrue(ModAbilities.PYROKINESIS_ID.equals(MimicryService.channel(absorber)) && MimicryService.carries(absorber, ModAbilities.PYROKINESIS_ID),
                        "Borrowed keys ask one question, and it names the held power");
                h.assertTrue(AbsorptionService.taken(victim) && Dampening.dampened(victim) && !PowerRules.canAct(victim),
                        "The victim's power won't answer");
                h.assertTrue(owns(victim, ModAbilities.PYROKINESIS_ID) && PlayerProgressionService.getPowerLevel(victim) == 6,
                        "But it is still theirs: the power and its Level stay on them");
                h.assertTrue(CooldownService.isOnCooldown(absorber, AbsorptionService.STEAL), "Another can't be taken straight away");

                h.assertTrue(AbsorptionService.letGo(absorber, "let_go"), "Letting go works");
                h.assertTrue(AbsorptionService.held(absorber) == null && !AbsorptionService.taken(victim) && !Dampening.dampened(victim)
                        && PowerRules.canAct(victim), "Let go, it is the victim's again");
                h.assertTrue(!AbsorptionService.letGo(absorber, "let_go"), "Nothing is left to let go");
                h.succeed();
            } finally {
                cleanUp(absorber, victim);
            }
        });
    }

    @GameTest(template = "rewind_empty", batch = "absorption.break", timeoutTicks = 100)
    public static void aBlowOrAStepAwayBreaksTheDraw(GameTestHelper h) {
        ServerPlayer absorber = hero(h, "absorb-struck", ModAbilities.ABSORPTION_ID, 6, 0);
        ServerPlayer victim = hero(h, "absorb-fighter", ModAbilities.VIBE_ID, 6, 2);
        pvpOn(h);
        try {
            h.assertTrue(AbsorptionService.begin(absorber, victim), "The draw starts");
            absorber.hurt(h.getLevel().damageSources().playerAttack(victim), 1);
            h.assertTrue(!AbsorptionService.drawing(absorber), "A blow on the absorber tears the thread loose");

            h.assertTrue(AbsorptionService.begin(absorber, victim), "It can start again");
            AbsorptionService.release(absorber);
            h.assertTrue(!AbsorptionService.drawing(absorber), "Letting the key go lets the thread slip");
            h.assertTrue(AbsorptionService.begin(absorber, victim), "And again");
        } catch (RuntimeException e) {
            cleanUp(absorber, victim);
            throw e;
        }
        victim.setPos(victim.position().add(AbsorptionService.BREAK_REACH + 2, 0, 0));
        h.runAfterDelay(3, () -> {
            try {
                h.assertTrue(!AbsorptionService.drawing(absorber) && AbsorptionService.held(absorber) == null && !AbsorptionService.taken(victim),
                        "Out of reach, the draw breaks and nothing is taken");
                h.succeed();
            } finally {
                cleanUp(absorber, victim);
            }
        });
    }

    @GameTest(template = "rewind_empty", batch = "absorption.reclaim")
    public static void killingTheAbsorberTakesItBackAndAnyoneElseLeavesItWithThem(GameTestHelper h) {
        ServerPlayer absorber = hero(h, "absorb-killed", ModAbilities.ABSORPTION_ID, 6, 0);
        ServerPlayer victim = hero(h, "absorb-avenger", ModAbilities.TELEKINESIS_ID, 6, 2);
        ServerPlayer stranger = hero(h, "absorb-stranger", ModAbilities.PHASING_ID, 6, 3);
        pvpOn(h);
        try {
            h.assertTrue(AbsorptionService.takeAtOnce(absorber, victim) && AbsorptionService.taken(victim), "Taken: " + why(absorber, victim));
            AbsorptionService.death(new LivingDeathEvent(absorber, h.getLevel().damageSources().playerAttack(stranger)));
            h.assertTrue(ModAbilities.TELEKINESIS_ID.equals(AbsorptionService.held(absorber)) && AbsorptionService.taken(victim),
                    "Killed by someone else, the absorber keeps it (and its record) through death");
            AbsorptionService.death(new LivingDeathEvent(absorber, h.getLevel().damageSources().playerAttack(victim)));
            h.assertTrue(AbsorptionService.held(absorber) == null && !AbsorptionService.taken(victim) && PowerRules.canAct(victim),
                    "Killed by the one they took it from, it goes home to them");
            h.succeed();
        } finally {
            cleanUp(absorber, victim, stranger);
        }
    }

    @GameTest(template = "rewind_empty", batch = "absorption.creatures")
    public static void oneAtATimeAndACreaturesGiftIsGoneForGood(GameTestHelper h) {
        ServerPlayer absorber = hero(h, "absorb-collector", ModAbilities.ABSORPTION_ID, 6, 0);
        ServerPlayer victim = hero(h, "absorb-first", ModAbilities.SONIC_RESONANCE_ID, 6, 2);
        Villager healer = FormulaGameTests.mob(h, EntityType.VILLAGER, 2);
        Pillager renegade = FormulaGameTests.mob(h, EntityType.PILLAGER, 4);
        pvpOn(h);
        try {
            GiftedVillagers.give(healer, ModAbilities.REGENERATION_ID);
            GiftedMobs.bestow(renegade, ModAbilities.CRYOKINESIS_ID, Rarity.RARE, false, Gift.Origin.GUARDIAN, null, null);
            h.assertTrue(AbsorptionService.takeAtOnce(absorber, victim), "The first is taken: " + why(absorber, victim));
            h.assertTrue(AbsorptionService.refusal(absorber, healer) != null && !AbsorptionService.takeAtOnce(absorber, healer),
                    "The next waits for the body to take the last one in");
            CooldownService.reset(absorber, AbsorptionService.STEAL);

            h.assertTrue(AbsorptionService.takeAtOnce(absorber, healer), "The healer's gift is taken");
            h.assertTrue(ModAbilities.REGENERATION_ID.equals(AbsorptionService.held(absorber)), "One at a time: now it holds Regeneration");
            h.assertTrue(!AbsorptionService.taken(victim) && PowerRules.canAct(victim), "And the last one went back to its owner");
            h.assertTrue(GiftedVillagers.gift(healer) == null, "The villager's gift is gone");

            CooldownService.reset(absorber, AbsorptionService.STEAL);
            h.assertTrue(AbsorptionService.takeAtOnce(absorber, renegade), "A gifted mob's power can be taken too");
            h.assertTrue(ModAbilities.CRYOKINESIS_ID.equals(AbsorptionService.held(absorber)) && !GiftedMobs.isGifted(renegade),
                    "It holds Cryokinesis and the mob is plain");
            h.assertTrue(GiftedVillagers.gift(healer) == null, "A creature's gift has nowhere to go back to");
            AbsorptionService.letGo(absorber, "let_go");
            h.assertTrue(AbsorptionService.held(absorber) == null && !GiftedMobs.isGifted(renegade), "Let go, it fades");
            h.succeed();
        } finally {
            cleanUp(absorber, victim);
        }
    }

    @GameTest(template = "rewind_empty", batch = "absorption.refused")
    public static void itTakesNothingFromEmpathsTheDampenedOrWithoutPvp(GameTestHelper h) {
        ServerPlayer absorber = hero(h, "absorb-refused", ModAbilities.ABSORPTION_ID, 6, 0);
        ServerPlayer empath = hero(h, "absorb-empath", ModAbilities.MIMICRY_ID, 6, 2);
        ServerPlayer dampened = hero(h, "absorb-dampened", ModAbilities.HYDROKINESIS_ID, 6, 2);
        ServerPlayer flyer = hero(h, "absorb-flyer", ModAbilities.FLIGHT_ID, 6, 2);
        Villager plain = FormulaGameTests.mob(h, EntityType.VILLAGER, 3);
        var server = h.getLevel().getServer();
        boolean pvp = server.isPvpAllowed();
        try {
            server.setPvpAllowed(true);
            h.assertTrue(AbsorptionService.refusal(absorber, empath) != null, "An empath's gift slips through the hand");
            dampened.addEffect(new MobEffectInstance(ModItems.DAMPENED, 200));
            h.assertTrue(AbsorptionService.refusal(absorber, dampened) != null, "A dampened power is quiet: nothing to draw");
            h.assertTrue(AbsorptionService.refusal(absorber, plain) != null, "A villager with no gift has nothing to take");
            h.assertTrue(AbsorptionService.refusal(absorber, flyer) == null, "A flyer's power can be drawn");
            server.setPvpAllowed(false);
            h.assertTrue(AbsorptionService.refusal(absorber, flyer) != null && !AbsorptionService.begin(absorber, flyer),
                    "With PvP off, no player's power can be drawn");
            h.succeed();
        } finally {
            server.setPvpAllowed(pvp);
            cleanUp(absorber, empath, dampened, flyer);
        }
    }

    @GameTest(template = "rewind_empty", batch = "absorption.keys")
    public static void theTakenKeysUseTheHeldPowerAtTheAbsorbersOwnLevel(GameTestHelper h) {
        ServerPlayer absorber = hero(h, "absorb-user", ModAbilities.ABSORPTION_ID, 1, 0);
        ServerPlayer victim = hero(h, "absorb-pyro", ModAbilities.PYROKINESIS_ID, 20, 2);
        pvpOn(h);
        try {
            var keys = AbilityRegistry.ABILITIES.get(ModAbilities.ABSORPTION_ID).actions();
            var pyro = AbilityRegistry.ABILITIES.get(ModAbilities.PYROKINESIS_ID).actions();
            h.assertTrue(MimicryService.shown(absorber, keys.get(AbilitySlot.SECONDARY)) == null, "Holding nothing, Taken I shows nothing");
            h.assertTrue(AbilityUseService.activateAssignedAction(absorber, AbilitySlot.SECONDARY, false) != AbilityUseResult.SUCCESS,
                    "And does nothing");

            h.assertTrue(AbsorptionService.takeAtOnce(absorber, victim), "Pyrokinesis is taken");
            List<AbilitySlot> taken = List.of(AbilitySlot.SECONDARY, AbilitySlot.TERTIARY, AbilitySlot.QUATERNARY, AbilitySlot.QUINARY);
            List<AbilitySlot> theirs = List.of(AbilitySlot.PRIMARY, AbilitySlot.SECONDARY, AbilitySlot.TERTIARY, AbilitySlot.QUATERNARY);
            for (int i = 0; i < 4; i++) {
                var shown = MimicryService.shown(absorber, keys.get(taken.get(i)));
                h.assertTrue(shown != null && shown.id().equals(pyro.get(theirs.get(i)).definition().id()),
                        "Taken " + (i + 1) + " shows Pyrokinesis's own move " + (i + 1));
            }
            h.assertTrue(MimicryService.copyTax(absorber, keys.get(AbilitySlot.SECONDARY).definition().id()) == 1,
                    "A taken move is the whole power, not a copy: no copy tax");
            h.assertTrue(MimicryService.echoLock(absorber, keys.get(AbilitySlot.SECONDARY)) == 0,
                    "Its first move is open at the absorber's Level 1");
            h.assertTrue(MimicryService.echoLock(absorber, keys.get(AbilitySlot.QUINARY)) > 0,
                    "Its later moves wait for the absorber's own Level, not the victim's 20");

            double before = PlayerEnergyService.getStamina(absorber);
            h.assertTrue(AbilityUseService.activateAssignedAction(absorber, AbilitySlot.SECONDARY, false) == AbilityUseResult.SUCCESS,
                    "Taken I casts Pyrokinesis's first move");
            h.assertTrue(PlayerEnergyService.getStamina(absorber) < before, "It pays stamina");
            h.succeed();
        } finally {
            cleanUp(absorber, victim);
        }
    }

    /** The Barrel Roll every flyer has comes with a taken Flight, at its owner's price. */
    @GameTest(template = "rewind_empty", batch = "absorption.barrel_roll")
    public static void aTakenFlightBarrelRolls(GameTestHelper h) {
        ServerPlayer absorber = hero(h, "absorb-roller", ModAbilities.ABSORPTION_ID, 5, 0);
        ServerPlayer victim = hero(h, "absorb-flyer", ModAbilities.FLIGHT_ID, 5, 2);
        pvpOn(h);
        try {
            h.assertTrue(PlayerPowerSyncService.innate(absorber, ModAbilities.ABSORPTION_ID).isEmpty(), "Holding nothing, there is no roll");
            h.assertTrue(AbsorptionService.takeAtOnce(absorber, victim), "Flight is taken");
            absorber.setPos(absorber.position().add(0, 30, 0));
            absorber.setOnGround(false);
            h.assertTrue(AbilityUseService.activateAssignedAction(absorber, AbilitySlot.SECONDARY, false) == AbilityUseResult.SUCCESS
                    && FlightService.hasActiveSession(absorber), "Taken I takes off");
            var hud = PlayerPowerSyncService.innate(absorber, ModAbilities.ABSORPTION_ID);
            h.assertTrue(hud.size() == 1 && hud.get(0).actionKey().equals(FlightSkillService.ROLL) && hud.get(0).energy() <= 4,
                    "The client is told of the roll, with no copy tax: " + hud);
            for (int side : new int[] {-1, 1}) {
                h.assertTrue(FlightSkillService.requestRoll(absorber, side) == AbilityUseResult.SUCCESS && FlightSkillService.isRolling(absorber),
                        "A taken flight rolls (side " + side + ")");
                for (int i = 0; i < 20; i++) FlightSkillService.tick(absorber);
                h.assertTrue(!FlightSkillService.isRolling(absorber), "The roll ends");
            }
            h.succeed();
        } finally {
            FlightSkillService.forget(absorber);
            FlightService.stopForPowerRemoval(absorber);
            FlightService.forgetCruise(absorber);
            cleanUp(absorber, victim);
        }
    }

    /**
     * Take Everything drinks blows, not the absorber's own over-exertion: the body pays a strain in full whatever is
     * kept, so keeping a third of it would only bank free damage to burst out. A blow is still drunk.
     */
    @GameTest(template = "rewind_empty", batch = "absorption.drink_strain", timeoutTicks = 20)
    public static void takeEverythingDrinksBlowsButNotTheBodysOwnStrain(GameTestHelper h) {
        ServerPlayer p = hero(h, "absorb-drinker", ModAbilities.ABSORPTION_ID, 6, 0);
        var run = new AbsorptionUltimates.TakeEverything(p, 5, null);
        try {
            h.assertTrue(com.jayptucker.heroesevolved.combat.Ultimates.start(run), "Take Everything starts");
            p.hurt(com.jayptucker.heroesevolved.energy.OverexertionService.source(p), 3);
            h.assertTrue(run.stored() == 0, "A strain keeps nothing: " + run.stored());
            p.invulnerableTime = 0;
            p.hurt(h.getLevel().damageSources().magic(), 3);
            h.assertTrue(run.stored() > 0, "A blow is drunk: " + run.stored());
            h.succeed();
        } finally {
            com.jayptucker.heroesevolved.combat.Ultimates.stop(p);
            cleanUp(p);
        }
    }
}

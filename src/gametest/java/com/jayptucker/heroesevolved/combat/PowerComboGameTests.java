package com.jayptucker.heroesevolved.combat;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combo.BottledSun;
import com.jayptucker.heroesevolved.combo.EchoChamber;
import com.jayptucker.heroesevolved.combo.GroundZero;
import com.jayptucker.heroesevolved.combo.Overclock;
import com.jayptucker.heroesevolved.combo.WarHorn;
import com.jayptucker.heroesevolved.combo.WorstFear;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Power combos (combat/PowerCombos, the combo package): the two presses, what refuses one, breaking, bosses, every combo's blow. */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class PowerComboGameTests {
    private static final float TOUGH = 200;
    /** Each test's own players and foes: tests in a batch run side by side, so cleanup touches only its own. */
    private static final Map<GameTestHelper, List<Entity>> MADE = new IdentityHashMap<>();
    /** Each test's sound listener, taken off the bus when the test is tidied. */
    private static final Map<GameTestHelper, Object> EARS = new IdentityHashMap<>();

    /** A player in the level (so partner searches find them) with {@code power} at {@code level}, {@code x} blocks from the foe. */
    private static ServerPlayer player(GameTestHelper h, ResourceLocation power, int level, double x) {
        ServerPlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "combo-test")) {
            @Override public boolean isInvulnerableTo(DamageSource damage) { return false; }
        };
        try {
            Connection connection = p.connection.getConnection();
            Field channel = Connection.class.getDeclaredField("channel");
            channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
            Field grace = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            grace.setAccessible(true);
            grace.setInt(p, 0);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 2, 5))).add(x, 0, 0));
        p.setYRot(x < 0 ? -90 : 90);
        p.setXRot(0);
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
        PlayerProgressionService.setPowerLevel(p, level);
        PlayerEnergyService.restore(p, PlayerEnergyService.getMaximumEnergy(p));
        h.getLevel().addNewPlayer(p);
        PowerCombos.resetCooldown(p);
        MADE.computeIfAbsent(h, k -> new ArrayList<>()).add(p);
        return p;
    }

    /** A tough foe between the players (200 health, so one blow never kills it), its AI on unless {@code still}. */
    private static <T extends Mob> T foe(GameTestHelper h, EntityType<T> type, boolean still) {
        T foe = type.create(h.getLevel());
        foe.setNoAi(still);
        foe.setPersistenceRequired();
        foe.getAttribute(Attributes.MAX_HEALTH).setBaseValue(TOUGH);
        foe.setHealth(TOUGH);
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 2, 5)));
        foe.moveTo(at.x, at.y, at.z, 0, 0);
        h.getLevel().addFreshEntity(foe);
        MADE.computeIfAbsent(h, k -> new ArrayList<>()).add(foe);
        return foe;
    }

    private static void tidy(GameTestHelper h) {
        Object ear = EARS.remove(h);
        if (ear != null) NeoForge.EVENT_BUS.unregister(ear);
        List<Entity> made = MADE.remove(h);
        if (made == null) return;
        for (Entity e : made) if (e instanceof ServerPlayer p) {
            PowerCombos.Run run = PowerCombos.run(p);
            if (run != null) PowerCombos.end(run, true);
            if (!PowerCombos.enabled(p)) PowerCombos.toggle(p);
            PowerCombos.resetCooldown(p);
        }
        for (Entity e : made) {
            if (e instanceof ServerPlayer p) { if (!p.isRemoved()) p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED); }
            else e.discard();
        }
    }

    private static void guarded(GameTestHelper h, Runnable step) {
        try { step.run(); }
        catch (RuntimeException | AssertionError e) { tidy(h); throw e; }
    }

    private static void later(GameTestHelper h, int ticks, Runnable step) {
        h.runAfterDelay(ticks, () -> guarded(h, step));
    }

    private static void done(GameTestHelper h) {
        tidy(h);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "combos.presses", timeoutTicks = 200)
    public static void twoPressesPlayTheComboAndBothPay(GameTestHelper h) {
        ServerPlayer time = player(h, ModAbilities.TIME_MANIPULATION_ID, 5, -3);
        ServerPlayer electro = player(h, ModAbilities.ELECTROKINESIS_ID, 5, 3);
        Mob foe = foe(h, EntityType.VINDICATOR, false);
        PowerCombos.Combo thunders = PowerCombos.byId("thousand_thunders");
        guarded(h, () -> {
            PowerCombos.Match m = PowerCombos.match(electro, time);
            h.assertTrue(m != null && m.combo() == thunders && m.first() == time && m.second() == electro,
                    "Space-Time and Electrokinesis play Thousand Thunders, Space-Time first whoever is asked first");
            h.assertTrue(PowerCombos.partners(time, electro), "Two players with no team and PvP off are partners");
            h.assertTrue(PowerCombos.comboable(electro, foe), "A hostile mob can be comboed");
            double before = PlayerEnergyService.getStamina(electro);
            h.assertTrue(PowerCombos.press(electro, foe.getId()), "The first press opens a window");
            h.assertTrue(PowerCombos.waiting(electro) && PowerCombos.waitingOn(electro) == foe, "The window is on the foe");
            h.assertFalse(PowerCombos.running(electro), "Nothing plays on one press");
            h.assertTrue(Math.abs(PlayerEnergyService.getStamina(electro) - before) < .01F, "The first press costs nothing");
            h.assertTrue(PowerCombos.press(time, foe.getId()), "The partner's press plays it");
            PowerCombos.Run run = PowerCombos.run(time);
            h.assertTrue(run != null && run == PowerCombos.run(electro) && run.combo == thunders && run.target == foe,
                    "Both players are in one run of Thousand Thunders on the foe");
            h.assertFalse(PowerCombos.waiting(electro), "The window closed when it played");
            int cost = PowerCombos.cost(thunders);
            h.assertTrue(cost > 0 && Math.abs(before - cost - PlayerEnergyService.getStamina(electro)) < .01F,
                    "Each pays " + cost + " stamina: " + before + " -> " + PlayerEnergyService.getStamina(electro));
            long now = h.getLevel().getGameTime();
            h.assertTrue(PowerCombos.readyAt(time) == now + PowerCombos.cooldown(thunders)
                    && PowerCombos.readyAt(electro) == PowerCombos.readyAt(time), "Both share the cooldown");
            h.assertTrue(foe.isNoAi(), "The foe's mind is switched off while it is held");
            // While it plays, the foe can't hurt either player and anything else is halved.
            float health = electro.getHealth();
            electro.hurt(electro.damageSources().mobAttack(foe), 6);
            h.assertTrue(electro.getHealth() == health, "The held foe's blow is turned aside");
            electro.invulnerableTime = 0;
            electro.hurt(electro.damageSources().generic(), 4);
            h.assertTrue(Math.abs(health - 2 - electro.getHealth()) < .01F, "Other harm is halved: " + electro.getHealth());
        });
        later(h, thunders.landAt() + 2, () -> {
            h.assertTrue(foe.getHealth() < TOUGH - 10, "The blow landed: " + foe.getHealth());
            h.assertFalse(foe.isNoAi(), "The foe has its mind back once the blow lands");
            foe.setNoAi(true); // so it doesn't fight the test players for the rest of the move
        });
        later(h, thunders.ticks() + 3, () -> {
            h.assertFalse(PowerCombos.running(time) || PowerCombos.running(electro), "It ended");
            h.assertFalse(PowerCombos.press(electro, foe.getId()), "The cooldown refuses another at once");
            done(h);
        });
    }

    @GameTest(template = "rewind_empty", batch = "combos.refusals", timeoutTicks = 60)
    public static void aPressNeedsAFittingPartnerALevelAndAFoe(GameTestHelper h) {
        ServerPlayer pyro = player(h, ModAbilities.PYROKINESIS_ID, 5, -3);
        Mob foe = foe(h, EntityType.VINDICATOR, true);
        guarded(h, () -> {
            h.assertFalse(PowerCombos.press(pyro, foe.getId()), "Alone, the press does nothing");
            ServerPlayer mind = player(h, ModAbilities.TELEPATHY_ID, 5, 3);
            h.assertTrue(PowerCombos.match(pyro, mind) == null, "Pyrokinesis and Telepathy have no combo");
            h.assertFalse(PowerCombos.press(pyro, foe.getId()), "A partner whose power doesn't fit can't answer");
            ServerPlayer cryo = player(h, ModAbilities.CRYOKINESIS_ID, 2, 3);
            h.assertFalse(PowerCombos.press(pyro, foe.getId()), "A partner below Power Level 3 can't answer");
            PlayerProgressionService.setPowerLevel(cryo, 3);
            PowerCombos.toggle(cryo);
            h.assertFalse(PowerCombos.enabled(cryo), "Shift + C switches combos off");
            h.assertFalse(PowerCombos.press(pyro, foe.getId()), "A partner with combos off isn't asked");
            PowerCombos.toggle(cryo);
            var villager = EntityType.VILLAGER.create(h.getLevel());
            villager.moveTo(foe.getX(), foe.getY(), foe.getZ() + 1);
            h.getLevel().addFreshEntity(villager);
            MADE.get(h).add(villager);
            h.assertFalse(PowerCombos.press(pyro, villager.getId()), "A villager is never comboed");
            h.assertTrue(PowerCombos.press(pyro, foe.getId()), "With a fitting partner at Level 3 the window opens");
            h.assertTrue(PowerCombos.partnersNear(pyro, foe).contains(cryo), "The cryokinetic is the one asked");
            cryo.setPos(cryo.getX() + 20, cryo.getY(), cryo.getZ()); // a test player's teleportTo goes nowhere
            h.assertFalse(PowerCombos.press(cryo, foe.getId()), "A partner more than 8 blocks from the foe can't join");
        });
        done(h);
    }

    @GameTest(template = "rewind_empty", batch = "combos.broken", timeoutTicks = 100)
    public static void leavingBreaksItWithNothingLanded(GameTestHelper h) {
        ServerPlayer hydro = player(h, ModAbilities.HYDROKINESIS_ID, 5, -3);
        ServerPlayer electro = player(h, ModAbilities.ELECTROKINESIS_ID, 5, 3);
        Mob foe = foe(h, EntityType.VINDICATOR, false);
        PowerCombos.Match m = PowerCombos.match(hydro, electro);
        guarded(h, () -> {
            h.assertTrue(m != null && m.combo().id().equals("live_water"), "Hydro and Electro play Live Water");
            PowerCombos.start(m, foe);
        });
        later(h, 6, () -> {
            h.assertTrue(PowerCombos.running(hydro) && foe.isNoAi(), "It is playing and the foe is held");
            hydro.serverLevel().removePlayerImmediately(hydro, Entity.RemovalReason.DISCARDED);
        });
        later(h, 8, () -> {
            h.assertFalse(PowerCombos.running(electro), "One player leaving breaks it for both");
            h.assertFalse(foe.isNoAi(), "The foe is let go");
            h.assertTrue(foe.getHealth() == TOUGH, "Nothing landed: " + foe.getHealth());
            h.assertTrue(PowerCombos.readyAt(electro) > h.getLevel().getGameTime(), "The cooldown still runs");
            done(h);
        });
    }

    @GameTest(template = "rewind_empty", batch = "combos.logout", timeoutTicks = 60)
    public static void aLogoutBreaksItButKeepsTheCooldown(GameTestHelper h) {
        ServerPlayer hydro = player(h, ModAbilities.HYDROKINESIS_ID, 5, -3);
        ServerPlayer electro = player(h, ModAbilities.ELECTROKINESIS_ID, 5, 3);
        Mob foe = foe(h, EntityType.VINDICATOR, true);
        guarded(h, () -> {
            PowerCombos.start(PowerCombos.match(hydro, electro), foe);
            PowerCombos.logout(new PlayerEvent.PlayerLoggedOutEvent(hydro));
            h.assertFalse(PowerCombos.running(hydro) || PowerCombos.running(electro), "Logging out breaks it for both");
            long now = h.getLevel().getGameTime();
            h.assertTrue(PowerCombos.readyAt(hydro) > now, "The cooldown outlasts the logout, so a relog can't skip it");
            h.assertTrue(PowerCombos.readyAt(electro) > now, "and the partner's still runs");
        });
        done(h);
    }

    @GameTest(template = "rewind_empty", batch = "combos.tired", timeoutTicks = 60)
    public static void aTiredPartnerIsTurnedAwayAndTheWindowStaysOpen(GameTestHelper h) {
        ServerPlayer pyro = player(h, ModAbilities.PYROKINESIS_ID, 5, -3);
        ServerPlayer tired = player(h, ModAbilities.CRYOKINESIS_ID, 5, 3);
        ServerPlayer rested = player(h, ModAbilities.CRYOKINESIS_ID, 5, 3);
        Mob foe = foe(h, EntityType.VINDICATOR, true);
        guarded(h, () -> {
            h.assertTrue(PowerCombos.cost(PowerCombos.byId("thermal_shock")) > 0, "Thermal Shock costs stamina");
            PlayerEnergyService.drain(tired, PlayerEnergyService.getStamina(tired));
            h.assertTrue(PowerCombos.press(pyro, foe.getId()), "The first press opens a window");
            h.assertFalse(PowerCombos.press(tired, foe.getId()), "A partner too tired to pay can't join");
            h.assertFalse(PowerCombos.running(pyro), "Nothing plays");
            h.assertTrue(PowerCombos.waiting(pyro), "The window stays open for someone else");
            h.assertTrue(PowerCombos.press(rested, foe.getId()), "A rested partner joins it");
            PowerCombos.Run run = PowerCombos.run(pyro);
            h.assertTrue(run != null && run == PowerCombos.run(rested) && !PowerCombos.running(tired),
                    "The rested partner plays it, not the tired one");
        });
        done(h);
    }

    @GameTest(template = "rewind_empty", batch = "combos.super", timeoutTicks = 60)
    public static void nobodyInASuperTakesPartInACombo(GameTestHelper h) {
        ServerPlayer pyro = player(h, ModAbilities.PYROKINESIS_ID, 5, -3);
        ServerPlayer cryo = player(h, ModAbilities.CRYOKINESIS_ID, 5, 3);
        Mob foe = foe(h, EntityType.VINDICATOR, true);
        guarded(h, () -> {
            h.assertTrue(Ultimates.cast(new AbilityUseContext(pyro, ModAbilities.PYROKINESIS_ID, 5, false), "hearthfire"), "Hearthfire starts");
            h.assertFalse(PowerCombos.ready(pyro), "A player in their own Super can't take part in a combo");
            h.assertFalse(PowerCombos.press(pyro, foe.getId()), "so their press opens no window");
            h.assertFalse(PowerCombos.partnersNear(cryo, foe).contains(pyro), "and no window asks them");
            Ultimates.stop(pyro);
            h.assertTrue(PowerCombos.press(pyro, foe.getId()), "Once it is over their press opens a window");
        });
        done(h);
    }

    @GameTest(template = "rewind_empty", batch = "combos.boss", timeoutTicks = 200)
    public static void aBossTakesTheBlowButIsNeverHeld(GameTestHelper h) {
        ServerPlayer tk = player(h, ModAbilities.TELEKINESIS_ID, 5, -3);
        ServerPlayer pyro = player(h, ModAbilities.PYROKINESIS_ID, 5, 3);
        Mob warden = foe(h, EntityType.WARDEN, true);
        Vec3 stood = warden.position();
        PowerCombos.Match m = PowerCombos.match(pyro, tk);
        guarded(h, () -> {
            h.assertTrue(warden.getType().is(PowerCombos.UNHELD), "The warden is in combo_unheld");
            h.assertTrue(PowerCombos.comboable(pyro, warden), "A boss can be comboed");
            h.assertTrue(m != null && m.combo().id().equals("comet") && m.first() == tk, "Telekinesis and Pyrokinesis play Comet");
            PowerCombos.Run run = PowerCombos.start(m, warden);
            h.assertFalse(run.held, "A boss is not held");
        });
        later(h, 20, () -> h.assertTrue(warden.position().distanceTo(stood) < .5,
                "Comet doesn't lift a boss: it stands at " + warden.position() + ", was " + stood));
        later(h, m.combo().landAt() + 2, () -> h.assertTrue(warden.getHealth() < TOUGH - 10, "The boss took the blow: " + warden.getHealth()));
        later(h, m.combo().ticks() + 3, () -> {
            h.assertFalse(PowerCombos.running(tk), "It ended");
            done(h);
        });
    }

    @GameTest(template = "rewind_empty", batch = "combos.dragon", timeoutTicks = 200)
    public static void theDragonIsReachedAtItsHeadAndStruckOnItsChest(GameTestHelper h) {
        PowerCombos.Combo c = PowerCombos.byId("ice_storm");
        ServerPlayer a = player(h, c.first(), 5, -3);
        ServerPlayer b = player(h, c.second(), 5, 3);
        // Its mind on (with it off a dragon never puts its parts on its body); it hovers where it is put.
        var dragon = EntityType.ENDER_DRAGON.create(h.getLevel());
        dragon.getAttribute(Attributes.MAX_HEALTH).setBaseValue(TOUGH);
        dragon.setHealth(TOUGH);
        Vec3 spot = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 2, 5)));
        // Its middle ten blocks off, over the far edge of the structure and high above the two of them, its head turned
        // their way (a dragon's head is toward -z at yaw 0) and its wings and bite well clear: out of reach feet to feet,
        // in reach of its neck. It stays over the structure's own chunks, which the test keeps loaded: a dragon in the
        // chunk next door (where a test placed far out can put it) is never ticked, so it never places its parts.
        dragon.moveTo(spot.x, spot.y + 7.5, spot.z + 6, 0, 0);
        h.getLevel().addFreshEntity(dragon);
        MADE.computeIfAbsent(h, k -> new ArrayList<>()).add(dragon);
        later(h, 3, () -> {
            h.assertTrue(dragon.position().distanceTo(a.position()) > PowerCombos.RANGE + PowerCombos.SLACK, "Its middle is out of reach");
            h.assertTrue(PowerCombos.near(a, dragon, 0) && PowerCombos.near(b, dragon, 0),
                    "Its nearest part is in reach: " + PowerCombos.reach(a, dragon) + ", " + PowerCombos.reach(b, dragon));
            Entity chest = PowerCombos.body(dragon);
            h.assertTrue(chest != dragon && chest.getBbHeight() < 4, "A combo aims at its chest, not its sixteen-block box (ticked "
                    + dragon.tickCount + " times, chest at " + chest.position() + ")");
            h.assertTrue(PowerCombos.comboable(a, dragon), "The dragon can be comboed");
            PowerCombos.Run run = PowerCombos.start(PowerCombos.match(b, a), dragon);
            h.assertFalse(run.held, "The dragon is never held");
            h.assertTrue(run.anchor.distanceTo(chest.position()) < .01, "The move stands round its chest: " + run.anchor + ", chest " + chest.position());
        });
        // Not the End's own dragon, so vanilla quarters a blow on its body; the End's is weighed by the Living Seal.
        later(h, 3 + c.landAt() + 2, () -> h.assertTrue(dragon.getHealth() < TOUGH - 4, "The dragon took the blow: " + dragon.getHealth()));
        later(h, 3 + c.ticks() + 3, () -> {
            h.assertFalse(PowerCombos.running(a) || PowerCombos.running(b), "It ended");
            done(h);
        });
    }

    @GameTest(template = "rewind_empty", batch = "combos.wither", timeoutTicks = 200)
    public static void aHoveringWitherIsStruckAndTheJawRisesFromTheGroundUnderIt(GameTestHelper h) {
        PowerCombos.Combo c = PowerCombos.byId("jawbreaker");
        ServerPlayer a = player(h, c.first(), 5, -3);
        ServerPlayer b = player(h, c.second(), 5, 3);
        Mob wither = foe(h, EntityType.WITHER, true);
        double floor = wither.getY();
        wither.setNoGravity(true);
        wither.moveTo(wither.getX(), floor + 2, wither.getZ());
        guarded(h, () -> {
            PowerCombos.Run run = PowerCombos.start(PowerCombos.match(b, a), wither);
            h.assertFalse(run.held, "The Wither is never held");
            h.assertTrue(Math.abs(run.anchor.y - (floor + 2)) < .05, "The move stands round it where it hovers: " + run.anchor);
            h.assertTrue(Math.abs(run.ground.y - floor) < .05, "The jaw rises from the ground under it: " + run.ground + ", floor " + floor);
            h.assertTrue(Math.abs(run.tall() - (run.height() + 2)) < .05, "and reaches its top: " + run.tall() + " for " + run.height());
        });
        later(h, c.landAt() + 2, () -> h.assertTrue(wither.getHealth() < TOUGH - 10, "The Wither took the blow: " + wither.getHealth()));
        later(h, c.ticks() + 3, () -> {
            h.assertFalse(PowerCombos.running(a) || PowerCombos.running(b), "It ended");
            done(h);
        });
    }

    @GameTest(template = "rewind_empty", batch = "combos.rift", timeoutTicks = 60)
    public static void theRiftWitherIsDrawnRoundAtMostFiveBlocksFromItsFeet(GameTestHelper h) {
        var rift = com.jayptucker.heroesevolved.registry.ModEntities.RIFT_WITHER.get().create(h.getLevel());
        Vec3 spot = Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(5, 2, 5)));
        rift.refreshDimensions(); // its fighting size, 5.2 by 8.8 (it is made at its summoning size)
        rift.moveTo(spot.x, spot.y, spot.z, 0, 0);
        h.getLevel().addFreshEntity(rift);
        MADE.computeIfAbsent(h, k -> new ArrayList<>()).add(rift);
        guarded(h, () -> {
            h.assertTrue(rift.getType().is(PowerCombos.UNHELD), "The Rift Wither is in combo_unheld");
            h.assertTrue(rift.getBbWidth() > PowerCombos.MAX_WIDTH && rift.getBbHeight() > PowerCombos.MAX_HEIGHT,
                    "It is bigger than a combo draws round: " + rift.getBbWidth() + "x" + rift.getBbHeight());
            h.assertTrue(PowerCombos.width(rift) == PowerCombos.MAX_WIDTH && PowerCombos.height(rift) == PowerCombos.MAX_HEIGHT,
                    "The art is held to " + PowerCombos.MAX_WIDTH + " by " + PowerCombos.MAX_HEIGHT);
            h.assertTrue(PowerCombos.feet(rift, 1).equals(rift.position()), "from its feet, so nothing round it hangs in the air");
        });
        done(h);
    }

    @GameTest(template = "rewind_empty", batch = "combos.thunders", timeoutTicks = 200)
    public static void thousandThundersLands(GameTestHelper h) { lands(h, "thousand_thunders"); }

    @GameTest(template = "rewind_empty", batch = "combos.water", timeoutTicks = 200)
    public static void liveWaterLandsAndJumpsToSoakedFoes(GameTestHelper h) {
        Mob other = foe(h, EntityType.VINDICATOR, true);
        other.moveTo(other.getX(), other.getY(), other.getZ() + 3);
        lands(h, "live_water");
        later(h, PowerCombos.byId("live_water").landAt() + 6, () ->
                h.assertTrue(other.getHealth() < TOUGH, "The chain or the splash reached the foe beside it: " + other.getHealth()));
    }

    @GameTest(template = "rewind_empty", batch = "combos.thermal", timeoutTicks = 200)
    public static void thermalShockLandsWithoutFreezingItsFoeFirst(GameTestHelper h) {
        Mob foe = lands(h, "thermal_shock");
        // Frozen solid, the blow would shatter for half again: 60% more than any other combo.
        later(h, PowerCombos.byId("thermal_shock").landAt() - 1, () -> h.assertFalse(
                com.jayptucker.heroesevolved.cryo.CryoService.isFrozen(foe), "The prism chills the foe but never freezes it solid"));
    }

    @GameTest(template = "rewind_empty", batch = "combos.comet", timeoutTicks = 200)
    public static void cometLiftsThrowsAndLands(GameTestHelper h) {
        Mob foe = lands(h, "comet");
        double floor = foe.getY();
        later(h, com.jayptucker.heroesevolved.combo.Comet.THROW - 2, () ->
                h.assertTrue(foe.getY() > floor + 2, "The foe is held up in the air before the throw: " + (foe.getY() - floor)));
    }

    @GameTest(template = "rewind_empty", batch = "combos.comet", timeoutTicks = 120)
    public static void cometsFireNeverKillsItsFoeBeforeTheBlow(GameTestHelper h) {
        PowerCombos.Combo c = PowerCombos.byId("comet");
        ServerPlayer a = player(h, c.first(), 5, -3);
        ServerPlayer b = player(h, c.second(), 5, 3);
        Mob foe = foe(h, EntityType.VINDICATOR, true);
        foe.setHealth(2); // one heart: before the fix its fire ticks took it at the top of the throw
        guarded(h, () -> h.assertTrue(PowerCombos.start(PowerCombos.match(b, a), foe).held, "An ordinary foe is held"));
        later(h, com.jayptucker.heroesevolved.combo.Comet.IGNITE + 4, () -> h.assertTrue(foe.isOnFire(), "It burns as it rises"));
        later(h, c.landAt() - 1, () -> h.assertTrue(foe.isAlive() && foe.getHealth() == 2,
                "Its fire took nothing before the blow: " + foe.getHealth()));
        later(h, c.landAt() + 2, () -> h.assertFalse(foe.isAlive(), "The blow killed it"));
        later(h, c.ticks() + 3, () -> {
            h.assertFalse(PowerCombos.running(a) || PowerCombos.running(b), "It ended");
            done(h);
        });
    }

    @GameTest(template = "rewind_empty", batch = "combos.wither", timeoutTicks = 200)
    public static void liveWaterLandsItsWholeBlowOnAWitherNoWaterSoaks(GameTestHelper h) {
        PowerCombos.Combo c = PowerCombos.byId("live_water");
        ServerPlayer a = player(h, c.first(), 5, -3);
        ServerPlayer b = player(h, c.second(), 5, 3);
        Mob wither = foe(h, EntityType.WITHER, true);
        float[] blow = {0}, before = {TOUGH};
        guarded(h, () -> blow[0] = PowerCombos.start(PowerCombos.match(b, a), wither).damage);
        later(h, c.landAt() - 1, () -> {
            before[0] = wither.getHealth();
            h.assertFalse(com.jayptucker.heroesevolved.hydro.HydroService.soaked(wither), "The Wither takes no effects: the sphere never soaks it");
        });
        // Sent in at two thirds for the soak it never got, it lost a third (armour takes about 3% more).
        later(h, c.landAt() + 2, () -> h.assertTrue(before[0] - wither.getHealth() >= blow[0] * .9F,
                "The whole blow landed though it is dry: " + (before[0] - wither.getHealth()) + " of " + blow[0]));
        later(h, c.ticks() + 3, () -> {
            h.assertFalse(PowerCombos.running(a) || PowerCombos.running(b), "It ended");
            done(h);
        });
    }

    @GameTest(template = "rewind_empty", batch = "combos.iceage", timeoutTicks = 200)
    public static void iceAgeLandsWithoutFreezingItsFoeFirst(GameTestHelper h) {
        Mob foe = lands(h, "ice_age");
        later(h, PowerCombos.byId("ice_age").landAt() - 1, () -> h.assertFalse(
                com.jayptucker.heroesevolved.cryo.CryoService.isFrozen(foe), "The glacier chills the foe but never freezes it solid"));
    }

    @GameTest(template = "rewind_empty", batch = "combos.icestorm", timeoutTicks = 200)
    public static void iceStormLandsWithoutFreezingItsFoeFirst(GameTestHelper h) {
        Mob foe = lands(h, "ice_storm");
        later(h, PowerCombos.byId("ice_storm").landAt() - 1, () -> h.assertFalse(
                com.jayptucker.heroesevolved.cryo.CryoService.isFrozen(foe), "The hail chills the foe but never freezes it solid"));
    }

    @GameTest(template = "rewind_empty", batch = "combos.avalanche", timeoutTicks = 200)
    public static void snowslideLandsAndBuriesItsFoe(GameTestHelper h) {
        Mob foe = lands(h, "avalanche");
        later(h, PowerCombos.byId("avalanche").landAt() + 3, () -> h.assertTrue(
                foe.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "The snow buries the foe: it is slowed"));
    }

    @GameTest(template = "rewind_empty", batch = "combos.elsewhen", timeoutTicks = 200)
    public static void elsewhenLandsAndDazesItsFoe(GameTestHelper h) {
        Mob foe = lands(h, "elsewhen");
        later(h, PowerCombos.byId("elsewhen").landAt() + 3, () -> h.assertTrue(
                foe.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN), "Every moment at once leaves the foe dazed"));
    }

    @GameTest(template = "rewind_empty", batch = "combos.stormgate", timeoutTicks = 200)
    public static void stormgateLands(GameTestHelper h) { lands(h, "stormgate"); }

    @GameTest(template = "rewind_empty", batch = "combos.shatter", timeoutTicks = 200)
    public static void glassChoirLandsWithoutFreezingItsFoeFirst(GameTestHelper h) {
        Mob foe = lands(h, "shatter_note");
        later(h, PowerCombos.byId("shatter_note").landAt() - 1, () -> h.assertFalse(
                com.jayptucker.heroesevolved.cryo.CryoService.isFrozen(foe), "The glaze chills the foe but never freezes it solid"));
    }

    @GameTest(template = "rewind_empty", batch = "combos.railgun", timeoutTicks = 200)
    public static void railgunPiercesTheFoeBehind(GameTestHelper h) {
        // The engineer stands at -3, so the slug flies toward +x: a foe two blocks behind is on its line.
        Mob behind = foe(h, EntityType.VINDICATOR, true);
        behind.moveTo(behind.getX() + 2, behind.getY(), behind.getZ());
        Mob aside = foe(h, EntityType.VINDICATOR, true);
        aside.moveTo(aside.getX(), aside.getY(), aside.getZ() + 3);
        lands(h, "railgun");
        later(h, PowerCombos.byId("railgun").landAt() + 3, () -> {
            h.assertTrue(behind.getHealth() < TOUGH - 5, "The slug went on through the foe behind: " + behind.getHealth());
            h.assertTrue(aside.getHealth() >= TOUGH, "A foe off the line is untouched (no splash): " + aside.getHealth());
        });
    }

    @GameTest(template = "rewind_empty", batch = "combos.synapse", timeoutTicks = 200)
    public static void synapseLandsAndStunsItsFoe(GameTestHelper h) {
        Mob foe = lands(h, "synapse");
        later(h, PowerCombos.byId("synapse").landAt() + 3, () -> {
            var slow = foe.getEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN);
            h.assertTrue(slow != null && slow.getAmplifier() >= 4, "The current down its nerves locks the foe up: " + slow);
        });
    }

    @GameTest(template = "rewind_empty", batch = "combos.fall", timeoutTicks = 200)
    public static void endlessFallFliesTheFlierUpAndDownAgain(GameTestHelper h) {
        Mob foe = lands(h, "endless_fall");
        PowerCombos.Combo c = PowerCombos.byId("endless_fall");
        double floor = foe.getY();
        ServerPlayer[] flier = {null};
        later(h, 1, () -> flier[0] = PowerCombos.live().stream().filter(r -> r.target == foe).findFirst().orElseThrow().second);
        // The test's structure is six blocks tall under a barrier lid, so the climb stops there, short of the breach.
        later(h, com.jayptucker.heroesevolved.combo.EndlessFall.DIVE - 1, () -> h.assertTrue(
                flier[0].getY() > floor + 2.5, "The flier climbs toward the sky breach: " + (flier[0].getY() - floor)));
        later(h, c.landAt() + 1, () -> {
            h.assertTrue(flier[0].getY() < floor + 2.5, "The flier dived down with the foe: " + (flier[0].getY() - floor));
            h.assertTrue(foe.position().distanceTo(foe.position().with(net.minecraft.core.Direction.Axis.Y, floor)) < .1,
                    "The foe's body never really left the ground");
        });
        later(h, c.ticks() + 2, () -> h.assertFalse(flier[0].isNoGravity(), "The flier falls normally again"));
    }

    @GameTest(template = "rewind_empty", batch = "combos.doors", timeoutTicks = 200)
    public static void manyDoorsLandsAndLeavesTheSpeedsterWhereTheyStood(GameTestHelper h) {
        Mob foe = lands(h, "many_doors");
        Vec3[] stood = {null};
        ServerPlayer[] speed = {null};
        later(h, 1, () -> {
            speed[0] = PowerCombos.live().stream().filter(r -> r.target == foe).findFirst().orElseThrow().second;
            stood[0] = speed[0].position();
        });
        later(h, PowerCombos.byId("many_doors").landAt() + 2, () -> h.assertTrue(speed[0].position().distanceTo(stood[0]) < .5,
                "The speedster's body stays put; only copies of it come out of the doors: " + speed[0].position() + " vs " + stood[0]));
    }

    @GameTest(template = "rewind_empty", batch = "combos.whirl", timeoutTicks = 200)
    public static void firewhirlLiftsTheFoeAndFlingsItAwayFromThePyrokinetic(GameTestHelper h) {
        Mob foe = lands(h, "firewhirl");
        Vec3[] stood = {null}, pyro = {null};
        later(h, 1, () -> {
            stood[0] = foe.position();
            pyro[0] = PowerCombos.live().stream().filter(r -> r.target == foe).findFirst().orElseThrow().second.position();
        });
        later(h, com.jayptucker.heroesevolved.combo.Firewhirl.FLING - 1, () ->
                h.assertTrue(foe.getY() > stood[0].y + 2, "The whirl lifts the foe up its middle: " + (foe.getY() - stood[0].y)));
        later(h, PowerCombos.byId("firewhirl").landAt() + 1, () -> {
            Vec3 moved = foe.position().subtract(stood[0]).multiply(1, 0, 1), away = stood[0].subtract(pyro[0]).multiply(1, 0, 1);
            h.assertTrue(moved.length() > 2.5, "The foe is flung out of the whirl: " + moved.length());
            h.assertTrue(moved.dot(away) > 0, "Out on the far side from the pyrokinetic");
            h.assertTrue(foe.getY() < stood[0].y + 1, "And comes down on the ground (the blow knocks it up a little): " + (foe.getY() - stood[0].y));
        });
    }

    @GameTest(template = "rewind_empty", batch = "combos.eruption", timeoutTicks = 200)
    public static void eruptionThrowsTheFoeUpOutOfTheCone(GameTestHelper h) {
        Mob foe = lands(h, "eruption");
        double floor = foe.getY();
        later(h, PowerCombos.byId("eruption").landAt() + 3, () ->
                h.assertTrue(foe.getY() > floor + 1, "The column of flame throws the foe up: " + (foe.getY() - floor)));
    }

    @GameTest(template = "rewind_empty", batch = "combos.jaw", timeoutTicks = 200)
    public static void jawbreakerLands(GameTestHelper h) { lands(h, "jawbreaker"); }

    @GameTest(template = "rewind_empty", batch = "combos.hammer", timeoutTicks = 200)
    public static void dropHammerLands(GameTestHelper h) { lands(h, "drop_hammer"); }

    @GameTest(template = "rewind_empty", batch = "combos.echo", timeoutTicks = 200)
    public static void echoChamberLands(GameTestHelper h) { lands(h, "echo_chamber"); }

    /** The dome's panes are all in before the cry, the doorway faces the sonic and the laps end on the blow. */
    @GameTest(template = "rewind_empty", batch = "combos.echo", timeoutTicks = 20)
    public static void theEchoChamberIsWholeButForItsDoorBeforeTheCry(GameTestHelper h) {
        float door = 1.1F, low = net.minecraft.util.Mth.HALF_PI * .9F;
        h.assertTrue(EchoChamber.pane(door, low, door) == EchoChamber.DOOR, "The doorway is low down on the sonic's side");
        h.assertTrue(EchoChamber.pane(door + net.minecraft.util.Mth.PI, low, door) != EchoChamber.DOOR, "The back of the dome is a wall");
        h.assertTrue(EchoChamber.pane(door, .05F, door) == EchoChamber.PANES - 1, "The crown is the last pane");
        for (int i = 0; i < EchoChamber.PANES; i++)
            h.assertTrue(EchoChamber.lands(i) < EchoChamber.SEALED, "Pane " + i + " is in before the dome is sealed");
        h.assertTrue(EchoChamber.lands(EchoChamber.DOOR) > EchoChamber.ENTER, "The door shuts behind the cry, not before it");
        h.assertTrue(EchoChamber.lapAt(EchoChamber.LAPS) == EchoChamber.LAND, "The last lap ends on the blow");
        h.assertTrue(EchoChamber.laps(EchoChamber.LAND - .01F) > EchoChamber.LAPS - .1F, "Every lap is run by the blow");
        h.succeed();
    }

    /** Containment's blast goes up out of the sphere: the foe inside takes all of it, a foe beside it none. */
    @GameTest(template = "rewind_empty", batch = "combos.contain", timeoutTicks = 200)
    public static void containmentSendsTheBlastUpAndSparesTheFoeBesideIt(GameTestHelper h) {
        Mob beside = foe(h, EntityType.VINDICATOR, true);
        beside.moveTo(beside.getX() + 2, beside.getY(), beside.getZ() + 1.5);
        lands(h, "containment");
        later(h, com.jayptucker.heroesevolved.combo.Containment.LAND + 2,
                () -> h.assertTrue(beside.getHealth() >= TOUGH, "Nothing beside the sphere is hurt: " + beside.getHealth()));
    }

    @GameTest(template = "rewind_empty", batch = "combos.horn", timeoutTicks = 200)
    public static void warHornLands(GameTestHelper h) { lands(h, "war_horn"); }

    /**
     * Worst Fear: the shapeshifter becomes what the foe fears (a vindicator, a monster with no fear of its own, fears an
     * iron golem), pounces, and is themselves again after; the foe runs from them once it has its mind back.
     */
    @GameTest(template = "rewind_empty", batch = "combos.fear", timeoutTicks = 260)
    public static void worstFearBecomesTheFoesFearAndTheFoeRuns(GameTestHelper h) {
        Mob foe = lands(h, "worst_fear", 50);
        later(h, WorstFear.SHIFT + 2, () -> {
            ServerPlayer shifter = PowerCombos.playing(foe).second;
            h.assertTrue(com.jayptucker.heroesevolved.shapeshift.ShapeshiftService.morphed(shifter), "The shapeshifter has become the fear");
            h.assertTrue(com.jayptucker.heroesevolved.shapeshift.ShapeshiftService.worn(shifter).type() == EntityType.IRON_GOLEM,
                    "A vindicator fears an iron golem: " + com.jayptucker.heroesevolved.shapeshift.ShapeshiftService.worn(shifter).type());
        });
        later(h, WorstFear.BACK + 2, () -> {
            h.assertFalse(com.jayptucker.heroesevolved.shapeshift.ShapeshiftService.morphed(PowerCombos.playing(foe).second),
                    "The shapeshifter is themselves again");
        });
        // lands() takes the foe's mind away again at the blow; give it back here so it can run from the shapeshifter.
        double[] near = {0};
        ServerPlayer[] held = {null};
        later(h, WorstFear.LAND + 4, () -> {
            foe.setNoAi(false);
            ServerPlayer shifter = held[0] = PowerCombos.playing(foe).second;
            near[0] = foe.distanceTo(shifter);
            h.assertTrue(com.jayptucker.heroesevolved.shapeshift.ShapeshiftTricks.frightened(foe), "The foe is frightened");
        });
        later(h, WorstFear.TICKS + 40, () -> {
            h.assertTrue(foe.getTarget() == null, "A frightened foe goes for nobody");
            ServerPlayer shifter = held[0];
            h.assertTrue(foe.distanceTo(shifter) > near[0] + 2, "The foe has run from the shapeshifter: " + near[0] + " -> " + foe.distanceTo(shifter));
        });
    }

    /**
     * Overclock: the blows land, and the speedster's own body never leaves where it stood (the copies at each blow are
     * drawn, not moved), so nothing can be pushed or swept off its spot by the run.
     */
    @GameTest(template = "rewind_empty", batch = "combos.clock", timeoutTicks = 200)
    public static void overclockHitsFromEverySideWithoutMovingTheSpeedster(GameTestHelper h) {
        Mob foe = lands(h, "overclock");
        later(h, 1, () -> {
            ServerPlayer speed = PowerCombos.playing(foe).second;
            Vec3 stood = speed.position();
            later(h, Overclock.LAND, () -> h.assertTrue(speed.position().distanceTo(stood) < .5,
                    "The speedster stays where they stood: " + speed.position().distanceTo(stood)));
        });
        // The blows come from every side: no two in a row from the same quarter.
        Vec3 feet = Vec3.ZERO;
        for (int i = 1; i < Overclock.STRIKES - 1; i++) {
            Vec3 a = Overclock.strike(feet, .6F, 1.9F, i - 1), b = Overclock.strike(feet, .6F, 1.9F, i);
            double turn = Math.abs(Math.atan2(a.z, a.x) - Math.atan2(b.z, b.x));
            h.assertTrue(Math.min(turn, Math.PI * 2 - turn) > Math.PI / 2, "Blow " + i + " comes from another side");
        }
    }

    /** Worst Fear shows each creature vanilla's own fear where it has one. */
    @GameTest(template = "rewind_empty", batch = "combos.fear", timeoutTicks = 20)
    public static void worstFearKnowsVanillasFears(GameTestHelper h) {
        h.assertTrue(WorstFear.fear(EntityType.CREEPER) == EntityType.CAT, "A creeper fears a cat");
        h.assertTrue(WorstFear.fear(EntityType.SKELETON) == EntityType.WOLF, "A skeleton fears a wolf");
        h.assertTrue(WorstFear.fear(EntityType.VILLAGER) == EntityType.ZOMBIE, "A villager fears a zombie");
        h.assertTrue(WorstFear.fear(EntityType.ZOMBIE) == EntityType.IRON_GOLEM, "A monster with no fear of its own fears a golem");
        h.assertTrue(WorstFear.fear(EntityType.COW) == EntityType.WOLF, "Anything else fears a wolf");
        h.succeed();
    }

    /** Bottled Sun's funnel holds the blast: a foe inside it takes the blast too, a foe outside it nothing. */
    @GameTest(template = "rewind_empty", batch = "combos.sun", timeoutTicks = 200)
    public static void theBottledSunHoldsItsBlastInsideTheFunnel(GameTestHelper h) {
        Mob inside = foe(h, EntityType.VINDICATOR, true), outside = foe(h, EntityType.VINDICATOR, true);
        inside.moveTo(inside.getX() + .4, inside.getY(), inside.getZ() - 1.7);
        outside.moveTo(outside.getX(), outside.getY(), outside.getZ() + 5);
        lands(h, "bottled_sun");
        later(h, BottledSun.LAND + 2, () -> {
            h.assertTrue(inside.getHealth() < TOUGH, "A foe inside the funnel takes the blast: " + inside.getHealth());
            h.assertTrue(outside.getHealth() >= TOUGH, "Nothing outside the funnel is hurt: " + outside.getHealth());
        });
    }

    /**
     * Ground Zero: the regenerator runs in and holds the foe, the blast hurts the foe and a foe in its reach, and the
     * regenerator at its heart takes nothing.
     */
    @GameTest(template = "rewind_empty", batch = "combos.zero", timeoutTicks = 200)
    public static void groundZeroBurnsTheFoeAndSparesTheRegenerator(GameTestHelper h) {
        Mob beside = foe(h, EntityType.VINDICATOR, true);
        beside.moveTo(beside.getX() - 2, beside.getY(), beside.getZ() + 1.5);
        Mob foe = lands(h, "ground_zero");
        later(h, GroundZero.GRAB + 2, () -> {
            ServerPlayer regen = PowerCombos.playing(foe).first;
            h.assertTrue(regen.position().distanceTo(foe.position()) < 1.6, "The regenerator holds the foe: " + regen.position().distanceTo(foe.position()));
        });
        later(h, GroundZero.LAND + 2, () -> {
            ServerPlayer regen = PowerCombos.playing(foe).first;
            // The foe has its mind back once the blow lands and may swing at the regenerator beside it: that is fair.
            DamageSource last = regen.getLastDamageSource();
            h.assertTrue(last == null || last.getEntity() == foe, "Nothing but the foe's own swing hurts the regenerator: "
                    + (last == null ? "" : last.getMsgId() + " by " + last.getEntity()));
            h.assertTrue(beside.getHealth() < TOUGH, "A foe in the blast's reach takes the splash: " + beside.getHealth());
        });
    }

    /** War Horn's rings stand in a line from the mouth toward the foe, flaring and short of it, all built before the cry. */
    @GameTest(template = "rewind_empty", batch = "combos.horn", timeoutTicks = 20)
    public static void theWarHornFlaresTowardTheFoeAndIsBuiltBeforeTheCry(GameTestHelper h) {
        Vec3 mouth = WarHorn.from(Vec3.ZERO), foe = WarHorn.to(new Vec3(6, 0, 0), 1.9F);
        double last = 0;
        for (int i = 0; i < WarHorn.RINGS; i++) {
            Vec3 at = WarHorn.ring(mouth, foe, i);
            h.assertTrue(at.x > last && at.x < foe.x - 1, "Ring " + i + " stands between the mouth and the foe: " + at);
            last = at.x;
            h.assertTrue(i == 0 || WarHorn.radius(i) > WarHorn.radius(i - 1), "The horn flares toward the foe");
            h.assertTrue(WarHorn.lands(i) <= WarHorn.BUILT && WarHorn.BUILT < WarHorn.CRY, "Ring " + i + " stands before the cry");
            h.assertTrue(WarHorn.passes(i) > WarHorn.CRY && WarHorn.passes(i) < WarHorn.LAND, "The cry passes ring " + i + " before the blow");
        }
        // Up close the rings still fit between the two.
        Vec3 near = WarHorn.to(new Vec3(2.5, 0, 0), 1.9F);
        h.assertTrue(WarHorn.ring(mouth, near, WarHorn.RINGS - 1).x < near.x, "Up close the last ring stops short of the foe");
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "combos.earthfall", timeoutTicks = 200)
    public static void earthfallFliesTheFlierUpAndDownAgain(GameTestHelper h) {
        Mob foe = lands(h, "earthfall");
        PowerCombos.Combo c = PowerCombos.byId("earthfall");
        double floor = foe.getY();
        ServerPlayer[] flier = {null};
        later(h, 1, () -> flier[0] = PowerCombos.live().stream().filter(r -> r.target == foe).findFirst().orElseThrow().first);
        // The test's structure is six blocks tall under a barrier lid, so the climb stops there, short of the top.
        later(h, com.jayptucker.heroesevolved.combo.Earthfall.DIVE - 1, () -> h.assertTrue(
                flier[0].getY() > floor + 2.5, "The flier climbs with the foe: " + (flier[0].getY() - floor)));
        later(h, c.landAt() + 1, () -> {
            h.assertTrue(flier[0].getY() < floor + 2.5, "The flier dived down with it: " + (flier[0].getY() - floor));
            h.assertTrue(Math.abs(foe.getY() - floor) < .1, "The foe's body never really left the ground");
        });
        later(h, c.ticks() + 2, () -> h.assertFalse(flier[0].isNoGravity(), "The flier falls normally again"));
    }

    /** Plays combo {@code id} between two players with its powers and checks it lands and ends. */
    private static Mob lands(GameTestHelper h, String id) { return lands(h, id, 0); }

    /** As {@link #lands(GameTestHelper, String)}, the test ending {@code after} ticks later, for checks after the combo. */
    private static Mob lands(GameTestHelper h, String id, int after) {
        PowerCombos.Combo c = PowerCombos.byId(id);
        ServerPlayer a = player(h, c.first(), 5, -3);
        ServerPlayer b = player(h, c.second(), 5, 3);
        Mob foe = foe(h, EntityType.VINDICATOR, false);
        float[] blow = {0};
        // Every sound the combo broadcasts round its foe. The stopped-time track (83.6 s) is client/sound/TimeStopSound's
        // alone: Ice Age and Elsewhen once broadcast it as a sting, and it played on a minute past them, doubled by the next stop.
        List<SoundEvent> heard = new ArrayList<>();
        Vec3 room = foe.position();
        java.util.function.Consumer<PlayLevelSoundEvent.AtPosition> ear = e -> {
            if (e.getLevel() == h.getLevel() && e.getPosition().closerThan(room, 12)) heard.add(e.getSound().value());
        };
        NeoForge.EVENT_BUS.addListener(ear);
        EARS.put(h, ear);
        guarded(h, () -> {
            // Asked the wrong way round, so it must put them in order; two of the same power (Jawbreaker) have none.
            PowerCombos.Match m = c.first().equals(c.second()) ? PowerCombos.match(a, b) : PowerCombos.match(b, a);
            h.assertTrue(m != null && m.combo() == c && m.first() == a, id + " is these two powers' combo, " + c.first() + " first");
            PowerCombos.Run run = PowerCombos.start(m, foe);
            h.assertTrue(run.held && foe.isNoAi(), "An ordinary foe is held");
            blow[0] = run.damage;
        });
        float[] before = {TOUGH};
        // Only a little before the blow (Comet sets the foe alight, but a held foe's fire ticks wait for the blow).
        later(h, c.landAt() - 1, () -> {
            before[0] = foe.getHealth();
            h.assertTrue(before[0] > TOUGH - 6, id + ": nothing big hurts before the blow: " + before[0]);
        });
        later(h, c.landAt() + 2, () -> {
            h.assertTrue(foe.getHealth() < before[0] - 10, id + ": the blow landed: " + before[0] + " -> " + foe.getHealth());
            // All of it: a blow split over two hits on one tick loses the smaller to the foe's hurt immunity (Ice Storm did).
            h.assertTrue(before[0] - foe.getHealth() >= blow[0] * .9F, id + ": the whole blow landed: " + (before[0] - foe.getHealth()) + " of " + blow[0]);
            h.assertFalse(foe.isNoAi(), id + ": the foe has its mind back once the blow lands");
            foe.setNoAi(true); // so it doesn't fight the test players for the rest of the move
        });
        later(h, c.ticks() + 3, () -> {
            h.assertFalse(PowerCombos.running(a) || PowerCombos.running(b), id + " ended");
            h.assertFalse(heard.isEmpty(), id + ": its sounds were heard");
            h.assertFalse(heard.contains(com.jayptucker.heroesevolved.sounds.ModSounds.TIME_STOP.get()),
                    id + " never broadcasts the stopped-time track: only a time stop plays it, on each client");
        });
        later(h, c.ticks() + 4 + after, () -> done(h));
        return foe;
    }

    @GameTest(template = "rewind_empty", batch = "combos.console", timeoutTicks = 60)
    public static void theConsolePlaysAndBreaksOne(GameTestHelper h) {
        ServerPlayer cryo = player(h, ModAbilities.CRYOKINESIS_ID, 5, -3);
        ServerPlayer pyro = player(h, ModAbilities.PYROKINESIS_ID, 5, 3);
        Mob foe = foe(h, EntityType.VINDICATOR, true);
        guarded(h, () -> {
            h.assertTrue(ComboCommands.status(h.getLevel().getServer(), cryo).contains("can play"), "The status names what they can play");
            String said = ComboCommands.start(cryo, null, null);
            h.assertTrue(PowerCombos.running(cryo) && PowerCombos.run(cryo).target == foe, "Play starts it at once: " + said);
            h.assertTrue(ComboCommands.status(h.getLevel().getServer(), null).contains("Playing"), "The status shows it playing");
            ComboCommands.stop(pyro);
            h.assertFalse(PowerCombos.running(cryo) || PowerCombos.running(pyro), "Cancel breaks it");
            h.assertTrue(PowerCombos.readyAt(cryo) > h.getLevel().getGameTime(), "It left a cooldown");
            ComboCommands.reset(cryo);
            h.assertTrue(PowerCombos.readyAt(cryo) < h.getLevel().getGameTime(), "Clear their cooldown clears it");
            ComboCommands.toggle(cryo);
            h.assertFalse(PowerCombos.enabled(cryo), "The console switches combos off");
        });
        done(h);
    }
}

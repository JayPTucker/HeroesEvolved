package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.PowerResources;
import com.jayptucker.heroesevolved.ability.PowerResources.Resource;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.electro.ElectroMoves;
import com.jayptucker.heroesevolved.electro.Rungs;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.pyro.PyroService;
import com.jayptucker.heroesevolved.quake.QuakeKit;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A power's own resource reaches whoever can use it (ability/PowerResources), the server's upkeep and the HUD's rings
 * alike: an empath carrying Electrokinesis sees its rungs and keeps them while it is the set they channel, one carrying two resource powers sees both, letting
 * a copy go takes its ring and its store with it, and an electrokinetic's own rungs are their own. The HUD asks the same
 * rule through {@code ClientPowerState.holds} with what the server sends it (the power snapshot and
 * {@code MimicMemoryPayload}), which {@link #client} rebuilds here.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class MimicGaugeGameTests {
    private static ServerPlayer player(GameTestHelper h, ResourceLocation power, double x, String name) {
        var p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), name));
        try {
            Connection connection = p.connection.getConnection();
            Field channel = Connection.class.getDeclaredField("channel"); channel.setAccessible(true);
            if (connection.channel() == null) channel.set(connection, new EmbeddedChannel());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
        p.setPos(Vec3.atBottomCenterOf(h.absolutePos(BlockPos.containing(x, 2, 2))));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
        PlayerProgressionService.setPowerLevel(p, 15);
        h.getLevel().addNewPlayer(p);
        return p;
    }

    private static ServerPlayer mimic(GameTestHelper h, double x, String name, ResourceLocation... carried) {
        ServerPlayer p = player(h, ModAbilities.MIMICRY_ID, x, name);
        for (ResourceLocation power : carried) h.assertTrue(MimicryService.remember(p, power, 4), "The empath keeps a set of " + power);
        return p;
    }

    /**
     * What the HUD decides for this player: the same rule, fed what the client is told (its own powers from the power
     * snapshot, the carried sets as the memory payload names them).
     */
    private static boolean client(ServerPlayer p, Resource resource) {
        Set<ResourceLocation> owned = PlayerAbilityService.getData(p).assignedPower().filter(e -> e.getValue().isUnlocked())
                .map(e -> Set.of(e.getKey())).orElse(Set.of());
        // MimicMemoryPayload names each set by its path; ClientPowerState.carried reads it back the same way.
        List<ResourceLocation> carried = MimicryService.memory(p).powers().stream()
                .map(power -> ResourceLocation.fromNamespaceAndPath("heroesevolved", power.getPath())).toList();
        return PowerResources.usable(resource, owned, carried);
    }

    /** Rungs up {@code p}'s back once the server has looked at them again; -1 when they have none at all. */
    private static double rungs(ServerPlayer p) {
        Rungs.RUNGS.tick(p.server);
        return Rungs.RUNGS.pools().stream().filter(pool -> pool.player == p).mapToDouble(pool -> pool.amount).findFirst().orElse(-1);
    }

    private static void done(ServerPlayer... players) {
        for (ServerPlayer p : players) {
            ElectroMoves.forget(p);
            QuakeKit.forget(p);
            MimicryService.forget(p);
            p.setData(ModDataAttachments.MIMIC_MEMORY, MimicryService.Memory.empty());
            p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        }
    }

    @GameTest(template = "rewind_empty", batch = "mimicry.gauges", timeoutTicks = 100)
    public static void anEmpathCarryingElectrokinesisKeepsAndSeesItsRungs(GameTestHelper h) {
        ServerPlayer p = mimic(h, 1, "charge-mimic", ModAbilities.ELECTROKINESIS_ID);
        h.assertTrue(PowerResources.holds(p, Resource.CHARGE), "Carrying Electrokinesis, the empath can use its rungs");
        h.assertTrue(client(p, Resource.CHARGE), "...and the HUD's rule, fed the memory it is sent, shows their ring");
        h.assertFalse(PowerResources.holds(p, Resource.HEAT) || client(p, Resource.HEAT), "Nothing carried, no Heat ring");
        Rungs.RUNGS.pool(p).amount = 1;
        double left = rungs(p);
        h.assertTrue(left >= 1 && left < 1.1, "What an Echo leaves of the rungs stays while the set is channelled: " + left);
        done(p);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "mimicry.gauges", timeoutTicks = 100)
    public static void anEmpathCarryingTwoResourcePowersSeesBoth(GameTestHelper h) {
        ServerPlayer p = mimic(h, 1, "two-mimic", ModAbilities.ELECTROKINESIS_ID, ModAbilities.PYROKINESIS_ID,
                ModAbilities.REGENERATION_ID);
        try {
            h.assertTrue(client(p, Resource.CHARGE) && client(p, Resource.HEAT), "Electrokinesis and Pyrokinesis carried: both rings show");
            h.assertTrue(PowerResources.holds(p, Resource.CHARGE) && PowerResources.holds(p, Resource.HEAT),
                    "...and the server keeps both (Pyrokinesis's state reaches the empath's HUD)");
            h.assertTrue(ModAbilities.REGENERATION_ID.equals(MimicryService.memory(p).current()), "The newest set is channelled");
            h.assertFalse(PowerResources.holds(p, Resource.REGROWTH) || client(p, Resource.REGROWTH),
                    "Regrowth is gathered only from an owner's own wounds: a copy shows no ring it could never fill");
            h.assertFalse(client(p, Resource.MOMENTUM) || client(p, Resource.STRAIN), "Powers not carried show nothing");
            h.succeed();
        } finally { done(p); }
    }

    @GameTest(template = "rewind_empty", batch = "mimicry.gauges", timeoutTicks = 120)
    public static void lettingACopyGoHidesItsRingAndTakesItsStore(GameTestHelper h) {
        ServerPlayer p = mimic(h, 1, "swap-mimic", ModAbilities.ELECTROKINESIS_ID, ModAbilities.QUAKE_ID);
        QuakeKit.strain(p, 30);
        h.runAfterDelay(5, () -> {
            h.assertTrue(QuakeKit.strain(p) > 0, "A borrowed quake's Strain is kept while Quake is carried, got " + QuakeKit.strain(p));
            h.assertTrue(client(p, Resource.STRAIN), "...and shows");
            // Let Electrokinesis go: the wheel's Shift + right-click on its place (kept sets follow the near place, if any).
            int slot = MimicryService.memory(p).slots().stream().map(MimicryService.Imprint::power).toList()
                    .indexOf(ModAbilities.ELECTROKINESIS_ID);
            h.assertTrue(MimicryService.forgetSlot(p, slot), "The empath lets Electrokinesis go");
            h.assertFalse(PowerResources.holds(p, Resource.CHARGE) || client(p, Resource.CHARGE), "Its ring hides at once");
            h.assertTrue(client(p, Resource.STRAIN), "The set still carried keeps its ring");
            h.assertTrue(rungs(p) < 0, "A copy let go takes its rungs with it");
            slot = MimicryService.memory(p).slots().stream().map(MimicryService.Imprint::power).toList().indexOf(ModAbilities.QUAKE_ID);
            h.assertTrue(MimicryService.forgetSlot(p, slot), "...then Quake");
            h.runAfterDelay(3, () -> {
                try {
                    h.assertTrue(QuakeKit.strain(p) == 0 && !client(p, Resource.STRAIN), "Quake let go: its Strain and ring go too");
                    h.succeed();
                } finally { done(p); }
            });
        });
    }

    @GameTest(template = "rewind_empty", batch = "mimicry.gauges", timeoutTicks = 100)
    public static void anElectrokineticsRungsAreTheirOwn(GameTestHelper h) {
        ServerPlayer sparky = player(h, ModAbilities.ELECTROKINESIS_ID, 1, "own-charge");
        ServerPlayer plain = player(h, ModAbilities.PYROKINESIS_ID, 4, "no-charge");
        try {
            h.assertTrue(PowerResources.holds(sparky, Resource.CHARGE) && !PowerResources.borrowed(sparky, Resource.CHARGE)
                    && client(sparky, Resource.CHARGE), "An electrokinetic holds the rungs as their own, and sees it");
            h.assertFalse(client(sparky, Resource.HEAT) || client(sparky, Resource.STRAIN), "...and no other power's ring");
            Rungs.RUNGS.pool(sparky).amount = 2;
            double left = rungs(sparky);
            h.assertTrue(left >= 2 && left < 2.1, "They keep what they have, and it climbs back: " + left);
            // A stale memory on someone who is no empath never lends them anything.
            plain.setData(ModDataAttachments.MIMIC_MEMORY, MimicryService.Memory.empty());
            h.assertFalse(PowerResources.usable(Resource.CHARGE, Set.of(ModAbilities.PYROKINESIS_ID), List.of(ModAbilities.ELECTROKINESIS_ID)),
                    "Carried sets count only for an empath");
            h.assertFalse(PowerResources.holds(plain, Resource.CHARGE) || client(plain, Resource.CHARGE),
                    "Someone who can't use them sees no ring");
            h.succeed();
        } finally { done(sparky, plain); }
    }
}

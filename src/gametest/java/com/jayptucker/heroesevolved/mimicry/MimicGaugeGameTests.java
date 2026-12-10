package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.PowerResources;
import com.jayptucker.heroesevolved.ability.PowerResources.Resource;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.electro.ElectroService;
import com.jayptucker.heroesevolved.events.ElectroEvents;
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
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A power's own resource reaches whoever can use it (ability/PowerResources), the server's upkeep and the HUD's rings
 * alike: an empath carrying Electrokinesis keeps and sees its Charge, one carrying two resource powers sees both, letting
 * a copy go takes its ring and its store with it, and an electrokinetic's own Charge is as it was. The HUD asks the same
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

    private static void tickPlayer(ServerPlayer p) { ElectroEvents.onPlayerTick(new PlayerTickEvent.Post(p)); }

    private static void done(ServerPlayer... players) {
        for (ServerPlayer p : players) {
            ElectroService.forget(p);
            QuakeKit.forget(p);
            MimicryService.forget(p);
            p.setData(ModDataAttachments.MIMIC_MEMORY, MimicryService.Memory.empty());
            p.serverLevel().removePlayerImmediately(p, Entity.RemovalReason.DISCARDED);
        }
    }

    @GameTest(template = "rewind_empty", batch = "mimicry.gauges", timeoutTicks = 100)
    public static void anEmpathCarryingElectrokinesisKeepsAndSeesItsCharge(GameTestHelper h) {
        ServerPlayer p = mimic(h, 1, "charge-mimic", ModAbilities.ELECTROKINESIS_ID);
        h.assertTrue(PowerResources.holds(p, Resource.CHARGE), "Carrying Electrokinesis, the empath can use Charge");
        h.assertTrue(client(p, Resource.CHARGE), "...and the HUD's rule, fed the memory it is sent, shows the Charge ring");
        h.assertFalse(PowerResources.holds(p, Resource.HEAT) || client(p, Resource.HEAT), "Nothing carried, no Heat ring");
        ElectroService.addCharge(p, 60);
        tickPlayer(p);
        h.assertTrue(ElectroService.charge(p) == 60, "The Charge an Echo builds stays while the set is carried, got " + ElectroService.charge(p));
        h.runAfterDelay(3, () -> {
            try {
                h.assertTrue(ElectroService.syncedCharge(p) == 60, "The server tells the empath's HUD its Charge, sent "
                        + ElectroService.syncedCharge(p));
                h.succeed();
            } finally { done(p); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "mimicry.gauges", timeoutTicks = 100)
    public static void anEmpathCarryingTwoResourcePowersSeesBoth(GameTestHelper h) {
        ServerPlayer p = mimic(h, 1, "two-mimic", ModAbilities.ELECTROKINESIS_ID, ModAbilities.PYROKINESIS_ID,
                ModAbilities.REGENERATION_ID);
        try {
            h.assertTrue(client(p, Resource.CHARGE) && client(p, Resource.HEAT), "Electrokinesis and Pyrokinesis carried: both rings show");
            h.assertTrue(PowerResources.holds(p, Resource.CHARGE) && PyroService.heated(p),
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
        ElectroService.addCharge(p, 40);
        QuakeKit.strain(p, 30);
        h.runAfterDelay(5, () -> {
            h.assertTrue(QuakeKit.strain(p) > 0, "A borrowed quake's Strain is kept while Quake is carried, got " + QuakeKit.strain(p));
            h.assertTrue(client(p, Resource.STRAIN), "...and shows");
            // Let Electrokinesis go: the wheel's Shift + right-click on its place (kept sets follow the near place, if any).
            int slot = MimicryService.memory(p).slots().stream().map(MimicryService.Imprint::power).toList()
                    .indexOf(ModAbilities.ELECTROKINESIS_ID);
            h.assertTrue(MimicryService.forgetSlot(p, slot), "The empath lets Electrokinesis go");
            h.assertFalse(PowerResources.holds(p, Resource.CHARGE) || client(p, Resource.CHARGE), "Its Charge ring hides at once");
            h.assertTrue(client(p, Resource.STRAIN), "The set still carried keeps its ring");
            tickPlayer(p);
            h.assertTrue(ElectroService.charge(p) == 0, "A copy let go takes its Charge with it, left " + ElectroService.charge(p));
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
    public static void anElectrokineticsOwnChargeIsUnchanged(GameTestHelper h) {
        ServerPlayer sparky = player(h, ModAbilities.ELECTROKINESIS_ID, 1, "own-charge");
        ServerPlayer plain = player(h, ModAbilities.PYROKINESIS_ID, 4, "no-charge");
        try {
            h.assertTrue(PowerResources.holds(sparky, Resource.CHARGE) && !PowerResources.borrowed(sparky, Resource.CHARGE)
                    && client(sparky, Resource.CHARGE), "An electrokinetic holds Charge as their own, and sees it");
            h.assertFalse(client(sparky, Resource.HEAT) || client(sparky, Resource.STRAIN), "...and no other power's ring");
            ElectroService.addCharge(sparky, 70);
            tickPlayer(sparky);
            h.assertTrue(ElectroService.charge(sparky) == 70, "Their tick keeps their Charge, got " + ElectroService.charge(sparky));
            // A stale memory on someone who is no empath never lends them anything.
            plain.setData(ModDataAttachments.MIMIC_MEMORY, MimicryService.Memory.empty());
            h.assertFalse(PowerResources.usable(Resource.CHARGE, Set.of(ModAbilities.PYROKINESIS_ID), List.of(ModAbilities.ELECTROKINESIS_ID)),
                    "Carried sets count only for an empath");
            h.assertFalse(PowerResources.holds(plain, Resource.CHARGE) || client(plain, Resource.CHARGE),
                    "Someone who can't use Charge sees no ring");
            h.succeed();
        } finally { done(sparky, plain); }
    }
}

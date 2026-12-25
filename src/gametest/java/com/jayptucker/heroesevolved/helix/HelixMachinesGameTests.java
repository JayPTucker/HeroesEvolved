package com.jayptucker.heroesevolved.helix;

import com.jayptucker.heroesevolved.meteor.Meteor;
import com.jayptucker.heroesevolved.meteor.MeteorGeometry;
import com.jayptucker.heroesevolved.meteor.Meteors;
import com.jayptucker.heroesevolved.trace.Traces;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.UUID;

/**
 * The Helixite ladder's own machines and tools (Trello #250): the Fallfinder hears a meteor and signals, the Sky
 * Shield bursts a falling star in the sky and pays for it, and nothing runs without RF and a Corona Cell. Also the
 * Trace Scanner (what and where, never whose) and the Eclipse Glasses' look at the Sun.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class HelixMachinesGameTests {
    private static BlockPos floor(GameTestHelper h) { return h.absolutePos(new BlockPos(5, 2, 5)); }

    @GameTest(template = "rewind_empty", batch = "helix.radar", timeoutTicks = 80)
    public static void theRadarHearsAMeteorOnlyWhenPoweredAndSignalsWhileItFalls(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = floor(h);
        level.setBlockAndUpdate(at, HelixMachines.METEOR_RADAR.get().defaultBlockState());
        var radar = (MeteorRadar.Entity) level.getBlockEntity(at);
        Meteor m = Meteors.drop(level, Vec3.atBottomCenterOf(at).add(12, 0, 0));
        h.runAfterDelay(15, () -> {
            h.assertTrue(!radar.inbound() && !level.getBlockState(at).getValue(CellMachine.ACTIVE),
                    "With no RF and no cell the radar hears nothing: " + radar.waiting(MachinePower.RADAR.perTick()));
            radar.stock();
        });
        h.runAfterDelay(40, () -> {
            try {
                h.assertTrue(radar.inbound(), "Powered, it hears the star coming down 12 blocks off");
                h.assertTrue(level.getBestNeighborSignal(at.east()) == 15, "and gives a full redstone signal while it falls");
                h.assertTrue(CoronaCellItem.charge(radar.cell()) == CoronaCellItem.MAX - MachinePower.RADAR.corona(),
                        "Its first sweep pays a Corona: " + CoronaCellItem.charge(radar.cell()));
                h.succeed();
            } finally { Meteors.cancel(m); }
        });
    }

    /**
     * A radar whose chunk unloads and loads again mid-sweep remembers its night: the star it already called out stays
     * called out (no second alarm), it keeps signalling, and the ten minutes of sweeping it paid a Corona for aren't paid
     * for again.
     */
    @GameTest(template = "rewind_empty", batch = "helix.radar.reload", timeoutTicks = 80)
    public static void aReloadedRadarNeitherPaysAgainNorCallsTheSameStarTwice(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = floor(h);
        level.setBlockAndUpdate(at, HelixMachines.METEOR_RADAR.get().defaultBlockState());
        var radar = (MeteorRadar.Entity) level.getBlockEntity(at);
        radar.stock();
        Meteor m = Meteors.drop(level, Vec3.atBottomCenterOf(at).add(12, 0, 0));
        MeteorRadar.Entity[] again = {null};
        h.runAfterDelay(25, () -> {
            try {
                h.assertTrue(radar.heard(m) && radar.inbound(), "It has called the star out");
                h.assertTrue(CoronaCellItem.charge(radar.cell()) == CoronaCellItem.MAX - MachinePower.RADAR.corona(),
                        "and paid one Corona for its sweep: " + CoronaCellItem.charge(radar.cell()));
                // The chunk unloads and loads again: a new block entity from what the old one saved.
                var tag = radar.saveWithoutMetadata(level.registryAccess());
                again[0] = new MeteorRadar.Entity(at, level.getBlockState(at));
                again[0].loadWithComponents(tag, level.registryAccess());
                level.setBlockEntity(again[0]);
                h.assertTrue(level.getBlockEntity(at) == again[0], "The reloaded radar stands in its place");
                h.assertTrue(again[0].heard(m) && again[0].inbound(), "Reloaded, it remembers the star it called out and still signals");
            } catch (RuntimeException | AssertionError e) { Meteors.cancel(m); throw e; }
        });
        h.runAfterDelay(35, () -> {
            try {
                h.assertTrue(Meteors.get(m.id()) != null && level.getBlockState(at).getValue(CellMachine.ACTIVE),
                        "(the star is still falling, and the reloaded radar sweeps on)");
                h.assertTrue(CoronaCellItem.charge(again[0].cell()) == CoronaCellItem.MAX - MachinePower.RADAR.corona(),
                        "It pays no fresh Corona for the sweep it already paid for: " + CoronaCellItem.charge(again[0].cell()));
                h.succeed();
            } finally { Meteors.cancel(m); }
        });
    }

    /** Another world has the same coordinates: a Fallfinder in the new world never hears the old one's stars. It has its own to look for, so it does sweep. */
    @GameTest(template = "rewind_empty", batch = "helix.radar.worlds", timeoutTicks = 40)
    public static void aRadarHearsOnlyItsOwnWorldsSky(GameTestHelper h) {
        var level = h.getLevel();
        var other = com.jayptucker.heroesevolved.newworld.NewWorld.world(level.getServer());
        BlockPos at = floor(h);
        Meteor m = Meteors.drop(level, Vec3.atBottomCenterOf(at).add(12, 0, 0));
        try {
            var state = HelixMachines.METEOR_RADAR.get().defaultBlockState();
            var here = new MeteorRadar.Entity(at, state);
            var there = new MeteorRadar.Entity(at, state);
            here.stock();
            there.stock();
            here.setLevel(level);
            there.setLevel(other);
            h.assertTrue(here.work(level, at) && CoronaCellItem.charge(here.cell()) < CoronaCellItem.MAX, "Under the star, it sweeps");
            h.assertTrue(there.work(other, at) && !there.heard(m) && !there.inbound(), "In the new world, at the same place, it sweeps for what fell there and hears no star");
        } finally { Meteors.cancel(m); }
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "helix.deflector", timeoutTicks = 60)
    public static void theDeflectorBurstsAFallingStarHighUpAndPaysForTheShot(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = floor(h);
        level.setBlockAndUpdate(at, HelixMachines.METEOR_DEFLECTOR.get().defaultBlockState());
        var deflector = (MeteorDeflector.Entity) level.getBlockEntity(at);
        deflector.stock();
        Meteor m = Meteors.drop(level, Vec3.atBottomCenterOf(at).add(6, 0, 0));
        // Bring it into reach while still high enough to burn up.
        Vec3 lens = Vec3.atCenterOf(at);
        for (float f = 0; f < 0.95F; f += 0.01F) {
            Meteors.fallen(m, f);
            if (m.sky().distanceTo(lens) <= MeteorDeflector.REACH - 6 && m.height() >= MeteorGeometry.BURN_UP + 10) break;
        }
        h.assertTrue(m.sky().distanceTo(lens) <= MeteorDeflector.REACH, "The star is in reach: " + m.sky().distanceTo(lens));
        int id = m.id();
        h.runAfterDelay(12, () -> {
            try {
                h.assertTrue(Meteors.get(id) == null, "The deflector burst the star in the sky");
                h.assertTrue(deflector.shots() == 1 && CoronaCellItem.charge(deflector.cell()) == CoronaCellItem.MAX - MeteorDeflector.STAR_CORONA
                                && deflector.energy().getEnergyStored() == MachinePower.DEFLECTOR.capacity() - MeteorDeflector.STAR_RF,
                        "One shot, paid in Corona and RF: " + deflector.shots() + ", " + CoronaCellItem.charge(deflector.cell()));
                h.assertTrue(deflector.left() == MachinePower.DEFLECTOR.capacity() / MeteorDeflector.STAR_RF - 1, "And its screen counts one fewer left: " + deflector.left());
                h.succeed();
            } finally { Meteors.cancel(m); }
        });
    }

    @GameTest(template = "rewind_empty", batch = "helix.scanner")
    public static void theTraceScannerTellsWhatAndWhereButNeverWhose(GameTestHelper h) {
        var level = h.getLevel();
        BlockPos at = floor(h);
        Traces.leave(level, Traces.Kind.SCORCH, at.east(10), UUID.randomUUID(), "The Maker", true, 40, Traces.STRONG_LIFE, false);
        String heard = TraceScannerItem.sweep(level, at).getString();
        h.assertTrue(heard.contains("fire") && heard.contains("10 blocks") && heard.contains("east") && !heard.contains("Maker"),
                "The scanner hears the scorch, how far and which way, but not whose: " + heard);
        Traces.clear(level, at, 32);
        h.succeed();
    }

    @GameTest(template = "rewind_empty", batch = "helix.glasses")
    public static void eclipseGlassesKnowWhereTheSunIs(GameTestHelper h) {
        var level = h.getLevel();
        long time = level.getDayTime();
        try {
            level.setDayTime(6000);
            h.assertTrue(EclipseGlasses.atSun(level, new Vec3(0, 1, 0)), "At noon the Sun is straight up");
            h.assertTrue(!EclipseGlasses.atSun(level, new Vec3(1, 0.1, 0)), "Looking along the ground is not looking at it");
            level.setDayTime(18000);
            h.assertTrue(!EclipseGlasses.atSun(level, new Vec3(0, 1, 0)), "At midnight there is no Sun to stare at");
            h.succeed();
        } finally { level.setDayTime(time); }
    }
}

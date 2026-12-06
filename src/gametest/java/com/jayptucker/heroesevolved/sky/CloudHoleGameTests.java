package com.jayptucker.heroesevolved.sky;

import com.jayptucker.heroesevolved.admin.AdminEvents;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.CloudHolePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.UUID;

/**
 * Holes in the clouds (sky/CloudHoles): which cues tear the sky and which don't, what each hole is (a shot carried on
 * up, a column for a blast or a storm, a ring for a nuke), the throttle on re-sent cues, no sky in the Nether, and the
 * admin console's starts and clear. What the clients draw is photographed by tools/cloud-holes-preview.init.gradle.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class CloudHoleGameTests {
    private static Vec3 at(GameTestHelper helper) {
        return Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(5, 2, 5)));
    }

    /** The holes torn since {@code before} was taken. */
    private static List<CloudHolePayload> since(List<CloudHolePayload> before) {
        List<CloudHolePayload> now = CloudHoles.recent();
        int i = before.isEmpty() ? 0 : now.lastIndexOf(before.get(before.size() - 1)) + 1;
        return now.subList(Math.max(0, i), now.size());
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "sky.shot")
    public static void aShotAtTheSkyTearsTheCloudsButALevelOneDoesNot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 o = at(helper);
        var before = CloudHoles.recent();
        AbilityEffects.send(level, Kind.FIRE_BOLT, o, o.add(10, 1, 0), 1);
        helper.assertTrue(since(before).isEmpty(), "A fire bolt thrown level should leave the clouds alone");
        AbilityEffects.send(level, Kind.FIRE_BOLT, o, o.add(2, 12, 0), 1);
        var torn = since(before);
        helper.assertTrue(torn.size() == 1, "A fire bolt thrown at the sky should tear one hole, tore " + torn.size());
        CloudHolePayload hole = torn.get(0);
        helper.assertTrue(hole.style() == CloudHolePayload.Style.CLEAR.ordinal(), "A shot's hole should be a plain one");
        helper.assertTrue(hole.b().y > o.y + CloudHoles.SHOT_CARRY, "A shot should carry on up through the clouds, ended at " + hole.b().y);
        helper.assertTrue(hole.r1() > hole.r0() && hole.life() == CloudHoles.SHOT_LIFE, "A shot's hole should widen and last a minute");
        // The same beam re-sent a tick later is the same shot.
        var again = CloudHoles.recent();
        AbilityEffects.send(level, Kind.FIRE_BOLT, o, o.add(2, 12, 0), 1);
        helper.assertTrue(since(again).isEmpty(), "A re-sent beam should not tear the sky again at once");
        // A cue that is no shot (a healing glow) never tears it, however it points.
        AbilityEffects.send(level, Kind.REGENERATION, o.add(30, 0, 30), o.add(30, 20, 30), 1);
        helper.assertTrue(since(again).isEmpty(), "A healing glow should leave the clouds alone");
        helper.succeed();
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "sky.piece")
    public static void aLightningStrikeFromTheSkyTearsTheCloudsAboveIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 o = at(helper).add(0, 0, 40);
        var before = CloudHoles.recent();
        SetPiecePayload.send(level, Piece.ELECTRO_STRIKE, o, o.add(0, 30, 0), 1, null);
        var torn = since(before);
        helper.assertTrue(torn.size() == 1, "A strike from the sky should tear one hole, tore " + torn.size());
        helper.assertTrue(Math.abs(torn.get(0).a().x - o.x) < 1e-6 && Math.abs(torn.get(0).b().x - o.x) < 1e-6,
                "The strike's hole should stand straight over it");
        helper.succeed();
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "sky.nuke")
    public static void aNuclearBlastShovesTheCloudsIntoARing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 o = at(helper);
        var before = CloudHoles.recent();
        AbilityEffects.send(level, Kind.NUCLEAR_SHOCKWAVE, o, o.add(0, 1, 0), 30);
        var torn = since(before);
        helper.assertTrue(torn.size() == 1, "A nuclear blast should tear one hole, tore " + torn.size());
        CloudHolePayload hole = torn.get(0);
        helper.assertTrue(hole.style() == CloudHolePayload.Style.RING.ordinal(), "A nuclear blast should shove the cloud into a ring");
        helper.assertTrue(hole.a().x == o.x && hole.b().x == o.x && hole.a().z == o.z && hole.b().z == o.z,
                "A blast's hole should be a column straight over it");
        helper.assertTrue(hole.a().y < o.y && hole.b().y > 1000, "A blast's column should run through the whole sky");
        helper.assertTrue(Math.abs(hole.r1() - 75) < 1e-3 && hole.life() == CloudHoles.NUKE_LIFE,
                "A 30-block blast should tear 75 blocks wide and last three minutes, was " + hole.r1() + " for " + hole.life());
        helper.succeed();
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "sky.boom")
    public static void aSonicBoomBlowsARingedHoleWhereItBreaks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 o = at(helper).add(0, 40, 0);
        var before = CloudHoles.recent();
        // Flight's sound barrier goes out as its set piece, from where it broke toward where the flyer is heading.
        SetPiecePayload.send(level, Piece.FLIGHT_BARRIER, o, o.add(1, 0, 0), 3, null);
        var torn = since(before);
        helper.assertTrue(torn.size() == 1, "A sonic boom should tear one hole, tore " + torn.size());
        CloudHolePayload hole = torn.get(0);
        helper.assertTrue(hole.style() == CloudHolePayload.Style.RING.ordinal(), "A boom should throw its cloud out into a ring");
        helper.assertTrue(hole.a().distanceTo(hole.b()) < 16 && hole.a().add(hole.b()).scale(.5).distanceTo(o) < 1e-6,
                "A boom's hole should be a short one round where it broke, not a column");
        helper.assertTrue(hole.b().subtract(hole.a()).normalize().dot(new Vec3(1, 0, 0)) > .99,
                "A boom's hole should lie along the flyer's heading");
        helper.assertTrue(hole.r1() > hole.r0() && hole.life() == CloudHoles.BURST_LIFE,
                "A boom's hole should widen and last 45 s, was " + hole.r0() + " to " + hole.r1() + " for " + hole.life());
        helper.succeed();
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "sky.storm")
    public static void aTornadoClearsAnEyeThatFollowsIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 o = at(helper);
        var before = CloudHoles.recent();
        CloudHoles.storm(level, 900_001, o, 8);
        CloudHoles.storm(level, 900_001, o.add(3, 0, 0), 8);
        helper.assertTrue(since(before).size() == 1, "A tornado re-sent every tick should clear its eye once every few seconds");
        CloudHoles.storm(level, 900_002, o, 8);
        helper.assertTrue(since(before).size() == 2, "A second tornado should clear its own eye");
        helper.succeed();
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "sky.nether")
    public static void theNetherHasNoSkyToTear(GameTestHelper helper) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        if (nether == null) { helper.succeed(); return; }
        var before = CloudHoles.recent();
        CloudHoles.blast(nether, new Vec3(0, 64, 0), 40, true);
        helper.assertTrue(since(before).isEmpty(), "A blast in the Nether should tear nothing");
        helper.assertFalse(CloudHoles.hasSky(nether), "The Nether has a ceiling, not a sky");
        helper.assertTrue(CloudHoles.hasSky(helper.getLevel()), "The Overworld has a sky");
        helper.succeed();
    }

    @GameTest(template = "rewind_empty", timeoutTicks = 20, batch = "sky.admin")
    public static void theAdminConsoleTearsEachKindAndClears(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer p = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "sky-admin"));
        p.setPos(at(helper).add(0, 0, -40));
        var entry = AdminEvents.describe(level.getServer(), p).stream().filter(e -> e.id().equals("clouds")).findFirst().orElse(null);
        helper.assertTrue(entry != null && entry.starts().size() == CloudHoleCommands.STARTS.length, "The console should list Holes in the clouds");
        var before = CloudHoles.recent();
        for (int variant = 0; variant < CloudHoleCommands.STARTS.length; variant++) {
            String said = AdminEvents.start(level.getServer(), p, "clouds", variant);
            helper.assertTrue(said.startsWith("Tore"), "Start " + variant + " said: " + said);
        }
        var torn = since(before);
        helper.assertTrue(torn.size() == 4, "Each start should tear one hole, tore " + torn.size());
        helper.assertTrue(torn.get(2).style() == CloudHolePayload.Style.RING.ordinal(), "Shockwave ring should be a ring");
        String cleared = AdminEvents.cancel(level.getServer(), p, "clouds");
        helper.assertTrue(cleared.startsWith("Filled every hole"), "Clear said: " + cleared);
        helper.succeed();
    }
}

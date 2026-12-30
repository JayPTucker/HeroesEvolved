package com.jayptucker.heroesevolved.motion;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.entity.CarryAnchorEntity;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.mojang.authlib.GameProfile;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.UUID;

/**
 * The server's half of body motion: where the hands are, and how long a gesture has been playing. What the client draws
 * is checked in {@code uitest/MotionPreview}. A test that sets {@link Gestures#trial} has a batch to itself, because the
 * trial is the same for every player.
 */
@GameTestHolder("heroesevolved")
@PrefixGameTestTemplate(false)
public final class MotionGameTests {
    private static FakePlayer player(GameTestHelper helper, float yaw) {
        FakePlayer player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "motion"));
        Vec3 at = helper.absoluteVec(new Vec3(1.5, 2, 1.5));
        player.moveTo(at.x, at.y, at.z, yaw, 0);
        player.yBodyRot = player.yBodyRotO = yaw;
        player.setOnGround(true);
        return player;
    }

    private static void near(GameTestHelper helper, Vec3 actual, Vec3 expected, String what) {
        helper.assertTrue(actual.distanceTo(expected) < 1e-4, what + ": " + actual + ", not " + expected);
    }

    /** What every power worked out for itself before there was one place for it. */
    @GameTest(template = "rewind_empty", batch = "motion.upright")
    public static void anUprightBodysShouldersAreWhereTheyAlwaysWere(GameTestHelper helper) {
        for (float yaw : new float[]{0, 37, 90, 180, -135})
            for (HumanoidArm arm : HumanoidArm.values())
                for (boolean crouching : new boolean[]{false, true}) {
                    FakePlayer player = player(helper, yaw);
                    player.setMainArm(arm);
                    player.setPose(crouching ? Pose.CROUCHING : Pose.STANDING);
                    for (boolean main : new boolean[]{true, false}) {
                        double side = (player.getMainArm() == HumanoidArm.LEFT) == main ? 1 : -1, turn = Math.toRadians(yaw);
                        Vec3 old = player.position().add(Math.cos(turn) * side * .3125, crouching ? 1.17 : 1.375,
                                Math.sin(turn) * side * .3125);
                        near(helper, BodyAnchors.mainShoulder(player, 1, main), old,
                                arm + " main " + main + " crouching " + crouching + " at " + yaw);
                    }
                }
        helper.succeed();
    }

    /** The shoulder is ten pixels above the waist and five to the side: where it goes follows from that alone. */
    @GameTest(template = "rewind_empty", batch = "motion.bent")
    public static void aBentBodyTakesItsShouldersWithIt(GameTestHelper helper) {
        double angle = Math.toRadians(30), pixel = .9375 / 16;
        try {
            for (float yaw : new float[]{0, 37, -135}) for (HumanoidArm arm : HumanoidArm.values()) {
                FakePlayer player = player(helper, yaw);
                player.setMainArm(arm);
                double turn = Math.toRadians(yaw), side = arm == HumanoidArm.RIGHT ? 1 : -1;
                Vec3 ahead = new Vec3(-Math.sin(turn), 0, Math.cos(turn));
                Vec3 toMain = new Vec3(-Math.cos(turn), 0, -Math.sin(turn)).scale(side);
                Vec3 up = new Vec3(0, 1, 0);
                Vec3 main = BodyAnchors.mainShoulder(player, 1, true), off = BodyAnchors.mainShoulder(player, 1, false);
                ArmPosePayload.show(player, ArmPose.EARTH_STRIKE, 20);

                Gestures.trial((pose, age) -> BodyPose.torso(30, 0, 0));
                Vec3 folded = ahead.scale(10 * Math.sin(angle)).subtract(up.scale(10 - 10 * Math.cos(angle))).scale(pixel);
                near(helper, BodyAnchors.mainShoulder(player, 1, true), main.add(folded), "Folded, the main shoulder");
                near(helper, BodyAnchors.mainShoulder(player, 1, false), off.add(folded), "Folded, the other shoulder");

                Gestures.trial((pose, age) -> BodyPose.torso(0, 30, 0));
                Vec3 turned = ahead.scale(5 * Math.sin(angle)).subtract(toMain.scale(5 - 5 * Math.cos(angle))).scale(pixel);
                near(helper, BodyAnchors.mainShoulder(player, 1, true), main.add(turned), "Turned, the main shoulder comes forward");
                near(helper, BodyAnchors.mainShoulder(player, 1, false), off.subtract(turned), "And the other goes back");

                Gestures.trial((pose, age) -> BodyPose.torso(0, 0, 30));
                Vec3 tipped = BodyAnchors.mainShoulder(player, 1, true).subtract(main);
                near(helper, tipped, toMain.scale(10 * Math.sin(angle) - 5 + 5 * Math.cos(angle))
                        .subtract(up.scale(5 * Math.sin(angle) + 10 - 10 * Math.cos(angle))).scale(pixel), "Tipped toward the main side, it drops");

                Gestures.trial((pose, age) -> BodyPose.NONE.hips(3, 2).lift(4));
                Vec3 shifted = toMain.scale(3).add(ahead.scale(2)).add(up.scale(4)).scale(pixel);
                near(helper, BodyAnchors.mainShoulder(player, 1, true), main.add(shifted), "The hips take it with them");
                player.setOnGround(false);
                near(helper, BodyAnchors.mainShoulder(player, 1, true), main, "Off the ground the legs are the fall's, so the hips stay put");
                Gestures.trial((pose, age) -> BodyPose.torso(30, 0, 0).hips(3, 2));
                near(helper, BodyAnchors.mainShoulder(player, 1, true), main.add(folded), "But the body still folds");

                ArmPosePayload.clear(player);
                near(helper, BodyAnchors.mainShoulder(player, 1, true), main, "With no gesture, nothing is bent");
            }
            helper.succeed();
        } finally {
            Gestures.trial(null);
        }
    }

    /**
     * The neck is twelve pixels above the waist, in the middle: a fold carries it forward and down, a turn leaves it
     * where it is, and Sonic's cry leaves the mouth it carries.
     */
    @GameTest(template = "rewind_empty", batch = "motion.neck")
    public static void aBentBodyTakesItsNeckAndVoiceWithIt(GameTestHelper helper) {
        double angle = Math.toRadians(30), pixel = .9375 / 16;
        try {
            for (float yaw : new float[]{0, 37, -135}) {
                FakePlayer player = player(helper, yaw);
                double turn = Math.toRadians(yaw);
                Vec3 ahead = new Vec3(-Math.sin(turn), 0, Math.cos(turn)), up = new Vec3(0, 1, 0);
                Vec3 mouth = com.jayptucker.heroesevolved.sonic.SonicGeometry.mouth(player, 1);
                near(helper, BodyAnchors.neck(player, 1), Vec3.ZERO, "With no gesture the neck hasn't moved");
                ArmPosePayload.show(player, ArmPose.SONIC_CRY, 20);

                Gestures.trial((pose, age) -> BodyPose.torso(30, 0, 0));
                Vec3 folded = ahead.scale(12 * Math.sin(angle)).subtract(up.scale(12 - 12 * Math.cos(angle))).scale(pixel);
                near(helper, BodyAnchors.neck(player, 1), folded, "Folded, the neck comes forward and down");
                near(helper, com.jayptucker.heroesevolved.sonic.SonicGeometry.mouth(player, 1), mouth.add(folded), "And the voice with it");

                Gestures.trial((pose, age) -> BodyPose.torso(0, 30, 0));
                near(helper, BodyAnchors.neck(player, 1), Vec3.ZERO, "Turned about the spine, the neck stays put");
                ArmPosePayload.clear(player);
            }
            helper.succeed();
        } finally {
            Gestures.trial(null);
        }
    }

    /** While a carry poses somebody's arms, their gesture is ignored, so it must not bend them either. */
    @GameTest(template = "rewind_empty", batch = "motion.carry")
    public static void aCarrierNeverBends(GameTestHelper helper) {
        FakePlayer player = player(helper, 37);
        var cow = helper.spawn(EntityType.COW, new Vec3(1.5, 2, 1.5));
        CarryAnchorEntity anchor = new CarryAnchorEntity(ModEntities.CARRY_ANCHOR.get(), helper.getLevel());
        try {
            Gestures.trial((pose, age) -> BodyPose.torso(40, 20, 10));
            Vec3 upright = BodyAnchors.mainShoulder(player, 1, true);
            ArmPosePayload.show(player, ArmPose.EARTH_STRIKE, 20);
            helper.assertTrue(BodyAnchors.mainShoulder(player, 1, true).distanceTo(upright) > .1, "Carrying nobody, the gesture bends them");
            helper.assertTrue(anchor.startRiding(player, true) && cow.startRiding(anchor, true), "The cow is carried");
            near(helper, BodyAnchors.mainShoulder(player, 1, true), upright, "Carrying somebody, they stay upright");
            cow.stopRiding();
            helper.assertTrue(BodyAnchors.mainShoulder(player, 1, true).distanceTo(upright) > .1, "Once the cow is down, it bends them again");
            helper.succeed();
        } finally {
            Gestures.trial(null);
            cow.discard();
            anchor.discard();
        }
    }

    /** There are no knees: the hips come down just far enough for the longer leg, and neither foot goes underground. */
    @GameTest(template = "rewind_empty", batch = "motion.feet")
    public static void aStanceNeitherFloatsNorSinks(GameTestHelper helper) {
        for (float main : new float[]{1, -1})
            for (int out = 0; out <= 6; out += 2) for (int ahead = -6; ahead <= 6; ahead += 3)
                for (int side = -2; side <= 2; side += 2) for (int forward = -2; forward <= 2; forward += 2) {
                    BodyPose pose = BodyPose.torso(20, 10, 5).hips(side, forward).stand(out, ahead, out, -ahead);
                    Vector3f moved = BodyRig.moved(pose, main);
                    float lowest = 0;
                    for (boolean mainFoot : new boolean[]{true, false}) {
                        float rest = mainFoot ? -1.9F * main : 1.9F * main;
                        Vector3f foot = BodyRig.leg(pose, main, mainFoot).transform(new Vector3f(0, 12, 0))
                                .add(rest + moved.x, 12 + moved.y, moved.z);
                        helper.assertTrue(foot.y < 24.001F, "A foot sank to " + foot.y + " in " + pose);
                        lowest = Math.max(lowest, foot.y);
                        // The foot nearer the hips lifts off along its own line, so only the one on the ground is exact.
                        if (foot.y < 23.999F) continue;
                        float x = rest + (mainFoot ? -main * out : main * out), z = mainFoot ? -ahead : ahead;
                        helper.assertTrue(Math.abs(foot.x - x) < .001F && Math.abs(foot.z - z) < .001F,
                                "The foot stands at " + foot.x + ", " + foot.z + ", not " + x + ", " + z + " in " + pose);
                    }
                    helper.assertTrue(lowest > 23.999F, "Both feet float: the lower one is at " + lowest + " in " + pose);
                }
        helper.succeed();
    }

    /** JOML's own conversion gets this wrong, so ours is checked over every kind of turn, the poles included. */
    @GameTest(template = "rewind_empty", batch = "motion.angles")
    public static void aTurnBecomesTheRightAngles(GameTestHelper helper) {
        RandomSource random = RandomSource.create(5);
        for (int i = 0; i < 2000; i++) {
            float y = i % 10 == 0 ? (float) (Math.PI / 2) * (i % 20 == 0 ? 1 : -1) : (random.nextFloat() * 2 - 1) * 3.1F;
            Quaternionf turn = new Quaternionf().rotationZYX((random.nextFloat() * 2 - 1) * 3.1F, y, (random.nextFloat() * 2 - 1) * 3.1F);
            Vector3f angles = BodyRig.angles(turn);
            Quaternionf again = new Quaternionf().rotationZYX(angles.z, angles.y, angles.x);
            for (Vector3f axis : new Vector3f[]{new Vector3f(1, 0, 0), new Vector3f(0, 1, 0), new Vector3f(0, 0, 1)}) {
                float off = turn.transform(new Vector3f(axis)).distance(again.transform(new Vector3f(axis)));
                helper.assertTrue(off < .02F, "Angles " + angles + " are " + off + " off " + turn);
            }
        }
        helper.succeed();
    }

    /** A held gesture is sent again while it lasts; starting over each time would jerk the hands back. */
    @GameTest(template = "rewind_empty", timeoutTicks = 60, batch = "motion.age")
    public static void onlyAHeldGestureKeepsItsAge(GameTestHelper helper) {
        FakePlayer holding = player(helper, 0), striking = player(helper, 0);
        ArmPosePayload.show(holding, ArmPose.EARTH_STANCE, 10);
        ArmPosePayload.show(striking, ArmPose.EARTH_STRIKE, 10);
        helper.runAfterDelay(6, () -> {
            ArmPosePayload.show(holding, ArmPose.EARTH_STANCE, 10);
            ArmPosePayload.show(striking, ArmPose.EARTH_STRIKE, 10);
            ArmPosePayload.Playing held = ArmPosePayload.gesture(holding), struck = ArmPosePayload.gesture(striking);
            helper.assertTrue(held != null && held.age() >= 5, "The held gesture carries on: " + held);
            helper.assertTrue(struck != null && struck.age() == 0, "A second strike starts over: " + struck);
        });
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(ArmPosePayload.gesture(holding) == null, "Let go, it ends");
            ArmPosePayload.show(holding, ArmPose.EARTH_STANCE, 10);
            ArmPosePayload.Playing again = ArmPosePayload.gesture(holding);
            helper.assertTrue(again != null && again.age() == 0, "Held again later, it starts over: " + again);
            helper.succeed();
        });
    }

    @GameTest(template = "rewind_empty", batch = "motion.end")
    public static void endingAGestureNeverEndsANewerOne(GameTestHelper helper) {
        FakePlayer player = player(helper, 0);
        ArmPosePayload.show(player, ArmPose.EARTH_STANCE, 20);
        ArmPosePayload.show(player, ArmPose.EARTH_STRIKE, 20);
        ArmPosePayload.clearIf(player, ArmPose.EARTH_STANCE);
        helper.assertTrue(ArmPosePayload.playing(player) == ArmPose.EARTH_STRIKE, "The newer gesture plays on: " + ArmPosePayload.playing(player));
        ArmPosePayload.clearIf(player, ArmPose.EARTH_STRIKE);
        helper.assertTrue(ArmPosePayload.playing(player) == null, "Its own is ended: " + ArmPosePayload.playing(player));
        helper.succeed();
    }

    /** Only abilities move the body: with no gesture there is nothing to bend, whatever bodies gestures are given. */
    @GameTest(template = "rewind_empty", batch = "motion.none")
    public static void withoutAGestureNothingBends(GameTestHelper helper) {
        try {
            Gestures.trial((pose, age) -> BodyPose.torso(40, 40, 40));
            helper.assertTrue(Gestures.body(null, 5).none(), "No gesture has no body");
            FakePlayer player = player(helper, 37);
            double turn = Math.toRadians(37);
            near(helper, BodyAnchors.shoulder(player, 1, true),
                    player.position().add(-Math.cos(turn) * .3125, 1.375, -Math.sin(turn) * .3125), "The shoulder of a player doing nothing");
            helper.succeed();
        } finally {
            Gestures.trial(null);
        }
    }
}

package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.electro.ElectroMotion;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.quake.QuakeMotion;
import com.jayptucker.heroesevolved.regeneration.RegenMotion;
import com.jayptucker.heroesevolved.telekinesis.KineticMotion;
import com.jayptucker.heroesevolved.cryo.CryoMotion;
import com.jayptucker.heroesevolved.mimicry.MimicMotion;
import com.jayptucker.heroesevolved.vibe.VibeMotion;
import com.jayptucker.heroesevolved.telepathy.TeleMotion;
import com.jayptucker.heroesevolved.time.TimeMotion;
import com.jayptucker.heroesevolved.sonic.SonicMotion;
import com.jayptucker.heroesevolved.speed.SpeedMotion;
import com.jayptucker.heroesevolved.flight.FlightMotion;
import com.jayptucker.heroesevolved.pyro.PyroMotion;
import com.jayptucker.heroesevolved.shapeshift.ShapeMotion;
import com.jayptucker.heroesevolved.assembly.AssemblyMotion;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;

/** Camera-space shoulder anchors. Each arm remains on its own side of the crosshair. */
public final class FirstPersonArmGeometry {
    private FirstPersonArmGeometry() {}

    public static void pose(PoseStack stack, HumanoidArm arm, ArmPose pose, float time) {
        pose(stack, arm, pose, time, time);
    }

    public static void pose(PoseStack stack, HumanoidArm arm, ArmPose pose, float time, float poseAge) {
        float side = arm == HumanoidArm.RIGHT ? 1 : -1;
        // Regeneration's hook throws the shared hook's arms; only her body is her own.
        if (pose == ArmPose.REGEN_HOOK) pose = ArmPose.STYLE_HOOK;
        // Telekinesis's sidestep throws the shared arms; only the body is hers.
        if (pose == ArmPose.KINETIC_SIDESTEP) pose = ArmPose.STYLE_SIDESTEP;
        // Cryokinesis's jab and cross throw the shared arms; only the body is hers.
        if (pose == ArmPose.CRYO_JAB) pose = ArmPose.STYLE_JAB;
        if (pose == ArmPose.CRYO_CROSS) pose = ArmPose.STYLE_CROSS;
        // Invisibility's jab, cross and sidestep throw the shared arms; only the body is theirs.
        if (pose == ArmPose.FORCE_JAB) pose = ArmPose.STYLE_JAB;
        if (pose == ArmPose.FORCE_CROSS) pose = ArmPose.STYLE_CROSS;
        if (pose == ArmPose.FORCE_SIDESTEP) pose = ArmPose.STYLE_SIDESTEP;
        if (pose == ArmPose.FORCE_FLIP) pose = ArmPose.FIRE_FLIP;
        // Vibe's kick and sidestep throw the shared arms; only the body is theirs.
        if (pose == ArmPose.VIBE_KICK) pose = ArmPose.FIRE_KICK;
        // Lodestone's blows and the crescent kick, the same.
        if (pose == ArmPose.AURORA_JAB) pose = ArmPose.STYLE_JAB;
        if (pose == ArmPose.AURORA_CROSS) pose = ArmPose.STYLE_CROSS;
        if (pose == ArmPose.AURORA_KICK || pose == ArmPose.SUN_CRESCENT) pose = ArmPose.FIRE_KICK;
        if (pose == ArmPose.AURORA_SWEEP) pose = ArmPose.FIRE_SWEEP_KICK;
        if (pose == ArmPose.AURORA_BACKFLIP) pose = ArmPose.FIRE_FLIP;
        if (pose == ArmPose.EARTH_CROSS) pose = ArmPose.STYLE_CROSS;
        if (pose == ArmPose.VIBE_SIDESTEP) pose = ArmPose.STYLE_SIDESTEP;
        if (pose == ArmPose.PORTAL_CHANNEL) {
            float reach = net.minecraft.util.Mth.clamp(poseAge / 10, 0, 1);
            stack.translate(side * (.42 - .1 * reach), -.31, -.32);
            stack.mulPose(Axis.XP.rotationDegrees(-94 + 2 * Mth.sin(time * .12F)));
            stack.mulPose(Axis.YP.rotationDegrees(side * 6));
            stack.mulPose(Axis.ZP.rotationDegrees(side * -8));
            return;
        }
        if (ConjurePoses.owns(pose)) {
            ConjurePoses.first(stack, arm, side, pose, time, poseAge);
            return;
        }
        if (AmpPoses.owns(pose)) {
            AmpPoses.first(stack, arm, side, pose, time, poseAge);
            return;
        }
        if (AuroraPoses.owns(pose)) {
            AuroraPoses.first(stack, arm, side, pose, time, poseAge);
            return;
        }
        if (SunbornPoses.owns(pose)) {
            SunbornPoses.first(stack, arm, side, pose, time, poseAge);
            return;
        }
        if (WorldwalkingPoses.owns(pose)) {
            WorldwalkingPoses.first(stack, arm, side, pose, time, poseAge);
            return;
        }
        if (RedshiftPoses.owns(pose)) {
            RedshiftPoses.first(stack, arm, side, pose, time, poseAge);
            return;
        }
        if (RebornPoses.owns(pose)) {
            RebornPoses.first(stack, arm, side, pose, time, poseAge);
            return;
        }
        if (TrueBluePoses.owns(pose)) {
            TrueBluePoses.first(stack, arm, side, pose, time, poseAge);
            return;
        }
        if (HeavyweightPoses.owns(pose)) {
            HeavyweightPoses.first(stack, arm, side, pose, time, poseAge);
            return;
        }
        if (ShadePoses.owns(pose)) {
            ShadePoses.first(stack, arm, side, pose, time, poseAge);
            return;
        }
        if (OvergrowthPoses.owns(pose)) {
            OvergrowthPoses.first(stack, arm, side, pose, time, poseAge);
            return;
        }
        if (MiragePoses.owns(pose)) {
            MiragePoses.first(stack, arm, side, pose, time, poseAge);
            return;
        }
        if (EntropyPoses.owns(pose)) {
            EntropyPoses.first(stack, arm, side, pose, time, poseAge);
            return;
        }
        if (DuplicationPoses.owns(pose)) {
            DuplicationPoses.first(stack, arm, side, pose, time, poseAge);
            return;
        }
        if (KineticPoses.owns(pose)) {
            KineticPoses.first(stack, arm, side, pose, time, poseAge);
            return;
        }
        if (RadiationPoses.owns(pose)) {
            RadiationPoses.first(stack, arm, side, pose, time, poseAge);
            return;
        }
        if (AbsorbPoses.owns(pose)) {
            AbsorbPoses.first(stack, arm, side, pose, time, poseAge);
            return;
        }
        // (Its film shows everyone from outside: UndonePoses.)
        if (CutPoses.owns(pose) || UndonePoses.owns(pose)) {
            CutPoses.first(stack, arm, side, pose, time, poseAge);
            return;
        }
        if (switch (pose) {
            case VIBE_PALM, VIBE_OPEN, VIBE_READ, VIBE_GUARD, VIBE_LOCK, VIBE_LANCE, VIBE_CROSS, VIBE_STEP, VIBE_CHANNEL, VIBE_HOP, VIBE_RIFT, VIBE_AWAKEN,
                    VIBE_BLAST, VIBE_REVERB, VIBE_STREAM, VIBE_PUNCH, VIBE_RETURN, VIBE_MARK -> true;
            default -> false;
        }) {
            vibe(stack, arm, side, pose, poseAge);
            return;
        }
        if (switch (pose) {
            case TIME_HALT, TIME_SNAP, TIME_PLANT, TIME_RECALL, TIME_WIND, TIME_FRAME, TIME_THROW, TIME_DRAW, TIME_TURN,
                    TIME_CRUSH, TIME_BLINK, TIME_STILL, TIME_SPLIT, TIME_KNEEL, TIME_KNELT, TIME_SLIP, TIME_EXECUTE -> true;
            default -> false;
        }) {
            time(stack, arm, side, pose, poseAge, time);
            return;
        }
        if (switch (pose) {
            case DENSITY_BRACE, DENSITY_BURST, DENSITY_PRESS, DENSITY_CLOSE, DENSITY_GRASP -> true;
            default -> false;
        }) {
            density(stack, arm, side, pose, poseAge, time);
            return;
        }
        if (switch (pose) {
            case ELECTRO_DRAW, ELECTRO_CAST, ELECTRO_STREAM, ELECTRO_CALL, ELECTRO_COIL, ELECTRO_RELEASE, ELECTRO_AWAKEN -> true;
            default -> false;
        }) {
            electro(stack, arm, side, pose, poseAge);
            return;
        }
        if (switch (pose) {
            case ELECTRO_RIDE, ELECTRO_CUP, ELECTRO_LANCE, ELECTRO_TOUCH, ELECTRO_OVERCHARGE, ELECTRO_GROUND, ELECTRO_POINT,
                    ELECTRO_HAUL, ELECTRO_REEL,
                    MATTER_FORM, MATTER_FLICK, MATTER_PLANT, MATTER_RAISE, MATTER_STRIDE, MATTER_CALL, MATTER_AWAKEN,
                    SPEED_GUARD, SPEED_SPLIT, SPEED_LUNGE, SPEED_THROW, SPEED_ESCORT, SPEED_STILL, SPEED_AWAKEN,
                    MIMIC_TOUCH, MIMIC_SHIFT, MIMIC_LASH, MIMIC_SURGE, MIMIC_CALM, MIMIC_ABSORB, MIMIC_SENSE,
                    MIMIC_OPEN, MIMIC_ALL, MIMIC_AWAKEN,
                    SONIC_CRY, SONIC_SCREAM, SONIC_PLUCK, SONIC_CLENCH, SONIC_WALL, SONIC_SHOVE, SONIC_VAULT, SONIC_DIVE,
                    SONIC_GATHER, SONIC_RELEASE, SONIC_CUP, SONIC_SNAP, SONIC_HOWL, SONIC_LISTEN, SONIC_HUM, SONIC_HUSH,
                    SONIC_CONDUCT, SONIC_SING, SONIC_AWAKEN,
                    QUAKE_PALM, QUAKE_PALM_OFF, QUAKE_TUNE, QUAKE_CLENCH, QUAKE_PUNCH_DOWN, QUAKE_PLUNGE, QUAKE_UPHEAVAL, QUAKE_BEAM,
                    QUAKE_FLY, QUAKE_RUMBLE, QUAKE_AFTERSHOCK, QUAKE_FEEL, QUAKE_FRACTURED, QUAKE_UPPERCUT, QUAKE_TRACE, QUAKE_SHELL,
                    QUAKE_BRACE, QUAKE_RELEASE, QUAKE_DASH, QUAKE_TOUCH, QUAKE_ROOT, QUAKE_RECOIL, QUAKE_AWAKEN,
                    REGEN_MEND, REGEN_OFFER, REGEN_STREAM, REGEN_BRACE, REGEN_LEAP, REGEN_LAND, REGEN_EMBRACE, REGEN_PAYBACK,
                    REGEN_INJECT, REGEN_FLING, REGEN_DRAW, REGEN_PUMP, REGEN_HARDEN, REGEN_RISE, REGEN_COMPRESS,
                    REGEN_DEFY, REGEN_HAYMAKER, REGEN_HEADBUTT, REGEN_TACKLE, REGEN_GUARD, REGEN_AWAKEN,
                    TELE_READ, TELE_SUGGEST, TELE_LINK, TELE_PUPPET, TELE_NIGHTMARE, TELE_COMMAND, TELE_LISTEN, TELE_WEAVE,
                    TELE_PERSUADE, TELE_MEMORY, TELE_HIVE, TELE_AWAKEN,
                    SHIFT_STUDY, SHIFT_SWEEP, SHIFT_TOUCH, SHIFT_LUNGE,
                    SHIFT_SHED, SHIFT_REFLECT, SHIFT_NIGHTMARE, SHIFT_GUARD, SHIFT_SLAM, SHIFT_AWAKEN -> true;
            default -> false;
        }) {
            skills(stack, arm, side, pose, time, poseAge);
            return;
        }
        if (switch (pose) {
            case FLIGHT_COIL, FLIGHT_BRACE, FLIGHT_ROLL, FLIGHT_CLAP, FLIGHT_CAST,
                    FLIGHT_LAND, FLIGHT_CALL, FLIGHT_LIFT, FLIGHT_UPPERCUT, FLIGHT_AWAKEN -> true;
            default -> false;
        }) {
            flight(stack, side, pose, poseAge);
            return;
        }
        if (switch (pose) {
            case CRYO_WEAVE, CRYO_SCULPT, CRYO_PRISON, CRYO_SHATTER, CRYO_WHITEOUT, CRYO_SURF,
                    CRYO_LANCE, CRYO_GUARD, CRYO_SNAP, CRYO_LOOM, CRYO_SHELTER, CRYO_STARS, CRYO_GROUND, CRYO_AWAKEN -> true;
            default -> false;
        }) {
            cryo(stack, side, pose, poseAge);
            return;
        }
        if (switch (pose) {
            case FORCE_SHIELD, FORCE_PUSH, FORCE_BUILD, FORCE_BUBBLE, FORCE_CRUSH, FORCE_NOVA, FORCE_GROUND, FORCE_AWAKEN -> true;
            default -> false;
        }) {
            force(stack, side, pose, poseAge);
            return;
        }
        if (pose == ArmPose.OPTICAL_SPLIT || pose == ArmPose.OPTICAL_VEIL || pose == ArmPose.OPTICAL_DISPERSE) {
            optical(stack, side, pose, poseAge);
            return;
        }
        if (switch (pose) {
            case FIRE_LASH, FIRE_FORGE, FIRE_RELEASE, FIRE_BREATH, FIRE_SHEPHERD,
                    FIRE_CAUTERIZE, FIRE_SUN, FIRE_SWEEP, FIRE_DIVE, FIRE_RISE, FIRE_AWAKEN -> true;
            default -> false;
        }) {
            fire(stack, side, pose, poseAge);
            return;
        }
        if (switch (pose) {
            case FIRE_JAB, FIRE_CROSS, FIRE_KICK, FIRE_SWEEP_KICK, FIRE_STEP, FIRE_FLIP, FIRE_PALM -> true;
            default -> false;
        }) {
            var player = net.minecraft.client.Minecraft.getInstance().player;
            firebend(stack, side, player == null || arm == player.getMainArm(), pose, poseAge);
            return;
        }
        if (switch (pose) {
            case ELECTRO_JAB, ELECTRO_CROSS, ELECTRO_CLAP, ELECTRO_SLAM, ELECTRO_STEP, ELECTRO_FLASH -> true;
            default -> false;
        }) {
            var player = net.minecraft.client.Minecraft.getInstance().player;
            lightningStyle(stack, side, player == null || arm == player.getMainArm(), pose, poseAge);
            return;
        }
        if (switch (pose) {
            case EARTH_STANCE, EARTH_LIFT, EARTH_STRIKE, EARTH_STOMP, EARTH_RAISE, EARTH_WALL, EARTH_SHOVE, EARTH_HEAVE,
                    EARTH_SLAM, EARTH_CLAW, EARTH_GAUNTLET, EARTH_SURF, EARTH_LISTEN, EARTH_CRUSH, EARTH_TENT, EARTH_SLIDE_LEFT,
                    EARTH_SLIDE_RIGHT, EARTH_AWAKEN -> true;
            default -> false;
        }) {
            var player = net.minecraft.client.Minecraft.getInstance().player;
            earth(stack, side, player == null || arm == player.getMainArm(), pose, poseAge, time);
            return;
        }
        if (switch (pose) {
            case WATER_WHIP, WATER_SNARE, WATER_HEAVE, WATER_OCTOPUS, WATER_BURST, WATER_SURF, WATER_LEAP, WATER_CALL,
                    WATER_LASH, WATER_BACKHAND, WATER_DAGGERS, WATER_WHEEL, WATER_FLOW, WATER_VAULT,
                    WATER_PUSH, WATER_RAISE, WATER_HEAL, WATER_AWAKEN -> true;
            default -> false;
        }) {
            var player = net.minecraft.client.Minecraft.getInstance().player;
            water(stack, side, player == null || arm == player.getMainArm(), pose, poseAge);
            return;
        }
        if (switch (pose) {
            case STYLE_JAB, STYLE_CROSS, SPEED_FLURRY, STYLE_HOOK, CRYO_UPPERCUT,
                    VIBE_GROUND, SPEED_SLIDE, STYLE_SIDESTEP, KINETIC_BACKSTEP, CRYO_SPIN, KINETIC_SWAT, KINETIC_SWAT_OFF, KINETIC_LIFT,
                    SPEED_SKID_BACK, SPEED_SKID_LEFT, SPEED_SKID_RIGHT, SPEED_SKID_STOP, SPEED_WALL_RUN, SPEED_WALL_VAULT,
                    SPEED_WALL_FLIP -> true;
            default -> false;
        }) {
            var player = net.minecraft.client.Minecraft.getInstance().player;
            fighting(stack, side, player == null || arm == player.getMainArm(), pose, poseAge);
            return;
        }
        if (pose == ArmPose.KINETIC_GATHER || pose == ArmPose.KINETIC_HOLD || pose == ArmPose.KINETIC_RELEASE) {
            kinetic(stack, side, pose, time, poseAge);
            return;
        }
        if (pose == ArmPose.WIND_ARMS) {
            // Out in front, each hand circling fast and tight, the two turning opposite ways.
            float spin = time * 1.9F * side;
            stack.translate(side * .36F + Mth.cos(spin) * .07F, -.36F + Mth.sin(spin) * .07F, -.3F);
            stack.mulPose(Axis.YP.rotationDegrees(side * 4));
            stack.mulPose(Axis.XP.rotationDegrees(-90 + Mth.sin(spin) * 9));
            return;
        }
        float shake = 0;
        float spread = pose == ArmPose.EARTH_SINK ? .6F : .42F;
        float height = switch (pose) {
            case EARTH_SINK -> -.55F;
            default -> -.38F;
        };
        stack.translate(side * spread + shake, height + shake, -.22F);
        stack.mulPose(Axis.YP.rotationDegrees(side * 4));
        // Model arms extend along +Y; -90 degrees points them along camera -Z.
        // Smaller angles raise the hands, larger negative angles point downward.
        float pitch = switch (pose) {
            case EARTH_SINK -> -150;
            default -> -90;
        };
        stack.mulPose(Axis.XP.rotationDegrees(pitch));
    }

    /** The centre of the palm under the same transform as RenderHandEvent. */
    public static Vec3 vibePalm(HumanoidArm arm, ArmPose pose, float age) {
        float side = arm == HumanoidArm.RIGHT ? 1 : -1;
        PoseStack stack = new PoseStack();
        vibe(stack, arm, side, pose, age);
        var palm = stack.last().pose().transformPosition(-side / 16F, .55F, 0, new org.joml.Vector3f());
        return new Vec3(palm.x, palm.y, palm.z);
    }

    private static void vibe(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float age) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        boolean main = player == null ? arm == HumanoidArm.RIGHT : arm == player.getMainArm();
        float push = Beats.move(age, 0, VibeMotion.PUSHED, Ease.SMOOTH);
        float settle = Beats.move(age, VibeMotion.SETTLING, VibeMotion.SETTLED, Ease.SMOOTH);
        float x = .35F, y = -.39F, z = -.41F, pitch = -86, yaw = 0, roll = 0;
        switch (pose) {
            case VIBE_PALM -> {
                // Out on the press and kicked up as the air rings; the other hand low.
                float out = Beats.move(age, -.8F, VibeMotion.ARRIVED, Ease.SNAP), calm = Beats.move(age, 6, 12, Ease.SMOOTH);
                float kick = VibeMotion.ringing(age, VibeMotion.ARRIVED), shiver = .012F * VibeMotion.shiver(age, VibeMotion.ARRIVED);
                z += main ? .14F * (1 - out) - .09F * out + .08F * calm + .12F * kick : .14F;
                y -= main ? .02F - .06F * kick - shiver : .16F;
                pitch += main ? 32 * (1 - out) + 16 * calm + 14 * kick : 40;
            }
            case VIBE_BLAST -> {
                // The palm out from the first tick, trembling as the note is found, then kicked up by it; the other
                // hand drops out under the view as it is thrown back.
                float found = VibeMotion.FOUND_PALM, go = Beats.move(age, found - 1, found, Ease.DRIVE);
                float kick = VibeMotion.ringing(age, found), shiver = .012F * VibeMotion.shiver(age, found), tune = .008F * VibeMotion.tremor(age, found);
                z += main ? .06F * (1 - go) - .09F * go + .08F * settle + .14F * kick : .14F;
                y -= main ? .02F - .07F * kick - tune - shiver : .16F + .7F * go;
                pitch += main ? 8 * (1 - go) + 16 * settle + 18 * kick : 40 - 20 * go;
            }
            case VIBE_LANCE -> {
                // The lead hand steady on the line, kicked as it lets go; the other draws back out under the view.
                float found = VibeMotion.FOUND_HEAVY, draw = Beats.move(age, 0, found - 2, Ease.SMOOTH), calm = Beats.move(age, found + 8, found + 14, Ease.SMOOTH);
                float kick = VibeMotion.ringing(age, found), shiver = .012F * VibeMotion.shiver(age, found), tune = .008F * VibeMotion.tremor(age, found);
                x -= main ? .05F : .12F;
                y -= main ? .01F - .07F * kick - tune - shiver : .13F + .55F * draw;
                z += main ? -.13F + .14F * kick + .08F * calm : .06F + .2F * draw;
                yaw = main ? 0 : -24;
                pitch += main ? 18 * kick + 14 * calm : 21;
            }
            case VIBE_CROSS -> {
                float apart = Beats.move(age, .5F, 2.5F, Ease.SNAP);
                x += .13F * apart - .10F;
                z -= .11F * apart;
                y += (main ? 1 : -1) * .012F * VibeMotion.shiver(age, 2.5F);
                yaw = -22 + 35 * apart;
                roll = 18 * (1 - apart);
            }
            case VIBE_REVERB -> {
                // Both hands crossed in the middle of the view, trembling, then pulled apart to its edges.
                float found = VibeMotion.FOUND_HEAVY, apart = Beats.move(age, found - .5F, found + .5F, Ease.SNAP), calm = Beats.move(age, found + 8, found + 14, Ease.SMOOTH);
                x += .15F * apart;
                z -= .08F + .06F * apart - .1F * calm;
                y += (main ? 1 : -1) * (.025F * (1 - apart) + .008F * VibeMotion.tremor(age, found) + .012F * VibeMotion.shiver(age, found)) - .3F * calm;
                yaw = 38 - 50 * apart;
            }
            case VIBE_STREAM -> {
                // The casting hand pushed out toward the middle of the view, kicked by every pulse; the other comes in
                // under it to grip the wrist.
                float reach = Beats.move(age, 0, VibeMotion.GATHERED, Ease.SNAP), kick = VibeMotion.pulse(age), shake = .012F * Mth.sin(age * 3.4F);
                x -= main ? .11F * reach : .14F * reach;
                y += main ? .07F * reach + shake + .03F * kick : -.16F;
                z -= main ? .2F * reach - .06F * kick : .02F;
                pitch += main ? 6 + 8 * kick : 12;
                yaw = main ? 0 : -26 * reach;
                roll = main ? -8 : 0;
            }
            case VIBE_PUNCH -> {
                // A fist driven straight out from under the view and stopped dead, shaking; the other hand stays below.
                float through = Beats.move(age, -.6F, VibeMotion.ARRIVED, Ease.DRIVE), calm = Beats.move(age, 6, 12, Ease.SMOOTH);
                if (main) { x = .3F; y = Mth.lerp(through, -.75F, -.4F) + .014F * VibeMotion.shiver(age, VibeMotion.ARRIVED) - .2F * calm;
                    z = Mth.lerp(through, -.1F, -.56F) + .1F * calm; pitch = Mth.lerp(through, -60, -90) + 20 * calm; yaw = 9; }
                else { x = .5F; y = -1.05F; pitch = -65; }
            }
            case VIBE_RETURN -> {
                // The palm out, driven back as the banked rings land in it, then shoved through and kicked up; the
                // other hand drops away.
                float caught = VibeMotion.CAUGHT, go = Beats.move(age, caught - .5F, caught + .5F, Ease.SNAP), give = Beats.move(age, 0, caught - .5F, Ease.SNAP) * (1 - go);
                float kick = VibeMotion.ringing(age, caught + .5F), calm = Beats.move(age, caught + 9, caught + 14, Ease.SMOOTH);
                z += main ? -.09F + .16F * give + .14F * kick + .08F * calm : .14F;
                y -= main ? .02F - .07F * kick - .012F * VibeMotion.shiver(age, caught + .5F) : .16F + .7F * go;
                pitch += main ? 12 * give + 18 * kick + 16 * calm : 40 - 20 * go;
            }
            case VIBE_MARK -> {
                // A flick of the hand at the spot, and away; the other hand stays below the view.
                float out = Beats.move(age, -.8F, VibeMotion.ARRIVED, Ease.SNAP), back = Beats.move(age, 4, 9, Ease.SMOOTH);
                if (main) { z += .14F * (1 - out) - .06F * out + .1F * back; y -= .02F + .25F * back; pitch += 30 * (1 - out) + 26 * back; }
                else { x = .5F; y = -1.05F; pitch = -65; }
            }
            case VIBE_OPEN -> {
                float open = Beats.move(age, 0, VibeMotion.TORN, Ease.SMOOTH);
                x = .22F + .34F * open;
                y += .10F;
                yaw = -24 + 48 * open;
                roll = 16;
            }
            case VIBE_READ -> {
                float sight = Beats.move(age, VibeMotion.SIGHTING, VibeMotion.SIGHTED, Ease.SMOOTH);
                y += main ? .41F * sight : -.15F;
                z += main ? .17F * sight : .14F;
                pitch -= main ? 34 * sight : -32;
                roll = main ? -22 * sight : 0;
            }
            case VIBE_GUARD -> {
                x += .08F * push;
                y += .12F * push;
                yaw = 20;
                roll = 19;
            }
            case VIBE_LOCK -> {
                // Both hands low at the edges, pressing down on the floor's figure and trembling as it climbs; as the
                // space lets go they are thrown up, which from here is out under the view (a rise left a sliver).
                float sink = Beats.move(age, 0, VibeMotion.SUNK, Ease.SMOOTH), up = Beats.move(age, VibeMotion.LOCKED - 1.5F, VibeMotion.LOCKED + .5F, Ease.SNAP);
                x = Mth.lerp(sink, .35F, .6F);
                y = Mth.lerp(up, Mth.lerp(sink, -.39F, -.64F) + (main ? 1 : -1) * .01F * VibeMotion.tremor(age, VibeMotion.LOCKED - 1.5F), -1.05F);
                pitch = Mth.lerp(up, Mth.lerp(sink, -86, -50), -65);
                yaw = -25 * sink;
            }
            case VIBE_RIFT -> {
                // Hands thrown up out of the top of the view, then whipped down through it and out of the bottom when
                // the ground opens. (Raised only to its top edge, they covered 62% of the view while the ring filled.)
                float up = Beats.move(age, 0, VibeMotion.RAISED, Ease.SMOOTH);
                float down = Beats.move(age, VibeMotion.DRAGGING, VibeMotion.DRAGGED, Ease.SNAP);
                x = Mth.lerp(down, .35F + .6F * up, .4F);
                y = Mth.lerp(down, -.39F + .55F * up, -1.05F);
                pitch = Mth.lerp(down, -86 - 84 * up, -65);
                roll = (main ? -1 : 1) * 12;
            }
            case VIBE_HOP -> {
                // Both forearms flick up across the bottom of the view as you dive, then drop away.
                float tuck = Beats.move(age, 0, VibeMotion.TUCKED, Ease.SNAP) * (1 - Beats.move(age, VibeMotion.OPENING, VibeMotion.LANDED, Ease.SMOOTH));
                x -= .14F * tuck;
                y += .1F * tuck;
                pitch += 28 * tuck;
                roll = (main ? -1 : 1) * 30 * tuck;
            }
            case VIBE_CHANNEL -> {
                // The casting hand pushed out toward the middle of the view, trembling; the other drops away.
                float reach = Beats.move(age, 0, VibeMotion.REACHED, Ease.SMOOTH), shake = .012F * net.minecraft.util.Mth.sin(age * 2.7F);
                x -= main ? .11F * reach : -.1F;
                y += main ? .07F * reach + shake : -.26F;
                z -= main ? .2F * reach : 0;
                pitch += main ? 6 : 55;
                roll = main ? -8 : 14;
            }
            case VIBE_AWAKEN -> {
                // The lead hand out just off the crosshair, feeling, the other below the view; then pulled out to the
                // side as the tear opens, the other flung out under the bottom edge.
                float go = Beats.move(age, VibeMotion.AWAKENED, VibeMotion.AWAKENED + 2, Ease.SNAP);
                float shake = .01F * Mth.sin(age * 2.7F) * (1 - go);
                if (main) { x = Mth.lerp(go, .3F, .62F); y = Mth.lerp(go, -.4F, -.3F) + shake; z = -.5F;
                    pitch = Mth.lerp(go, -90, -70); yaw = Mth.lerp(go, 8, -30); roll = -60 * (1 - go); }
                else { x = Mth.lerp(go, .3F, .82F); y = -1.05F; z = -.4F; pitch = -65; yaw = Mth.lerp(go, 20, -42); roll = 5; }
            }
            case VIBE_STEP -> {
                x += main ? 0 : .14F;
                y += main ? .06F : -.20F;
                pitch += main ? 15 : 61;
                roll = main ? -12 : 19;
            }
            default -> { }
        }
        stack.translate(side * x, y, z);
        stack.mulPose(Axis.YP.rotationDegrees(side * yaw));
        stack.mulPose(Axis.ZP.rotationDegrees(side * roll));
        stack.mulPose(Axis.XP.rotationDegrees(pitch));
    }

    /**
     * Space-Time's skill gestures in first person. The casting hand stays at the edge of the view; the other drops away
     * unless both hands work together (the seal's frame, winding a crown).
     */
    private static void time(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float age, float clock) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        boolean main = player == null ? arm == HumanoidArm.RIGHT : arm == player.getMainArm();
        float x = .35F, y = -.39F, z = -.41F, pitch = -86, yaw = 0, roll = 0;
        boolean both = pose == ArmPose.TIME_FRAME || pose == ArmPose.TIME_WIND || pose == ArmPose.TIME_STILL
                || pose == ArmPose.TIME_KNEEL || pose == ArmPose.TIME_KNELT || pose == ArmPose.TIME_SLIP;
        if (!main && !both) {
            // The idle hand drops out of view.
            y -= .5F; pitch += 55;
        } else switch (pose) {
            case TIME_HALT -> {
                float push = Beats.move(age, 0, TimeMotion.THRUST, Ease.SNAP), settle = Beats.move(age, TimeMotion.CLOSING, TimeMotion.CLOSED, Ease.SMOOTH);
                z -= .14F * push - .05F * settle;
                x -= .06F;
                yaw = -8;
                pitch -= 6 * push;
            }
            case TIME_SNAP -> {
                float rise = Beats.move(age, 0, TimeMotion.RAISED, Ease.SMOOTH), flick = Mth.sin(Beats.between(age, TimeMotion.RAISED, TimeMotion.SNAPPED) * Mth.PI);
                y += .2F * rise;
                pitch -= 28 * rise - 10 * flick;
                roll = -20 * rise;
            }
            case TIME_PLANT -> {
                float press = Beats.move(age, TimeMotion.PRESSING, TimeMotion.PRESSED, Ease.SNAP);
                y += .12F - .3F * press;
                pitch += -30 + 70 * press;
            }
            case TIME_RECALL -> {
                float open = Beats.move(age, TimeMotion.OPENING, TimeMotion.OPENED, Ease.SNAP);
                x = Mth.lerp(open, .14F, .46F);
                y += .04F;
                roll = Mth.lerp(open, 35, -20);
            }
            case TIME_WIND -> {
                float lift = Beats.move(age, 0, TimeMotion.LIFTED, Ease.SMOOTH);
                x = main ? .16F : .22F;
                y = main ? -.3F : -.44F;
                pitch += main ? 0 : 22;
                roll = main ? Mth.sin(clock * 1.4F) * 18 * lift : -10;
            }
            case TIME_FRAME -> {
                float lift = Beats.move(age, 0, TimeMotion.FRAMED, Ease.SMOOTH);
                x = Mth.lerp(lift, .35F, .22F);
                y += .1F * lift;
                z -= .08F * lift;
                roll = (main ? -14 : 14) * lift;
            }
            case TIME_THROW -> {
                float whip = Beats.move(age, TimeMotion.WHIPPING, TimeMotion.WHIPPED, Ease.SNAP);
                y += .26F * (1 - whip);
                pitch += -38 * (1 - whip);
                z -= .1F * whip;
            }
            case TIME_DRAW -> {
                float draw = Beats.move(age, 0, TimeMotion.DRAWN, Ease.SNAP);
                x = Mth.lerp(draw, -.12F, .5F);
                y = Mth.lerp(draw, -.46F, -.32F);
                yaw = Mth.lerp(draw, 32, -26);
                roll = Mth.lerp(draw, 40, -30);
            }
            case TIME_TURN -> {
                float flick = Beats.move(age, TimeMotion.FLICKING, TimeMotion.FLICKED, Ease.SNAP);
                x = Mth.lerp(flick, .26F, .34F);
                y = Mth.lerp(flick, -.3F, -.37F);
                z -= .14F * flick;
                roll = Mth.sin(clock * 1.4F) * 18 * (1 - flick);
            }
            case TIME_CRUSH -> {
                // Out at the point, then the fingers close and the hand is drawn in a touch.
                float reach = Beats.move(age, 0, TimeMotion.REACHED, Ease.SMOOTH);
                float close = Beats.move(age, TimeMotion.CLOSING_IN, TimeMotion.CRUSHED, Ease.SNAP);
                z -= .14F * reach - .05F * close;
                x -= .08F * reach;
                pitch -= 8 * reach - 12 * close;
                roll = -25 * close;
            }
            case TIME_BLINK -> {
                // Pulled in and down for the step, then back where it was.
                float fold = Beats.move(age, 0, TimeMotion.FOLDED, Ease.SNAP)
                        * (1 - Beats.move(age, TimeMotion.FOLDED, TimeMotion.UNFOLDED, Ease.SMOOTH));
                x -= .08F * fold;
                y -= .12F * fold;
                pitch += 20 * fold;
            }
            case TIME_STILL -> {
                // Both fists drawn in at the bottom corners, shaking, then locked.
                float in = Beats.move(age, 0, TimeMotion.CLENCHED, Ease.SMOOTH);
                float lock = Beats.move(age, TimeMotion.CLENCHED, TimeMotion.LOCKED, Ease.SNAP);
                float shake = Mth.sin(clock * 3.3F) * .008F * in * (1 - lock);
                x = .3F - .06F * in + shake;
                y = -.42F - .06F * lock + shake;
                pitch = -80 + 10 * lock;
                roll = 18 * in;
            }
            case TIME_SPLIT -> {
                // The palm turned flat toward you at the bottom centre (pressed to the chest), trembling; then swept
                // out past the edge of the view after the other self.
                float in = Beats.move(age, 0, TimeMotion.PRESSED_IN, Ease.SMOOTH);
                float torn = Beats.move(age, TimeMotion.SHUDDERED, TimeMotion.TORN, Ease.SNAP);
                float home = Beats.move(age, TimeMotion.TORN_HELD, TimeMotion.SPLIT_DONE, Ease.SMOOTH);
                float reach = torn * (1 - home), shake = Mth.sin(clock * 3.1F) * .01F * in * (1 - torn);
                x = Mth.lerp(reach, .35F - .2F * in, .62F) + shake;
                y = Mth.lerp(reach, -.39F - .08F * in, -.34F) + shake;
                z -= .04F * reach;
                pitch = Mth.lerp(reach, -86 + 26 * in, -70);
                roll = Mth.lerp(reach, 60 * in, -35);
                yaw = -20 * reach;
            }
            case TIME_KNEEL, TIME_KNELT -> {
                // The sword fist drawn in at the bottom corner, locked; the other hand down on the knee, just in view at
                // the other. The drop jolts both down a touch as the knee lands.
                boolean held = pose == ArmPose.TIME_KNELT;
                float down = held ? 1 : Beats.move(age, 0, TimeMotion.DROPPED, Ease.SNAP);
                float jolt = held ? 0 : Mth.sin(Beats.between(age, 0, TimeMotion.KNELT) * Mth.PI) * .06F;
                if (main) {
                    x = .3F - .06F * down;
                    y = -.42F - .05F * down - jolt;
                    pitch = -80 + 8 * down;
                    roll = 18 * down;
                } else {
                    x = .4F;
                    y = -.39F - .2F * down - jolt;
                    pitch = -86 + 30 * down;
                    roll = -8 * down;
                }
            }
            case TIME_EXECUTE -> {
                // Up out of the top of the view, shaking there; down into the middle of it, and stopped; then sinking away.
                float up = Beats.move(age, 0, TimeMotion.BLOW_RAISED, Ease.SMOOTH), fall = Beats.move(age, TimeMotion.BLOW_FALLS, TimeMotion.BLOW_STOPPED, Ease.DRIVE);
                float down = Beats.move(age, TimeMotion.BLOW_SHRINKS, TimeMotion.BLOW_LOWERED, Ease.SMOOTH);
                float lift = up * (1 - .55F * fall) * (1 - down), shake = Mth.sin(clock * 3.1F) * .008F * lift;
                x = .35F - .1F * lift + shake;
                y = -.39F + .42F * lift + shake;
                pitch = -86 + 42 * lift;
            }
            case TIME_SLIP -> {
                // Both jerked down as the body pitches forward, shaking; the free hand reaching down for the ground; then
                // back where they were on the knee.
                float slip = Beats.move(age, 0, TimeMotion.SLIPPED, Ease.SNAP)
                        * (1 - Beats.move(age, TimeMotion.CAUGHT, TimeMotion.SLIP_DONE, Ease.SMOOTH));
                float shake = Mth.sin(clock * 3.3F) * .012F * slip;
                if (main) {
                    x = .24F + shake;
                    y = -.47F - .1F * slip + shake;
                    pitch = -72 + 10 * slip;
                    roll = 18;
                } else {
                    x = .4F - .04F * slip;
                    y = -.59F - .08F * slip - shake;
                    pitch = -56 + 25 * slip;
                    roll = -8;
                }
            }
            default -> { }
        }
        stack.translate(side * x, y, z);
        stack.mulPose(Axis.YP.rotationDegrees(side * yaw));
        stack.mulPose(Axis.ZP.rotationDegrees(side * roll));
        stack.mulPose(Axis.XP.rotationDegrees(pitch));
    }

    /**
     * Geokinesis's skill gestures in first person. Hands stay at the edges of the view; the idle hand drops away unless both
     * work together (the brace, the burst, closing the ground).
     */
    private static void density(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float age, float clock) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        boolean main = player == null ? arm == HumanoidArm.RIGHT : arm == player.getMainArm();
        float x = .35F, y = -.39F, z = -.41F, pitch = -86, yaw = 0, roll = 0;
        boolean both = pose == ArmPose.DENSITY_BRACE || pose == ArmPose.DENSITY_BURST || pose == ArmPose.DENSITY_CLOSE;
        if (!main && !both) {
            y -= .5F; pitch += 55;
        } else switch (pose) {
            case DENSITY_BRACE -> {
                float set = smooth(age / 3F), shake = Mth.sin(clock * 2.6F) * .006F;
                x = .44F + shake;
                y = Mth.lerp(set, -.45F, -.58F);
                pitch = -62;
                roll = -12 * set;
            }
            case DENSITY_BURST -> {
                float k = smooth(age / 2F);
                x = Mth.lerp(k, .44F, .62F);
                y = Mth.lerp(k, -.58F, -.72F);
                pitch = -62 + 20 * k;
                roll = -40 * k;
            }
            case DENSITY_PRESS -> {
                float press = smooth((age - 1) / 4F);
                y = Mth.lerp(press, -.22F, -.42F);
                z -= .12F * press;
                pitch = Mth.lerp(press, -112, -58);
            }
            case DENSITY_CLOSE -> {
                float rise = smooth(age / 3F), press = smooth((age - 3) / 4F);
                x = Mth.lerp(press, .35F, .16F);
                y = Mth.lerp(press, -.39F + .2F * rise, -.46F);
                pitch = Mth.lerp(press, -86 - 25 * rise, -52);
                roll = 18 * press;
            }
            case DENSITY_GRASP -> {
                float thrust = smooth(age / 2F);
                x = .28F;
                y = Mth.lerp(thrust, -.39F, -.1F);
                z -= .12F * thrust;
                pitch = Mth.lerp(thrust, -86, -140);
            }
            default -> { }
        }
        stack.translate(side * x, y, z);
        stack.mulPose(Axis.YP.rotationDegrees(side * yaw));
        stack.mulPose(Axis.ZP.rotationDegrees(side * roll));
        stack.mulPose(Axis.XP.rotationDegrees(pitch));
    }

    /**
     * Electrokinesis's core gestures in first person, on {@code electro/ElectroMotion}'s beats. The casting hand is
     * drawn back low to its edge of the view and snaps in to the crosshair as the bolt goes; the other hand stays low
     * at its edge, so the one that acts reads against the crosshair. Both hands act for the coil and the release.
     */
    private static void electro(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float age) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        // Low at the edge of the view (the off hand's place), and a palm just off the crosshair.
        float spread = .6F, height = -.64F, depth = -.43F, pitch = -50, yaw = -25;
        switch (pose) {
            case ELECTRO_DRAW -> {
                // The casting hand drawn back and down to its corner, loading, the palm turning up.
                if (main) {
                    float draw = Beats.move(age, 0, ElectroMotion.DRAWN, Ease.SMOOTH);
                    spread = Mth.lerp(draw, .3F, .6F); height = Mth.lerp(draw, -.4F, -.66F); depth = Mth.lerp(draw, -.45F, -.43F);
                    pitch = Mth.lerp(draw, -90, -48); yaw = Mth.lerp(draw, 8, -25);
                }
            }
            case ELECTRO_CAST -> {
                // Snapped in from the corner to just off the crosshair as the leader leaves, then let back a little.
                if (main) {
                    float snap = Beats.move(age, -.8F, ElectroMotion.ARRIVED, Ease.SNAP), recover = Beats.move(age, 4, 11, Ease.SMOOTH);
                    spread = Mth.lerp(snap, .6F, .28F); height = Mth.lerp(snap, -.66F, -.38F); depth = Mth.lerp(snap, -.43F, -.55F) + .12F * recover;
                    pitch = Mth.lerp(snap, -48, -91) + 21 * recover; yaw = Mth.lerp(snap, -25, 9);
                }
            }
            case ELECTRO_STREAM -> {
                // The hand out on the tether, tugged by each pulse down the line.
                if (main) {
                    spread = .3F; height = -.4F + .016F * Mth.sin(age * 2.4F); depth = -.5F + .02F * Mth.sin(age * 1.26F); pitch = -90; yaw = 8;
                }
            }
            case ELECTRO_CALL -> {
                // Two fingers raised to the top of the view at the sky, then whipped down to the crosshair as the bolt lands.
                if (main) {
                    float lift = Beats.move(age, 0, ElectroMotion.RAISED, Ease.SMOOTH), whip = Beats.move(age, ElectroMotion.CALLED - 1, ElectroMotion.CALLED + 1, Ease.SNAP);
                    float up = lift * (1 - whip);
                    spread = Mth.lerp(up, Mth.lerp(whip, .5F, .28F), .3F); height = Mth.lerp(up, Mth.lerp(whip, -.55F, -.38F), -.4F);
                    depth = Mth.lerp(up, -.4F, -.45F); pitch = Mth.lerp(up, Mth.lerp(whip, -70, -91), -15); yaw = Mth.lerp(up, Mth.lerp(whip, -10, 9), 5);
                }
            }
            case ELECTRO_COIL -> {
                // Both hands low and wide, then gathered just below the crosshair round the charge, shivering.
                float gather = Beats.move(age, 0, ElectroMotion.COILED, Ease.SMOOTH), shiver = Mth.sin(age * 2.9F) * .008F * gather;
                spread = Mth.lerp(gather, .6F, .22F) + shiver; height = Mth.lerp(gather, -.64F, -.44F) + shiver; depth = Mth.lerp(gather, -.43F, -.4F);
                pitch = Mth.lerp(gather, -50, -62); yaw = Mth.lerp(gather, -25, 12);
            }
            case ELECTRO_RELEASE -> {
                // Both hands thrown up and out through the top corners of the view as the charge goes (the fists just
                // past the corners at the peak), then settled back inside them, wide and high, and held there.
                float open = Beats.move(age, -.8F, ElectroMotion.ARRIVED, Ease.SNAP), settle = Beats.move(age, ElectroMotion.ARRIVED, ElectroMotion.ARRIVED + 5, Ease.SMOOTH);
                spread = Mth.lerp(open, .22F, Mth.lerp(settle, .64F, .55F)); height = Mth.lerp(open, -.44F, Mth.lerp(settle, -.22F, -.3F));
                depth = Mth.lerp(open, -.4F, -.45F); pitch = Mth.lerp(open, -62, Mth.lerp(settle, -35, -42)); yaw = Mth.lerp(open, 12, Mth.lerp(settle, -25, -18));
            }
            case ELECTRO_AWAKEN -> {
                // Fists low in the middle of the view, jittering harder as the current climbs, then thrown up to the top
                // corners of the view at the sky and held there, still trembling.
                float up = Beats.move(age, ElectroMotion.AWAKENED, ElectroMotion.AWAKENED + 2, Ease.SNAP);
                float climb = Beats.between(age, 0, ElectroMotion.AWAKENED);
                float jitter = Mth.sin(age * 2.6F) * (.004F + .012F * climb) * (1 - up) + Mth.sin(age * 2.1F) * .006F * up;
                spread = Mth.lerp(up, .3F, .55F) + jitter; height = Mth.lerp(up, -.5F, -.15F) + jitter; depth = Mth.lerp(up, -.43F, -.5F);
                pitch = Mth.lerp(up, -70, -18); yaw = Mth.lerp(up, 12, -18);
            }
            default -> { }
        }
        stack.translate(side * spread, height, depth);
        stack.mulPose(Axis.YP.rotationDegrees(side * yaw));
        stack.mulPose(Axis.XP.rotationDegrees(pitch));
    }

    /**
     * Electrokinesis's and Superspeed's skill gestures. One-armed gestures keep the off hand low at the edge of
     * the view, so the casting hand reads clearly against the crosshair.
     */
    private static void skills(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        float spread = .4F, height = -.42F, depth = -.4F, pitch = -90, yaw = 0, roll = 0;
        switch (pose) {
            case ELECTRO_RIDE -> {
                // Both hands whipped down and back past the edges of the view.
                float sweep = smooth(age / 1.5F);
                spread += .14F * sweep; height -= .32F * sweep; depth += .1F * sweep;
                pitch = -90 - 70 * sweep; yaw = -20 * sweep;
            }
            case ELECTRO_CUP -> {
                // Slung sidearm: the casting hand cocked low in its corner, swept in across to just off the crosshair as
                // the orb leaves, then let back; the other hand low at its edge.
                float sling = Beats.move(age, ElectroMotion.COCKED, ElectroMotion.SLUNG, Ease.DRIVE), settle = Beats.move(age, ElectroMotion.SLUNG + 3, ElectroMotion.CUP_SETTLED, Ease.SMOOTH);
                if (main) { spread = Mth.lerp(sling, .62F, .3F) + .1F * settle; height = Mth.lerp(sling, -.66F, -.4F) - .04F * settle; depth = Mth.lerp(sling, -.43F, -.55F) + .12F * settle;
                    // (rolled 40 the fist swung out of the view at the middle of the sweep)
                    pitch = Mth.lerp(sling, -50, -92) + 18 * settle; yaw = Mth.lerp(sling, -25, 8); roll = -side * 15 * Mth.sin(sling * Mth.PI); }
                else { spread = .6F; height = -.64F; pitch = -50; yaw = -25; }
            }
            case ELECTRO_LANCE -> {
                float kick = 1 - smooth(age / 6);
                if (main) { spread = .3F; height = -.34F + .04F * kick; depth = -.5F + .06F * kick; pitch = -92 + 12 * kick; yaw = 7; }
                else { spread = .12F; height = -.5F; depth = -.42F; pitch = -70; yaw = 36; }
            }
            case ELECTRO_TOUCH -> {
                float reach = smooth(age / 4);
                // The palm stays in view on the metal (tipped further up, only a sliver of it showed at the edge); the
                // other hand is gone below the view.
                if (main) { spread = .32F; height = -.42F - .06F * reach; depth = -.38F - .14F * reach;
                    pitch = -90 - 12 * reach + Mth.sin(time * 3.1F) * 1.5F; }
                else { spread = .55F; height = -1.05F; pitch = -65; }
            }
            case ELECTRO_OVERCHARGE -> {
                // Fists low at the edges of the view, shaking, then flexed outward.
                float flood = smooth(age / 10), flex = smooth((age - 10) / 5);
                float shake = Mth.sin(time * 3.7F) * (.006F + .014F * flood) * (1 - flex);
                spread = .46F + .1F * flex + shake; height = -.56F + .04F * flex + shake; depth = -.32F;
                pitch = -62 - 14 * flex; yaw = -14 * flex;
            }
            case ELECTRO_GROUND -> {
                float drive = Beats.move(age, com.jayptucker.heroesevolved.electro.ElectroMotion.DRIVE, com.jayptucker.heroesevolved.electro.ElectroMotion.DRIVEN, Ease.SNAP);
                if (main) { spread = .3F; height = -.16F - .5F * drive; depth = -.42F; pitch = -50 - 95 * drive; }
                else { spread = .6F; height = -.5F; pitch = -70; yaw = -25; }
            }
            case ELECTRO_POINT -> {
                float flick = (float) Math.sin(Math.min(1, age / 4) * Math.PI);
                if (main) { spread = .28F; height = -.36F; depth = -.5F - .05F * flick; pitch = -92 + 8 * flick; yaw = 6; }
                else { spread = .56F; height = -.62F; pitch = -50; }
            }
            case ELECTRO_HAUL -> {
                // The hand thrown out to the centre of the view, fingers spread at the metal.
                float reach = smooth(age / 3);
                if (main) { spread = .3F - .1F * reach; height = -.34F; depth = -.4F - .2F * reach; pitch = -92; yaw = 10 * reach; }
                else { spread = .6F; height = -.7F; pitch = -40; }
            }
            case MATTER_FORM -> {
                // Both hands up at the edges of the view, framing the shape, then pushed out and apart.
                float open = Beats.move(age, AssemblyMotion.FRAMED + 1, AssemblyMotion.FORMED, Ease.SMOOTH);
                spread = .42F + .14F * open; height = -.3F; depth = -.45F - .12F * open; pitch = -95; yaw = -side * (10 + 14 * open); roll = side * 20;
            }
            case MATTER_FLICK -> {
                // The main hand snaps forward to the centre; the other stays low.
                float snap = Beats.move(age, 0, AssemblyMotion.FLICKED, Ease.SNAP), settle = Beats.move(age, AssemblyMotion.FLICK_SETTLING, AssemblyMotion.FLICK_SETTLED, Ease.SMOOTH);
                if (main) { spread = .3F - .06F * snap; height = -.34F; depth = -.3F - .28F * snap + .1F * settle; pitch = -88; yaw = 6; }
                else { spread = .55F; height = -.66F; pitch = -45; }
            }
            case MATTER_PLANT -> {
                // Both palms pressed down at the bottom of the view, then flicked up.
                float press = Beats.move(age, 0, AssemblyMotion.PRESSED, Ease.SMOOTH), flick = Beats.move(age, AssemblyMotion.LOCKING, AssemblyMotion.LOCKED, Ease.SNAP);
                spread = .36F; height = -.45F - .2F * press + .25F * flick; depth = -.42F; pitch = -60 + 40 * press - 70 * flick;
            }
            case MATTER_RAISE -> {
                // Both hands rising from the bottom of the view to the top.
                float lift = Beats.move(age, 0, AssemblyMotion.RISEN, Ease.SMOOTH);
                spread = .4F; height = -.7F + .75F * lift; depth = -.4F; pitch = -60 - 60 * lift;
            }
            case MATTER_STRIDE -> {
                // Hands out low at both edges, palms down.
                spread = .62F; height = -.55F; depth = -.38F; pitch = -70; roll = side * 35;
            }
            case MATTER_CALL -> {
                // The open hand drawn back from the centre toward the chest.
                float pull = Beats.move(age, 0, AssemblyMotion.CALLED, Ease.SMOOTH);
                if (main) { spread = .28F + .1F * pull; height = -.36F - .1F * pull; depth = -.55F + .25F * pull; pitch = -92 + 25 * pull; }
                else { spread = .55F; height = -.65F; pitch = -50; }
            }
            case MATTER_AWAKEN -> {
                // Both hands low at the bottom of the view, framing; raised and pushed apart with the shape; then the
                // other hand drops while the main one stays out, checking it.
                float frame = Beats.move(age, 0, 8, Ease.SMOOTH), rise = Beats.move(age, AssemblyMotion.AWAKENED, AssemblyMotion.AWAKE_RISEN, Ease.SMOOTH);
                float check = Beats.move(age, AssemblyMotion.AWAKE_RISEN, AssemblyMotion.AWAKE_CHECKED, Ease.SMOOTH);
                float shake = Mth.sin(age * 2.2F) * .006F * Beats.between(age, 10, AssemblyMotion.AWAKENED);
                spread = Mth.lerp(rise, .34F, .5F) + shake; height = Mth.lerp(rise, Mth.lerp(frame, -.6F, -.5F), -.3F) + shake; depth = -.42F;
                pitch = Mth.lerp(rise, -70, -95); yaw = -side * 10 * rise; roll = side * 20;
                if (!main) { height = Mth.lerp(check, height, -.66F); pitch = Mth.lerp(check, pitch, -45); }
            }
            case ELECTRO_REEL -> {
                // The fist yanked back and down toward the edge of the view.
                float yank = smooth(age / 3);
                if (main) { spread = .36F + .08F * yank; height = -.38F - .12F * yank; depth = -.5F + .22F * yank; pitch = -85 + 30 * yank; roll = -side * 20 * yank; }
                else { spread = .5F; height = -.55F; depth = -.45F; pitch = -80; }
            }
            case MIMIC_TOUCH -> {
                // The palm pressed forward, flat, into the person in front of you.
                float reach = Beats.move(age, 0, MimicMotion.REACHED, Ease.SMOOTH);
                if (main) { spread = .26F; height = -.38F; depth = -.3F - .2F * reach; pitch = -95; yaw = 8; roll = -side * 70; }
                else { spread = .22F; height = -.58F; depth = -.28F; pitch = -55; yaw = 40; }
            }
            case SHIFT_STUDY -> {
                // The hand raised to the temple, at the top edge of the view; the other low at the side.
                float raise = Beats.move(age, 0, ShapeMotion.STUDIED, Ease.SMOOTH), tap = Mth.sin(age * .9F) * .01F * raise;
                if (main) { spread = .44F; height = Mth.lerp(raise, -.42F, -.08F) + tap; depth = -.3F; pitch = Mth.lerp(raise, -90, -18); yaw = -12 * raise; }
                else { spread = .5F; height = -.66F; pitch = -50; yaw = 20; }
            }
            case SHIFT_SWEEP -> {
                // The palm raised in front of the eyes and drawn down across the view.
                float raise = Beats.move(age, 0, ShapeMotion.FACED, Ease.SMOOTH), sweep = Beats.move(age, ShapeMotion.FACED, ShapeMotion.SWEPT, Ease.SMOOTH);
                if (main) { spread = Mth.lerp(raise, .4F, .16F); height = Mth.lerp(sweep, Mth.lerp(raise, -.42F, .02F), -.78F); depth = -.34F;
                    pitch = Mth.lerp(sweep, Mth.lerp(raise, -90, -15), -125); roll = -side * 25 * raise * (1 - sweep); }
                else { spread = .6F; height = -.7F; pitch = -40; yaw = 15; }
            }
            case SHIFT_LUNGE -> {
                // Thrown straight out toward the crosshair as it lengthens, then drawn back.
                float out = Beats.move(age, 0, ShapeMotion.LUNGED, Ease.SNAP) * (1 - Beats.move(age, ShapeMotion.LUNGE_HELD, ShapeMotion.LUNGE_BACK, Ease.SMOOTH));
                if (main) { spread = Mth.lerp(out, .42F, .22F); height = Mth.lerp(out, -.5F, -.34F); depth = -.3F - .3F * out;
                    pitch = Mth.lerp(out, -60, -90); yaw = 4; roll = -side * 20 * out; }
                else { spread = .62F; height = -.76F; pitch = -40; yaw = 20; }
            }
            case SHIFT_TOUCH -> {
                // The palm pressed forward, flat, against the creature.
                float reach = Beats.move(age, 0, ShapeMotion.TOUCHED, Ease.SMOOTH);
                if (main) { spread = Mth.lerp(reach, .42F, .26F); height = Mth.lerp(reach, -.52F, -.4F); depth = -.32F - .2F * reach;
                    pitch = Mth.lerp(reach, -70, -86); yaw = 6; roll = -side * 80 * reach; }
                else { spread = .62F; height = -.76F; pitch = -40; yaw = 20; }
            }
            case SHIFT_SHED -> {
                // Both hands drop away to the lower corners as the shoulders roll back, then return.
                float back = Beats.move(age, 0, ShapeMotion.SHED, Ease.SNAP) * (1 - Beats.move(age, ShapeMotion.SHED_EASING, ShapeMotion.SHED_EASED, Ease.SMOOTH));
                spread = .5F + .2F * back; height = -.6F - .25F * back; depth = -.28F + .1F * back;
                pitch = -50 + 30 * back; yaw = 20 * back;
            }
            case SHIFT_REFLECT -> {
                // The palm raised flat at the edge of the view, fingers up, like a pane held toward the attacker.
                float raise = Beats.move(age, 0, ShapeMotion.UP, Ease.SNAP) * (1 - Beats.move(age, ShapeMotion.HELD, ShapeMotion.LET_GO, Ease.SMOOTH));
                if (main) { spread = Mth.lerp(raise, .44F, .3F); height = Mth.lerp(raise, -.56F, -.3F); depth = -.4F;
                    pitch = Mth.lerp(raise, -60, -12); yaw = -8 * raise; roll = side * 6 * raise; }
                else { spread = .6F; height = -.7F; pitch = -40; yaw = 20; }
            }
            case SHIFT_NIGHTMARE -> {
                // Both arms flung out to the sides of the view and up.
                float fling = Beats.move(age, 0, ShapeMotion.FLUNG, Ease.SNAP) * (1 - Beats.move(age, ShapeMotion.REARED, ShapeMotion.DROPPED, Ease.SMOOTH));
                spread = Mth.lerp(fling, .48F, .78F); height = Mth.lerp(fling, -.56F, -.18F); depth = -.34F;
                pitch = Mth.lerp(fling, -55, -20); roll = -side * 40 * fling;
            }
            case SHIFT_GUARD -> {
                // Forearms crossed low in front of the view as the plates lock on.
                float cross = Beats.move(age, 0, ShapeMotion.UP, Ease.SNAP) * (1 - Beats.move(age, ShapeMotion.HELD, ShapeMotion.LET_GO, Ease.SMOOTH));
                spread = Mth.lerp(cross, .5F, .12F); height = Mth.lerp(cross, -.6F, -.42F); depth = -.34F;
                pitch = Mth.lerp(cross, -50, -80); yaw = 35 * cross; roll = -side * 30 * cross;
            }
            case SHIFT_SLAM -> {
                // Both fists raised to the top edge, then driven down out of the view.
                float raise = Beats.move(age, 0, ShapeMotion.RAISED, Ease.SMOOTH), drive = Beats.move(age, ShapeMotion.RAISED, ShapeMotion.DRIVEN, Ease.SNAP);
                spread = .32F; height = Mth.lerp(drive, Mth.lerp(raise, -.6F, -.1F), -.9F); depth = -.34F;
                pitch = Mth.lerp(drive, Mth.lerp(raise, -50, -10), -120);
            }
            case SHIFT_AWAKEN -> {
                // The hand at the temple (the top edge of the view), the other low; then both thrown out to the lower
                // corners as the change takes, and let hang.
                float press = Beats.move(age, 0, 6, Ease.SMOOTH), out = Beats.move(age, ShapeMotion.AWAKENED, ShapeMotion.AWAKENED + 2, Ease.SMOOTH);
                float open = Beats.move(age, ShapeMotion.AWAKENED, ShapeMotion.AWAKE_OPEN, Ease.SMOOTH)
                        * (1 - .7F * Beats.move(age, ShapeMotion.AWAKE_OPEN + 4, ShapeMotion.AWAKE_SETTLED, Ease.SMOOTH));
                if (main) { spread = Mth.lerp(out, .44F, .5F + .25F * open); height = Mth.lerp(out, Mth.lerp(press, -.42F, -.08F), -.62F + .1F * open);
                    depth = -.3F; pitch = Mth.lerp(out, Mth.lerp(press, -90, -18), -45); yaw = Mth.lerp(out, -12 * press, 20 * open); }
                else { spread = .5F + .25F * open; height = -.66F + .1F * open; pitch = -50 + 5 * open; yaw = 20 + 10 * open; }
            }
            case MIMIC_SHIFT -> {
                // Drawn in to the chest, then opened out to the side half a beat late.
                float draw = Beats.move(age, 0, MimicMotion.DRAWN, Ease.SMOOTH);
                float open = Beats.move(age, MimicMotion.DRAWN + MimicMotion.LATE, MimicMotion.OPENED, Ease.SMOOTH);
                if (main) { spread = .38F - .2F * draw + .28F * open; height = -.52F + .06F * draw; depth = -.3F;
                    pitch = -60 - 15 * draw + 10 * open; yaw = 30 * draw - 45 * open; }
                else { spread = .55F; height = -.66F; pitch = -50; }
            }
            case MIMIC_LASH -> {
                // The lead hand drawn in low, then thrown open at the crosshair; the rear hand low at the heart's edge.
                float lash = Beats.move(age, MimicMotion.COCKED, MimicMotion.LASHED, Ease.SNAP);
                float back = Beats.move(age, MimicMotion.LASH_BACK, MimicMotion.LASH_DONE, Ease.SMOOTH);
                if (main) {
                    float out = lash * (1 - back);
                    spread = Mth.lerp(out, .2F, .24F); height = Mth.lerp(out, -.58F, -.34F); depth = -.3F - .26F * out;
                    pitch = Mth.lerp(out, -50, -92); yaw = Mth.lerp(out, 35, 6); roll = -side * 25 * out;
                } else { spread = .22F; height = -.6F; depth = -.28F; pitch = -55; yaw = 40; }
            }
            case MIMIC_SURGE -> {
                // Both hands flung out to the edges of the view, palms forward.
                float open = Beats.move(age, 0, MimicMotion.SURGED, Ease.SNAP), pulse = MimicMotion.heartbeat(age) * .03F;
                spread = Mth.lerp(open, .45F, .74F) + pulse; height = Mth.lerp(open, -.6F, -.42F); depth = -.4F;
                pitch = Mth.lerp(open, -50, -80); roll = side * 30 * open;
            }
            case MIMIC_CALM -> {
                // The main hand held out palm down low in the view and pressed slowly lower (never out of it, which left
                // a sliver at the bottom edge); the other at the heart.
                float press = Beats.move(age, 0, MimicMotion.PRESSED, Ease.SMOOTH);
                if (main) { spread = .3F; height = Mth.lerp(press, -.36F, -.46F); depth = -.42F; pitch = -88; roll = -side * 85; }
                else { spread = .22F; height = -.6F; depth = -.28F; pitch = -55; yaw = 40; }
            }
            case MIMIC_ABSORB -> {
                // Both hands reach toward the crosshair, then draw back down toward the chest.
                float reach = Beats.move(age, 0, MimicMotion.REACHED, Ease.SMOOTH);
                float pull = Beats.move(age, MimicMotion.HOLDING, MimicMotion.PULLED, Ease.SMOOTH);
                float out = reach * (1 - pull);
                spread = Mth.lerp(out, .4F, .18F); height = Mth.lerp(out, -.62F, -.32F) - .1F * pull; depth = -.3F - .25F * out;
                pitch = Mth.lerp(out, -50, -90); yaw = 20 * pull; roll = -side * 30 * out;
            }
            case MIMIC_SENSE -> {
                // Both hands low and still at the edges of the view.
                float settle = Beats.move(age, 0, MimicMotion.SETTLED, Ease.SMOOTH);
                spread = .5F + .1F * settle; height = -.66F; depth = -.3F; pitch = -50 + 10 * settle; yaw = 20 * settle;
            }
            case MIMIC_OPEN -> {
                // Opened wide out of the view, under its bottom edge the whole way (any rise left a sliver at the edges).
                float open = Beats.move(age, MimicMotion.GATHERED, MimicMotion.SPREAD, Ease.SMOOTH);
                spread = Mth.lerp(open, .3F, .82F); height = -1.05F; depth = -.4F; pitch = -65;
                yaw = side * Mth.lerp(open, 20, -42); roll = side * 5;
            }
            case MIMIC_ALL -> {
                // Both hands low at the heart, then driven up to the crosshair together, then back down.
                float done = Beats.move(age, MimicMotion.ALL_BACK, MimicMotion.ALL_DONE, Ease.SMOOTH);
                float out = Beats.move(age, MimicMotion.CLASPED, MimicMotion.LOOSED, Ease.DRIVE) * (1 - done);
                spread = Mth.lerp(out, .22F, .24F); height = Mth.lerp(out, -.6F, -.38F); depth = -.3F - .22F * out;
                pitch = Mth.lerp(out, -55, -90); yaw = Mth.lerp(out, 40, 8); roll = -side * 65 * out;
            }
            case MIMIC_AWAKEN -> {
                // Pressed to the heart below the view while the feelings pour in, then flung wide out of it (under the
                // bottom edge the whole way, so no sliver crosses the view).
                float go = Beats.move(age, MimicMotion.AWAKENED + MimicMotion.LATE, MimicMotion.AWAKENED + MimicMotion.LATE + 3, Ease.SNAP);
                spread = Mth.lerp(go, .3F, .82F); height = -1.05F; depth = -.4F; pitch = -65;
                yaw = side * Mth.lerp(go, 20, -42); roll = side * 5;
            }
            case SPEED_GUARD -> {
                // Fists up either side of the crosshair.
                float bounce = (float) Beats.wave(age, SpeedMotion.BOUNCE, .012);
                spread = .26F; height = -.22F + bounce; depth = -.36F; pitch = -38; yaw = 28; roll = side * 8;
            }
            case SPEED_SPLIT -> {
                float flicker = age < 12 ? Mth.sin(time * 6.5F) * .05F * (1 - age / 12) : 0;
                spread = .66F + flicker; height = -.56F; depth = -.3F; pitch = -60; yaw = -34;
            }
            case SPEED_LUNGE -> {
                float drive = Beats.move(age, -.8F, SpeedMotion.ARRIVED, Ease.SNAP);
                if (main) { spread = .24F; height = -.34F; depth = -.3F - .26F * drive; pitch = -92; yaw = 10; }
                else { spread = .52F; height = -.56F; depth = -.36F; pitch = -74; yaw = 5; }
            }
            case SPEED_AWAKEN -> {
                // Out of sight below the view through the set and the start (the view stays clear), braced up at the stop.
                float stop = Beats.move(age, SpeedMotion.AWAKENED + 1.5F, SpeedMotion.AWAKENED + 5, Ease.SNAP);
                spread = Mth.lerp(stop, .5F, .34F); height = Mth.lerp(stop, -1.05F, -.4F); depth = -.38F;
                pitch = Mth.lerp(stop, -70, -86); yaw = 8 * stop;
            }
            case SPEED_THROW -> {
                // Cocked out at the top corner of the view, then whipped down through the centre.
                float whip = Beats.move(age, SpeedMotion.COCKED, SpeedMotion.WHIPPED, Ease.DRIVE), follow = Beats.move(age, SpeedMotion.WHIPPED + 1, 9, Ease.SMOOTH);
                if (main) { spread = .62F - .28F * whip; height = -.1F - .34F * whip - .1F * follow; depth = -.22F - .28F * whip;
                    pitch = -30 - 65 * whip + 22 * follow; yaw = -32 + 38 * whip; }
                else { spread = .3F; height = -.38F - .2F * whip; depth = -.46F; pitch = -90 + 35 * whip; }
            }
            case SPEED_ESCORT -> {
                if (main) { spread = .62F; height = -.34F; depth = -.36F; pitch = -82; yaw = -40; }
                else { spread = .5F; height = -.62F + Mth.sin(time * 1.2F) * .02F; pitch = -50; }
            }
            case SPEED_STILL -> {
                float settle = Beats.move(age, 0, 4, Ease.SMOOTH);
                spread = .5F + .05F * settle; height = -.58F; depth = -.34F; pitch = -60 - 10 * settle; yaw = -10 * settle;
            }
            // Sonic Resonance, on SonicMotion's beats. A cry is a voice, so its arms leave the centre of the view to it;
            // hands that point (a pluck, a snap, the wall, the shove) are aimed with pitch and yaw only, never a roll,
            // which here would swing the whole arm sideways. A hand with nothing to do braces low at the edge.
            case SONIC_CRY -> {
                float out = Beats.move(age, -.8F, SonicMotion.VOICE, Ease.SNAP), settle = Beats.move(age, SonicMotion.THROWN, SonicMotion.STEADY + 2, Ease.SMOOTH);
                float k = out * (1 - .4F * settle);
                spread = .4F + .22F * k; height = -.42F - .18F * k; depth = -.4F + .08F * k; pitch = -90 + 30 * k; yaw = -25 * k;
            }
            case SONIC_SCREAM -> {
                float shake = Mth.sin(time * 4.1F) * .012F, open = Beats.move(age, -1, 2, Ease.SNAP);
                spread = .4F + .26F * open + shake; height = -.42F - .2F * open + shake; pitch = -90 + 35 * open; yaw = -30 * open;
            }
            case SONIC_PLUCK -> {
                float flick = Beats.move(age, -.6F, SonicMotion.FLICKED, Ease.SNAP), follow = Beats.move(age, SonicMotion.FLICKED + 1, 7, Ease.SMOOTH);
                if (main) { spread = .3F + .2F * flick; height = -.38F; depth = -.52F; pitch = -90 + 10 * follow; yaw = 10 - 16 * flick; }
                else { spread = .52F; height = -.56F; depth = -.36F; pitch = -74; yaw = 5; }
            }
            case SONIC_CLENCH -> {
                float pull = Beats.move(age, 0, 2.5F, Ease.SNAP);
                if (main) { spread = .3F; height = -.38F - .1F * pull; depth = -.56F + .16F * pull; pitch = -90 + 14 * pull; yaw = 10 + 6 * pull; }
                else { spread = .52F; height = -.56F; depth = -.36F; pitch = -74; yaw = 5; }
            }
            case SONIC_WALL -> {
                // Both palms raised flat to the front, holding the wall up.
                float raise = Beats.move(age, -1, 1.5F, Ease.SNAP);
                spread = .32F - .02F * raise; height = -.46F + .1F * raise; depth = -.42F - .08F * raise; pitch = -80 - 6 * raise; yaw = 6 + 4 * raise;
            }
            case SONIC_SHOVE -> {
                float drive = Beats.move(age, SonicMotion.DRAWN, SonicMotion.DRIVEN, Ease.DRIVE);
                spread = .36F - .1F * drive; height = -.46F + .1F * drive; depth = -.3F - .3F * drive; pitch = -80 - 8 * drive; yaw = 6 + 6 * drive;
            }
            case SONIC_VAULT -> {
                float fling = Beats.move(age, -.8F, 1.5F, Ease.SNAP), settle = Beats.move(age, 8, 12, Ease.SMOOTH);
                float k = fling * (1 - .5F * settle);
                spread = .4F + .25F * k; height = -.42F + .3F * k; depth = -.4F + .1F * k; pitch = -90 + 55 * k; yaw = -30 * k;
            }
            case SONIC_DIVE -> {
                // Pinned back along the body: only the forearms show, at the bottom corners, pointing down.
                spread = .46F; height = -.3F + Mth.sin(time * 2.3F) * .01F; depth = -.44F; pitch = -136; yaw = -8;
            }
            case SONIC_GATHER -> {
                float built = Beats.move(age, 0, SonicMotion.BUILT, Ease.SMOOTH), tremble = Mth.sin(time * 3.3F) * .008F * built;
                spread = Mth.lerp(built, .66F, .2F) + tremble; height = Mth.lerp(built, -.4F, -.5F) + tremble;
                depth = Mth.lerp(built, -.4F, -.34F); pitch = Mth.lerp(built, -70, -80); yaw = Mth.lerp(built, -30, 30);
            }
            case SONIC_RELEASE -> {
                float fling = Beats.move(age, -.5F, SonicMotion.OUT, Ease.SNAP), settle = Beats.move(age, 5, 12, Ease.SMOOTH);
                float k = fling * (1 - .5F * settle);
                spread = .2F + .5F * k; height = -.5F - .1F * k; depth = -.34F; pitch = -80 + 25 * k; yaw = 30 - 70 * k;
            }
            case SONIC_CUP -> {
                // Raised toward the mouth but kept low at the edge, so the needle leaves the crosshair clear.
                float lift = Beats.move(age, -1, 1.2F, Ease.SNAP);
                if (main) { spread = .34F; height = -.42F + .02F * lift; depth = -.42F - .04F * lift; pitch = -88; yaw = 8 * lift; }
                else { spread = .52F; height = -.56F; depth = -.36F; pitch = -74; yaw = 5; }
            }
            case SONIC_SNAP -> {
                // Up at the edge of the view, snapped in toward the point on the press, then following through.
                float snap = Beats.move(age, 0, SonicMotion.FLICKED, Ease.DRIVE), follow = Beats.move(age, SonicMotion.FLICKED, 6, Ease.SMOOTH);
                if (main) { spread = .5F - .22F * snap; height = -.16F - .22F * snap - .04F * follow; depth = -.32F - .22F * snap;
                    pitch = -46 - 44 * snap + 8 * follow; yaw = -8 + 20 * snap; }
                else { spread = .52F; height = -.56F; depth = -.36F; pitch = -74; yaw = 5; }
            }
            case SONIC_HOWL -> {
                float spreadOut = Beats.move(age, -1, 1.5F, Ease.SNAP), shake = Mth.sin(time * 3.7F) * .01F;
                spread = .4F + .24F * spreadOut + shake; height = -.42F - .16F * spreadOut; pitch = -90 + 32 * spreadOut; yaw = -30 * spreadOut;
            }
            case SONIC_LISTEN -> {
                float lift = Beats.move(age, 0, 3, Ease.SMOOTH), feel = Beats.move(age, 1, 4, Ease.SMOOTH);
                if (main) { spread = .4F + .3F * lift; height = -.42F + .34F * lift; depth = -.4F + .2F * lift; pitch = -90 + 70 * lift; yaw = -60 * lift; }
                else { spread = .52F; height = -.56F + .06F * feel; depth = -.36F - .09F * feel; pitch = -74 - 14 * feel; yaw = 5 + feel; }
            }
            case SONIC_HUM -> {
                float cross = Beats.move(age, 0, 3, Ease.SMOOTH), breath = (float) Beats.wave(age, 18, .01);
                spread = .4F - .3F * cross; height = -.42F - .14F * cross + breath; depth = -.34F; pitch = -90 + 20 * cross; yaw = 45 * cross;
                if (!main) height -= .05F;
            }
            case SONIC_HUSH -> {
                float lift = Beats.move(age, 0, 3, Ease.SMOOTH), low = Beats.move(age, 1, 4, Ease.SMOOTH);
                if (main) { spread = .4F - .32F * lift; height = -.42F + .12F * lift; depth = -.4F + .18F * lift; pitch = -90 + 70 * lift; yaw = 40 * lift; }
                else { spread = .52F - .02F * low; height = -.56F - .04F * low; depth = -.36F - .04F * low; pitch = -74 - 6 * low; yaw = 5 - low; }
            }
            case SONIC_CONDUCT -> {
                float raise = Beats.move(age, 0, SonicMotion.RAISED, Ease.SMOOTH);
                float beat = SonicMotion.downbeat(main ? age : age - .5F);
                spread = .5F; height = -.42F + .32F * raise - .22F * beat; depth = -.4F; pitch = -90 + 50 * raise - 35 * beat; yaw = -12;
            }
            // Quake. Every arm is aimed with pitch and yaw alone, never roll: here roll is applied in the arm's own frame,
            // so it swings the whole arm sideways (at pitch -90 it is a second yaw) and left her palms lying across the
            // view. Punches and blasts drive straight out, a little inward toward the crosshair, and stay just off it;
            // the other hand braces low at the edge, pointing the same way.
            case QUAKE_PALM, QUAKE_PALM_OFF -> {
                boolean thrusting = main == (pose == ArmPose.QUAKE_PALM);
                // Driven out, kicked up and back by its own blast, then set again.
                float kick = Beats.move(age, QuakeMotion.THRUST, QuakeMotion.KNOCKED, Ease.SNAP)
                        - .8F * Beats.move(age, QuakeMotion.KNOCKED, QuakeMotion.BRACED, Ease.SMOOTH);
                if (thrusting) { spread = .3F; height = -.38F + .08F * kick; depth = -.58F + .2F * kick;
                    pitch = -89 + 22 * kick; yaw = 10 - 4 * kick; }
                else { spread = .52F; height = -.56F + .04F * kick; depth = -.36F; pitch = -74 + 6 * kick; yaw = 5; }
            }
            case QUAKE_TUNE, QUAKE_CLENCH -> {
                float pull = pose == ArmPose.QUAKE_CLENCH ? Beats.move(age, 0, 1.4F, Ease.SNAP) : 0;
                float tremble = pose == ArmPose.QUAKE_TUNE ? Mth.sin(time * 4.3F) * .008F : 0;
                // Each pulse rocks both hands; closing the hand wrenches it back and down, and lets go of the wrist.
                float rock = pose == ArmPose.QUAKE_TUNE ? QuakeMotion.rock(age) : 0;
                if (main) { spread = .28F + tremble; height = -.38F - .12F * pull + .02F * rock + tremble;
                    depth = -.56F + .18F * pull + .05F * rock; pitch = -90 + 16 * pull + 5 * rock; yaw = 9 + 6 * pull; }
                else { spread = .16F + .36F * pull; height = -.5F - .08F * pull + .02F * rock; depth = -.44F + .08F * pull + .04F * rock;
                    pitch = -82 + 8 * pull; yaw = 26 - 22 * pull; }
            }
            case QUAKE_PUNCH_DOWN -> {
                // Up out of the corner, then straight down to the bottom edge of the view; the blow jars it, and it presses.
                float slam = Beats.move(age, QuakeMotion.RAISED, QuakeMotion.SLAM, Ease.DRIVE), jar = Beats.jolt(age, QuakeMotion.SLAM, 4);
                if (main) { spread = .32F - .04F * slam; height = -.16F - .24F * slam + .05F * jar; depth = -.42F - .1F * slam;
                    pitch = -42 - 68 * slam + 7 * jar; yaw = 6 * slam; }
                else { spread = .52F + .06F * slam; height = -.56F - .1F * slam; depth = -.36F; pitch = -76 - 20 * slam; yaw = 4; }
            }
            case QUAKE_PLUNGE -> {
                // Both fists raised high at the top corners as she falls, ready to hammer the landing.
                float draw = Beats.move(age, 0, 7, Ease.SMOOTH);
                spread = .44F - .04F * draw; height = -.16F + .02F * draw; depth = -.42F; pitch = -38 + 8 * draw; yaw = -4;
            }
            case QUAKE_UPHEAVAL -> {
                // Both palms swept up from below, the off hand a beat behind, then lowered as the line answers.
                float lift = main ? Beats.move(age, 0, QuakeMotion.SWEPT, Ease.SNAP) : Beats.move(age, .6F, QuakeMotion.SWEPT + .8F, Ease.SNAP);
                float ease = Beats.move(age, 4, 10, Ease.SMOOTH);
                spread = .44F + .06F * lift; height = -.66F + .44F * lift - .2F * ease; depth = -.46F;
                pitch = -96 + 62 * lift - 40 * ease; yaw = 4 - 10 * lift;
            }
            case QUAKE_BEAM -> {
                // Both palms driven out together, kicked back as it opens, then leaned into, with a slow push through it.
                float shake = Mth.sin(time * 4.3F) * .005F, kick = 1 - Beats.move(age, 1.2F, 7, Ease.SMOOTH);
                float push = Mth.sin((age - 7) * Mth.TWO_PI / 26) * Beats.move(age, 7, 11, Ease.SMOOTH);
                spread = .24F + shake; height = (main ? -.38F : -.4F) + .05F * kick + shake; depth = -.56F + .12F * kick + .02F * push;
                pitch = -89 + 12 * kick; yaw = 12;
            }
            // Palms thrust down and back: only the forearms show, in the bottom corners, pointing down.
            case QUAKE_FLY -> { spread = .44F; height = -.26F; depth = -.46F; pitch = -132; yaw = -8; }
            case QUAKE_RUMBLE -> {
                // Each palm presses down in turn, as her weight comes over it.
                float shake = Mth.sin(time * 4.3F) * .006F, roll14 = Mth.sin(age * Mth.TWO_PI / 14) * (main ? 1 : -1);
                spread = .48F + shake; height = -.42F - .04F * roll14 + shake; depth = -.42F; pitch = -102 - 8 * roll14; yaw = 4;
            }
            case QUAKE_AFTERSHOCK -> {
                // Both fists raised over the head, then hammered down to the bottom edge together.
                float slam = Beats.move(age, QuakeMotion.RAISED, QuakeMotion.SLAM, Ease.DRIVE), jar = Beats.jolt(age, QuakeMotion.SLAM, 4);
                spread = .36F - .06F * slam; height = Mth.lerp(slam, -.1F, -.4F) + .05F * jar; depth = -.42F - .1F * slam;
                pitch = Mth.lerp(slam, -34, -108) + 7 * jar; yaw = 6 * slam;
            }
            case QUAKE_FEEL -> {
                // A palm laid on the ground in front of her.
                float reach = smooth(age / 4);
                if (main) { spread = .3F; height = -.42F; depth = -.46F - .02F * reach; pitch = -90 - 18 * reach; yaw = 6; }
                else { spread = .54F; height = -.58F; depth = -.36F; pitch = -80; yaw = 4; }
            }
            case QUAKE_FRACTURED -> {
                // Both arms pulled in against her: the off hand holds the hurt one.
                float hurt = Mth.sin(time * 6.1F) * Mth.lerp(Beats.move(age, 3, 34, Ease.SMOOTH), .016F, .004F);
                if (main) { spread = .18F + hurt; height = -.6F + hurt; depth = -.32F; pitch = -66; yaw = 36; }
                else { spread = .28F - hurt; height = -.68F - hurt; depth = -.32F; pitch = -60; yaw = 24; }
            }
            case QUAKE_UPPERCUT -> {
                // Drawn down low as she coils, then driven straight up beside the crosshair as the column bursts.
                float coil = Beats.move(age, 0, QuakeMotion.COILED, Ease.SMOOTH);
                float rise = Beats.move(age, QuakeMotion.COILED + .4F, QuakeMotion.STRUCK, Ease.DRIVE);
                float ease = Beats.move(age, QuakeMotion.STRUCK + 2, QuakeMotion.STRUCK + 7, Ease.SMOOTH);
                if (main) { spread = .34F - .06F * rise; height = Mth.lerp(rise, -.62F - .22F * coil, -.56F + .08F * ease);
                    depth = -.46F; pitch = Mth.lerp(rise, -74 + 10 * coil, -18 - 54 * ease); yaw = 6; }
                else { spread = .44F + .12F * rise; height = -.48F - .14F * rise; depth = -.42F; pitch = -82 - 20 * rise; yaw = 6; }
            }
            case QUAKE_TRACE -> {
                // A hand trailing along the ground, swept across in front of her as the fault is written.
                float sweep = Beats.move(age, 0, QuakeMotion.WRITTEN, Ease.SMOOTH);
                if (main) { spread = Mth.lerp(sweep, .48F, .08F); height = -.42F; depth = -.48F; pitch = -106; yaw = Mth.lerp(sweep, -8, 14); }
                else { spread = .54F; height = -.58F; depth = -.36F; pitch = -80; yaw = 4; }
            }
            case QUAKE_SHELL -> {
                // Crossed at the chest, then flung out to the sides of the view, palms open.
                float fling = Beats.move(age, QuakeMotion.CROSSED, QuakeMotion.FLUNG, Ease.SNAP);
                spread = Mth.lerp(fling, .12F, .56F); height = -.44F + (main ? .04F : -.02F) * fling; depth = Mth.lerp(fling, -.4F, -.42F);
                pitch = -84 + 6 * fling; yaw = Mth.lerp(fling, 42, -26);
            }
            case QUAKE_BRACE -> {
                // Forearms crossed in front of her, below the crosshair.
                spread = .12F; height = main ? -.38F : -.42F; depth = -.4F; pitch = -74; yaw = 46;
            }
            case QUAKE_RELEASE -> {
                // Out of the brace, both palms driven straight out, then thrown up by what they let go.
                float kick = Beats.move(age, QuakeMotion.THRUST, QuakeMotion.KNOCKED + .4F, Ease.SNAP)
                        - .8F * Beats.move(age, QuakeMotion.KNOCKED + .4F, 8, Ease.SMOOTH);
                spread = .28F + .06F * kick; height = -.4F + .1F * kick; depth = -.58F + .22F * kick; pitch = -89 + 26 * kick; yaw = 11 - 8 * kick;
            }
            case QUAKE_RECOIL -> {
                // Both palms out along the aim, kicked up hard by the blast, then lowered as she lands.
                float kick = Beats.move(age, 0, 1.5F, Ease.SNAP) - .8F * Beats.move(age, 3, 8, Ease.SMOOTH);
                spread = .28F + .08F * kick; height = -.4F + .14F * kick; depth = -.58F + .26F * kick; pitch = -89 + 34 * kick; yaw = 11 - 8 * kick;
            }
            case QUAKE_AWAKEN -> {
                // Her hands come up into view and shake harder and harder; they are flung out of sight, then rise again.
                float build = Beats.move(age, 0, QuakeMotion.AWAKENED, Ease.DRIVE), raise = Beats.move(age, 0, 8, Ease.SMOOTH);
                float fling = Beats.move(age, QuakeMotion.AWAKENED, QuakeMotion.AWAKENED + 2.5F, Ease.SNAP);
                float look = Beats.move(age, QuakeMotion.AWAKENED + 6, QuakeMotion.AWAKENED + 15, Ease.SMOOTH);
                float tremor = Mth.sin(time * 4.3F) * (.002F + .014F * build) * (1 - fling);
                float shown = raise * (1 - fling) + look;
                // Each hand on its own side of the view, palm toward her: they never cross the middle.
                spread = .42F + .2F * fling * (1 - look) + tremor; height = -.78F + .34F * shown + tremor; depth = -.46F;
                pitch = -62 - 26 * shown; yaw = 2; roll = side * 24 * shown;
            }
            case QUAKE_DASH -> {
                // Palms flung down and back past the bottom corners.
                float fling = smooth(age / 2);
                spread = .42F + .1F * fling; height = -.42F - .08F * fling; depth = -.42F + .04F * fling; pitch = -90 - 46 * fling; yaw = -10 * fling;
            }
            case QUAKE_TOUCH -> {
                // A flat palm held out toward the target, just below the crosshair.
                float reach = smooth(age / 3);
                if (main) { spread = .28F; height = -.4F; depth = -.42F - .14F * reach; pitch = -90; yaw = 10; }
                else { spread = .52F; height = -.56F; depth = -.36F; pitch = -74; yaw = 5; }
            }
            case QUAKE_ROOT -> {
                // Both hands low at the corners for balance, pressed down as the foot lands.
                float stomp = Beats.move(age, QuakeMotion.LIFTED, QuakeMotion.STOMPED, Ease.DRIVE), jar = Beats.jolt(age, QuakeMotion.STOMPED, 5);
                spread = .5F; height = (main ? -.42F : -.4F) - .06F * stomp - .05F * jar; depth = -.44F;
                pitch = -92 - 10 * stomp; yaw = -4;
            }
            // Regeneration: the giving hand stays below the crosshair, everything else at the edges.
            case REGEN_MEND -> {
                float flex = smooth((age - 6) / 4);
                spread = Mth.lerp(flex, .15F, .6F); height = Mth.lerp(flex, -.55F, -.6F); pitch = -60 + 10 * flex; yaw = Mth.lerp(flex, 40, -25);
            }
            case REGEN_OFFER, REGEN_STREAM -> {
                float tremble = pose == ArmPose.REGEN_STREAM ? Mth.sin(time * 4.1F) * .006F : 0;
                if (main) { spread = .32F + tremble; height = -.42F + tremble; depth = -.48F; pitch = -88; roll = side * 70; }
                else { spread = .2F; height = -.5F; depth = -.42F; pitch = -80; yaw = 30; }
            }
            case REGEN_BRACE -> { spread = .62F; height = -.66F; pitch = -50; yaw = -25; }
            case REGEN_LEAP -> { spread = .55F; height = -.05F; pitch = -20; yaw = -20; }
            case REGEN_LAND -> {
                float slam = Beats.move(age, -.8F, 1, Ease.SNAP);
                spread = .45F; height = Mth.lerp(slam, -.1F, -.75F); pitch = Mth.lerp(slam, -30, -140);
            }
            case REGEN_EMBRACE -> { spread = .66F; height = -.42F; depth = -.42F; pitch = -88; yaw = -35; }
            case REGEN_PAYBACK -> {
                float fling = Beats.move(age, RegenMotion.PULLED, RegenMotion.FLUNG, Ease.SNAP);
                spread = Mth.lerp(fling, .12F, .7F); height = -.42F; pitch = -88; yaw = Mth.lerp(fling, 45, -45); roll = -side * 70 * fling;
            }
            case REGEN_INJECT -> {
                float drive = smooth(age / 3);
                if (main) { spread = .28F; height = -.42F; depth = -.35F - .2F * drive; pitch = -92; roll = -side * 30; }
                else { spread = .58F; height = -.62F; pitch = -50; }
            }
            case REGEN_FLING -> {
                float sweep = smooth(age / 3);
                if (main) { spread = Mth.lerp(sweep, .05F, .6F); height = -.36F; pitch = -90; yaw = Mth.lerp(sweep, 40, -30); roll = -side * 40; }
                else { spread = .58F; height = -.62F; pitch = -50; }
            }
            case REGEN_DRAW -> {
                float pull = smooth((age - 2) / 8);
                if (main) { spread = Mth.lerp(pull, .3F, .15F); height = -.42F; depth = Mth.lerp(pull, -.55F, -.3F); pitch = -90; roll = -side * 70; }
                else { spread = .58F; height = -.62F; pitch = -50; }
            }
            case REGEN_PUMP -> {
                float shake = Mth.sin(time * 4.1F) * .008F;
                spread = .6F + shake; height = -.2F + shake; pitch = -40; yaw = -30;
            }
            case REGEN_HARDEN -> {
                float shake = Mth.sin(time * 4.1F) * .008F;
                spread = .6F + shake; height = -.66F; pitch = -50;
            }
            case REGEN_RISE -> {
                if (main) { spread = .35F; height = -.7F; pitch = -140; }
                else { spread = .6F; height = -.2F; pitch = -40; yaw = -20; }
            }
            case REGEN_COMPRESS -> {
                float pump = Mth.abs(Mth.sin(time * .9F)) * .05F;
                spread = .14F; height = -.55F + pump; depth = -.42F; pitch = -120; yaw = 30;
            }
            case REGEN_HAYMAKER -> {
                // Through the middle of the view on the press, from the outside edge.
                float swing = Beats.move(age, -.8F, RegenMotion.ARRIVED, Ease.DRIVE) * (1 - Beats.move(age, 6, 10, Ease.SMOOTH));
                if (main) { spread = .55F - .4F * swing; height = -.4F + .05F * swing; depth = -.25F - .2F * swing;
                    yaw = -10 + 50 * swing; roll = side * (4 - 40 * swing); pitch = -80; }
                else { spread = .47F; height = -.48F; pitch = -74; yaw = 10; roll = side * 10; }
            }
            case REGEN_HEADBUTT, REGEN_TACKLE -> {
                float on = Beats.move(age, 0, pose == ArmPose.REGEN_HEADBUTT ? RegenMotion.BUTTED : 1.5F, Ease.SNAP)
                        * (1 - Beats.move(age, 6, 11, Ease.SMOOTH));
                spread = .5F; height = -.45F - .2F * on; pitch = -82 + 30 * on; yaw = 5 - 15 * on;
            }
            case REGEN_GUARD -> {
                float on = Beats.move(age, 0, 1.5F, Ease.SNAP);
                spread = .43F - .3F * on; height = -.4F + .12F * on; depth = -.3F - .05F * on;
                pitch = -82 + 10 * on; yaw = 5 + 40 * on; roll = side * (4 - 70 * on);
            }
            case REGEN_AWAKEN -> {
                // Low in the view while she is doubled over; flung out of it as the wound closes; back low at the edges.
                float open = Beats.move(age, RegenMotion.AWAKENED, RegenMotion.AWAKENED + 3, Ease.SNAP);
                float back = Beats.move(age, RegenMotion.AWAKENED + 10, RegenMotion.AWAKENED + 25, Ease.SMOOTH);
                if (main && open == 0) { spread = .22F; height = -.72F; depth = -.32F; pitch = -60; yaw = 38; }
                else { spread = Mth.lerp(back, .85F, .62F); height = Mth.lerp(back, -.55F, -.66F); pitch = Mth.lerp(back, -30, -50); yaw = Mth.lerp(back, -45, -25); }
                if (!main && open == 0) { spread = .6F; height = -.85F; pitch = -50; yaw = 0; }
            }
            case REGEN_DEFY -> { spread = .65F; height = -.5F; pitch = -80; yaw = -40; roll = -side * 70; }
            // Telepathy: hands go to the temples at the top corners and gestures stay low or at the edges, so the
            // crosshair (and the mind being read) is never covered.
            case TELE_READ -> {
                float lift = Beats.move(age, 0, TeleMotion.LIFTED, Ease.SMOOTH), tremble = Mth.sin(time * 2.1F) * .004F;
                if (main) { spread = .5F; height = Mth.lerp(lift, -.42F, -.13F) + tremble; depth = -.32F; pitch = Mth.lerp(lift, -90, -28); yaw = -22 * lift; }
                else { spread = .34F; height = -.46F; depth = -.4F - .1F * lift; pitch = -88; yaw = 6; }
            }
            case TELE_SUGGEST -> {
                float press = Beats.move(age, TeleMotion.PRESSING, TeleMotion.PRESSED, Ease.SMOOTH);
                if (main) { spread = .36F; height = -.4F - .09F * press; depth = -.46F; pitch = -96 + 20 * press; yaw = 6; roll = -side * 12; }
                else { spread = .56F; height = -.64F; pitch = -50; }
            }
            case TELE_LINK -> {
                float open = Beats.move(age, TeleMotion.OPENING, TeleMotion.OPENED, Ease.SMOOTH);
                spread = .5F + .14F * open; height = Mth.lerp(open, -.13F, -.45F); depth = -.32F;
                pitch = Mth.lerp(open, -28, -72); yaw = Mth.lerp(open, -22, -42);
            }
            case TELE_PUPPET -> {
                float raise = Beats.move(age, 0, TeleMotion.LIFTED, Ease.SMOOTH), twitch = Mth.sin(time * 1.7F + (main ? 0 : 1.5F)) * .012F;
                spread = main ? .4F : .5F; height = -.42F + .14F * raise + twitch; depth = -.46F;
                pitch = -90 - 14 * raise + twitch * 300; yaw = main ? 4 : -6;
            }
            case TELE_NIGHTMARE -> {
                float draw = Beats.move(age, 0, TeleMotion.DRAWN, Ease.SMOOTH), fling = Beats.move(age, TeleMotion.DRAWN, TeleMotion.FLUNG, Ease.SNAP);
                if (main) { spread = .3F + .12F * fling; height = -.2F - .28F * draw + .12F * fling; depth = -.3F - .25F * fling;
                    pitch = Mth.lerp(fling, -40 - 40 * draw, -95); yaw = 14 * (1 - fling); }
                else { spread = .56F; height = -.64F; pitch = -50; }
            }
            case TELE_COMMAND -> {
                float raise = Beats.move(age, 0, TeleMotion.POINTING - .5F, Ease.SMOOTH), snap = Beats.move(age, TeleMotion.POINTING, TeleMotion.POINTED, Ease.SNAP);
                if (main) { spread = .38F + .12F * raise - .16F * snap; height = -.42F + .26F * raise - .2F * snap;
                    depth = -.32F - .22F * snap; pitch = -90 + 48 * raise - 50 * snap; yaw = 12 * snap; }
                else { spread = .56F; height = -.62F; pitch = -50; }
            }
            case TELE_LISTEN -> {
                float lift = Beats.move(age, 0, TeleMotion.LIFTED, Ease.SMOOTH), breath = Mth.sin(time * .3F) * .005F;
                spread = .52F; height = Mth.lerp(lift, -.42F, -.11F) + breath; depth = -.3F; pitch = Mth.lerp(lift, -90, -24); yaw = -26 * lift;
            }
            case TELE_WEAVE -> {
                float turn = age * .45F + (main ? 0 : Mth.PI);
                spread = .3F + Mth.cos(turn) * .05F; height = -.5F + Mth.sin(turn) * .05F; depth = -.4F; pitch = -80 + Mth.sin(turn) * 8; yaw = 15;
            }
            case TELE_PERSUADE -> {
                float reach = Beats.move(age, 0, TeleMotion.REACHED, Ease.SMOOTH), sway = Mth.sin(time * .2F) * .006F;
                if (main) { spread = .32F; height = -.4F + sway; depth = -.4F - .1F * reach; pitch = -92; roll = -side * 22 * reach; }
                else { spread = .2F; height = -.62F; depth = -.3F; pitch = -40; yaw = 40; }
            }
            case TELE_MEMORY -> {
                float sweep = Beats.move(age, 0, TeleMotion.SWEPT, Ease.SMOOTH);
                if (main) { spread = Mth.lerp(sweep, .5F, .08F); height = -.36F; depth = -.42F; pitch = -88; yaw = Mth.lerp(sweep, -10, 30); roll = -side * 30; }
                else { spread = .56F; height = -.64F; pitch = -50; }
            }
            case TELE_HIVE -> {
                float raise = Beats.move(age, 0, TeleMotion.RAISED, Ease.SMOOTH), open = Beats.move(age, TeleMotion.OPENING, TeleMotion.OPENED, Ease.SMOOTH);
                spread = .4F + .25F * open; height = -.42F + .12F * raise - .08F * open; depth = -.38F; pitch = -80 - 10 * raise; yaw = -38 * open; roll = side * 50 * raise;
            }
            case TELE_AWAKEN -> {
                // At both temples, up past the top corners, shaking; then flung low and wide out of the view as it breaks
                // through (Sonic's awakening's path, which leaves no sliver).
                float cover = Beats.move(age, 0, TeleMotion.LIFTED, Ease.SMOOTH);
                float open = Beats.move(age, TeleMotion.AWAKENED, TeleMotion.AWAKENED + 2, Ease.SNAP);
                float shake = age < TeleMotion.AWAKENED ? Mth.sin(time * 3.7F) * .01F * Beats.between(age, 0, TeleMotion.AWAKENED) : 0;
                spread = Mth.lerp(open, .5F + .32F * cover, .8F) + shake; height = Mth.lerp(open, -.6F + .5F * cover, -.75F) + shake;
                depth = -.3F; pitch = Mth.lerp(open, -70 - 90 * cover, -40); yaw = Mth.lerp(open, 10 * cover, -40);
            }
            case SONIC_AWAKEN -> {
                // Up past the top corners to her ears, shaking; flung low and wide out of the view by the scream.
                float cover = Beats.move(age, 0, 6, Ease.SMOOTH), open = Beats.move(age, SonicMotion.AWAKENED, SonicMotion.AWAKENED + 1.5F, Ease.SNAP);
                float shake = age < SonicMotion.AWAKENED ? Mth.sin(time * 3.7F) * .012F * Beats.between(age, 0, SonicMotion.AWAKENED) : 0;
                spread = Mth.lerp(open, .5F + .32F * cover, .8F) + shake; height = Mth.lerp(open, -.6F + .5F * cover, -.75F) + shake;
                depth = -.3F; pitch = Mth.lerp(open, -70 - 90 * cover, -40); yaw = Mth.lerp(open, 10 * cover, -40);
            }
            case SONIC_SING -> {
                // Arms opened in song, swaying with her weight; opened outward, not swung by a roll.
                float open = Beats.move(age, 0, 5, Ease.SMOOTH), sway = (float) Beats.wave(age, SonicMotion.SWAY, .01);
                spread = .4F + .18F * open + sway; height = -.42F - .08F * open; depth = -.38F; pitch = -90 + 14 * open; yaw = -22 * open;
            }
            default -> { }
        }
        stack.translate(side * spread, height, depth);
        stack.mulPose(Axis.YP.rotationDegrees(side * yaw));
        stack.mulPose(Axis.XP.rotationDegrees(pitch));
        if (roll != 0) stack.mulPose(Axis.ZP.rotationDegrees(roll));
    }

    private static void flight(PoseStack stack, float side, ArmPose pose, float age) {
        float spread = .42F, height = -.42F, depth = -.42F, pitch = -91, yaw = 5, roll = 6;
        var player = net.minecraft.client.Minecraft.getInstance().player;
        boolean main = player == null || (side > 0) == (player.getMainArm() == HumanoidArm.RIGHT);
        switch (pose) {
            case FLIGHT_LAND -> {
                // Both hands thrown down by the landing, then back up.
                float land = 1 - Beats.move(age, FlightMotion.RISING, FlightMotion.RISEN, Ease.SMOOTH);
                spread = .5F; height = -.42F - .3F * land - (main ? .08F : 0) * land; pitch = -91 + 30 * land; yaw = -10 * land; roll = 0;
            }
            case FLIGHT_CALL -> {
                // The main hand on the spot; the other raised above the view, brought down beside it as the column slams.
                float point = Beats.move(age, -.8F, FlightMotion.POINTED, Ease.SNAP), slam = Beats.move(age, FlightMotion.CALLED - 3, FlightMotion.CALLED, Ease.DRIVE);
                if (main) { spread = .3F; height = -.38F; depth = -.4F - .15F * point; pitch = -90; yaw = 8; roll = 0; }
                else { spread = .66F - .36F * slam; height = Mth.lerp(slam, -.05F, -.4F); depth = -.3F - .2F * slam; pitch = Mth.lerp(slam, -165, -95); yaw = 0; roll = 0; }
            }
            case FLIGHT_LIFT -> {
                // Up and out past the top of the view: raised arms seen from below only fill the screen with sleeves.
                float raise = Beats.move(age, 0, 5, Ease.SMOOTH);
                spread = .42F + .24F * raise; height = -.42F + .37F * raise; depth = -.42F + .12F * raise; pitch = -91 - 74 * raise; yaw = 5; roll = 0;
            }
            case FLIGHT_UPPERCUT -> {
                float rise = Beats.move(age, -.4F, FlightMotion.STRUCK, Ease.DRIVE);
                if (main) { spread = .28F; height = Mth.lerp(rise, -.8F, -.1F); pitch = Mth.lerp(rise, -50, -150); yaw = 8; roll = 0; }
                else { spread = .55F; height = -.6F; pitch = -60; yaw = -10; roll = 0; }
            }
            case FLIGHT_AWAKEN -> {
                // Out of sight in the crouch (one hand is on the ground), braced forward as she launches.
                float go = Beats.move(age, FlightMotion.AWAKENED, FlightMotion.AWAKENED + 4, Ease.SMOOTH);
                height = Mth.lerp(go, -1.05F, -.42F); pitch = Mth.lerp(go, -60, -91);
            }
            case FLIGHT_COIL -> {
                float draw = Beats.move(age, 0, FlightMotion.COILED, Ease.SMOOTH);
                spread = .46F - draw * .17F;
                depth += .14F * draw;
                pitch += 28 * draw;
                yaw -= 26 * draw;
                roll += 18 * draw;
            }
            case FLIGHT_BRACE -> {
                float thrust = Beats.move(age, 0, FlightMotion.BRACED, Ease.SNAP);
                depth -= .21F * thrust;
                height += .07F * thrust;
            }
            case FLIGHT_ROLL -> {
                float tuck = Mth.sin(Mth.PI * Beats.between(age, 0, FlightMotion.ROLL));
                spread -= .12F * tuck;
                depth += .12F * tuck;
                yaw -= 32 * tuck;
                roll += 22 * tuck;
            }
            case FLIGHT_CLAP -> {
                // Wide at the edges, meeting in the middle (it used to turn the hands outward as they closed).
                float close = Beats.move(age, 0, FlightMotion.CLAPPED, Ease.SMOOTH);
                spread = .6F - .3F * close;
                depth -= .13F * close;
                yaw = -22 + 36 * close;
            }
            case FLIGHT_CAST -> {
                float sweep = Mth.sin(Mth.PI * Beats.between(age, 0, FlightMotion.CAST));
                depth -= .19F * sweep;
                yaw = 24 - 31 * sweep;
            }
            default -> { }
        }
        stack.translate(side * spread, height, depth);
        stack.mulPose(Axis.YP.rotationDegrees(side * yaw));
        stack.mulPose(Axis.XP.rotationDegrees(pitch));
        stack.mulPose(Axis.ZP.rotationDegrees(side * roll));
    }

    private static void cryo(PoseStack stack, float side, ArmPose pose, float age) {
        float spread = .46F, height = -.48F, depth = -.42F, pitch = -85, yaw = side * 9, roll = side * 5;
        switch (pose) {
            case CRYO_LANCE -> {
                float draw=smooth(age/CryoMotion.DRAWN),release=Beats.move(age,CryoMotion.THROWN-1,CryoMotion.THROWN+.5F,Ease.DRIVE);
                spread=side>0?.43F+.1F*draw:.29F;
                height=side>0?-.36F: -.48F;
                depth=side>0?-.32F+.18F*draw-.37F*release:-.58F;
                pitch=side>0?-65-20*release:-92;
                yaw=side*(side>0?20*draw-28*release:-10);roll=side>0?13-19*release:-8;
            }
            case CRYO_GUARD -> {
                float fold=smooth(age/8F),open=smooth((age-8)/8F);
                spread=.48F-.22F*fold+.14F*open;depth=-.34F-.12F*open;
                height=-.43F;pitch=-70-13*open;yaw=side*(-28*fold+38*open);roll=side*(16-8*open);
            }
            case CRYO_SNAP -> {
                float pull=smooth(age/4F),snap=smooth((age-4)/4F);
                spread=.4F+.15F*snap;height=-.32F-.3F*snap;
                depth=-.32F+.06F*pull-.22F*snap;pitch=-64-66*snap;roll=side*(8+19*snap);
            }
            case CRYO_LOOM -> {
                float weave=(float)Math.sin(age*.45+side*Math.PI/2);
                spread=.41F+weave*.07F;height=-.48F+weave*.04F;depth=-.46F-weave*.09F;
                pitch=-111+weave*12;yaw=side*(16+weave*9);roll=side*(10+weave*9);
            }
            case CRYO_SHELTER -> {
                float cradle=smooth(age/12F);spread=.54F-cradle*.19F;height=-.53F+cradle*.1F;
                depth=-.45F;pitch=-113+cradle*24;yaw=side*(24-cradle*18);roll=side*(18-cradle*8);
            }
            case CRYO_STARS -> {
                float spreadStars=smooth(age/14F);float turn=(float)Math.sin(age*.2)*3;
                spread=.29F+.31F*spreadStars;height=-.4F+.1F*spreadStars;
                depth=-.49F;pitch=-80+turn;yaw=side*(-15+45*spreadStars);roll=side*(7+24*spreadStars);
            }
            case CRYO_WEAVE -> {
                float brace = smooth(age / 3F);
                float tremor = (float) Math.sin(age * .72 + side * 1.5);
                spread = .43F - brace * .03F;
                height = -.49F + brace * .10F + tremor * .01F;
                depth = -.39F - brace * .15F;
                pitch = -101 + brace * 11 + tremor * 1.5F;
                yaw = side * 5;
                roll = side * 8;
            }
            case CRYO_SCULPT -> {
                float lift = smooth(age / 18F);
                height = -.58F + lift * .13F; spread = .35F + lift * .25F;
                pitch = -120 + lift * 40; yaw = side * (-8 + lift * 30);
            }
            case CRYO_PRISON -> {
                float close = smooth(age / 14F);
                spread = .58F - close * .18F; depth = -.49F;
                pitch = -92 + close * 10; yaw = side * (20 - close * 12);
            }
            case CRYO_SHATTER -> {
                float snap = Beats.move(age, -.8F, CryoMotion.ARRIVED, Ease.SNAP), recover = smooth((age - 5) / 7F);
                spread = .36F + snap * .28F - recover * .12F;
                depth -= snap * .12F - recover * .1F; roll = side * (5 + snap * 22 - recover * 16);
            }
            case CRYO_WHITEOUT -> {
                float rise = smooth(age / CryoMotion.ROSE);
                spread = .44F + rise * .2F; height += rise * .10F;
                pitch = -88 + rise * 20; yaw = side * (8 + rise * 15);
            }
            case CRYO_GROUND -> {
                // Both hands go below the view: one on the ice, one out by the knee.
                float on = Beats.move(age, -.8F, 1.5F, Ease.SNAP) * (1 - Beats.move(age, 10, 14, Ease.SMOOTH));
                height = Mth.lerp(on, -.48F, -1.05F); pitch = Mth.lerp(on, -85, -65);
            }
            case CRYO_AWAKEN -> {
                // Hugged to her below the view while the cold climbs, then flung wide out of it.
                float go = Beats.move(age, CryoMotion.AWAKENED, CryoMotion.AWAKENED + 2, Ease.SNAP);
                // Out under the bottom edge the whole way, so no sliver crosses the view (eased up, one still did).
                spread = Mth.lerp(go, .3F, .82F); height = -1.05F; pitch = -65;
                yaw = side * Mth.lerp(go, 20, -42); roll = side * 5;
            }
            case CRYO_SURF -> {
                height = side > 0 ? -.52F : -.42F; spread = side > 0 ? .4F : .62F;
                depth = side > 0 ? -.55F : -.35F; pitch = side > 0 ? -112 : -80;
                roll = side * 20;
            }
            default -> { }
        }
        stack.translate(side * spread, height, depth);
        stack.mulPose(Axis.YP.rotationDegrees(yaw));
        stack.mulPose(Axis.XP.rotationDegrees(pitch));
        stack.mulPose(Axis.ZP.rotationDegrees(roll));
    }

    /** Invisibility's force fields: the hands hold up a lens, thrust it, sweep out a span, seal and crush a bubble. */
    private static void force(PoseStack stack, float side, ArmPose pose, float age) {
        float spread = .36F, height = -.42F, depth = -.4F, yaw = side * -4, pitch = -88, roll = side * 12;
        switch (pose) {
            case FORCE_SHIELD -> {
                float open = smooth(age / 4F);
                spread = .3F + .06F * open; depth = -.38F - .08F * open; yaw = side * (-2 - 6 * open); roll = side * (10 + 18 * open);
                height += Mth.sin(age * .2F) * .01F;
            }
            case FORCE_PUSH -> {
                float draw = smooth(age / 2F) * (1 - smooth((age - 2) / 2F)), recover = smooth((age - 6) / 6F);
                spread = .32F; depth = -.5F + .22F * draw + .1F * recover; pitch = -92 + 14 * draw + 8 * recover; roll = side * 20;
            }
            case FORCE_BUILD -> {
                float sweep = smooth(age / 10F);
                spread = .5F - .12F * sweep; height = -.62F + .2F * sweep; pitch = -58 - 30 * sweep; yaw = side * (10 - 14 * sweep);
            }
            case FORCE_BUBBLE -> {
                float open = smooth(age / 6F);
                if (side > 0) { spread = .3F; height = -.38F; depth = -.46F - .06F * open; pitch = -90; roll = side * (8 + 20 * open); }
                else { spread = .52F; height = -.6F; depth = -.3F; pitch = -66; yaw = side * 6; }
            }
            case FORCE_CRUSH -> {
                float close = smooth(age / 8F), shake = Mth.sin(age * 2.1F) * .006F * close;
                spread = .38F - .12F * close + shake; yaw = side * (-6 - 14 * close); roll = side * (12 + 30 * close); depth = -.44F;
            }
            case FORCE_GROUND -> {
                // Both hands go below the view: one on the floor, one tucked across the chest.
                float on = Beats.move(age, -.8F, 1.5F, Ease.SNAP) * (1 - Beats.move(age, 10, 14, Ease.SMOOTH));
                height = Mth.lerp(on, -.48F, -1.05F); pitch = Mth.lerp(on, -85, -65);
            }
            case FORCE_AWAKEN -> {
                // Crossed below the view while the field builds, then flung wide out of it (under the bottom edge the
                // whole way, so no sliver crosses the view).
                float go = Beats.move(age, com.jayptucker.heroesevolved.invisibility.ForceMotion.AWAKENED,
                        com.jayptucker.heroesevolved.invisibility.ForceMotion.AWAKENED + 2, Ease.SNAP);
                spread = Mth.lerp(go, .3F, .82F); height = -1.05F; depth = -.4F; pitch = -65;
                yaw = side * Mth.lerp(go, 20, -42); roll = side * 5;
            }
            case FORCE_NOVA -> {
                float gather = smooth(age / 12F), fling = smooth((age - 20) / 3F);
                spread = Mth.lerp(fling, .36F - .14F * gather, .64F);
                yaw = side * Mth.lerp(fling, -4 - 22 * gather, 34);
                pitch = Mth.lerp(fling, -88 + 8 * gather, -66);
                height = Mth.lerp(fling, -.42F - .04F * gather, -.34F);
            }
            default -> { }
        }
        stack.translate(side * spread, height, depth);
        stack.mulPose(Axis.YP.rotationDegrees(yaw));
        stack.mulPose(Axis.XP.rotationDegrees(pitch));
        stack.mulPose(Axis.ZP.rotationDegrees(roll));
    }

    private static void optical(PoseStack stack, float side, ArmPose pose, float age) {
        float open = smooth(age / (pose == ArmPose.OPTICAL_DISPERSE ? 9F : 16F));
        float spread = .36F + open * .26F;
        float height = -.48F + (float) Math.sin(open * Math.PI) * .035F;
        float yaw = side * (8 + open * 17);
        if (pose == ArmPose.OPTICAL_VEIL) {
            spread = .40F + open * .22F;
            height -= open * .06F;
        }
        if (pose == ArmPose.OPTICAL_DISPERSE) {
            spread = .28F + open * .42F;
            yaw = side * (-12 + open * 40);
        }
        stack.translate(side * spread, height, -.38F);
        stack.mulPose(Axis.YP.rotationDegrees(yaw));
        stack.mulPose(Axis.XP.rotationDegrees(-87 + open * 8));
        stack.mulPose(Axis.ZP.rotationDegrees(side * (4 + open * 12)));
    }

    private static void fire(PoseStack stack, float side, ArmPose pose, float age) {
        float spread = .43F, height = -.4F, depth = -.25F, pitch = -82, yaw = side * 5, roll = side * 4;
        switch (pose) {
            case FIRE_LASH -> {
                float wind = move(age, 0, PyroMotion.WOUND, Ease.SMOOTH), snap = move(age, PyroMotion.WOUND, PyroMotion.SNAPPED, Ease.SNAP),
                        recover = move(age, PyroMotion.LASH_RECOVERING, PyroMotion.LASH_RECOVERED, Ease.SMOOTH);
                spread += .16F * wind - .1F * snap;
                depth += .12F * wind - .35F * snap + .16F * recover;
                pitch += 24 * wind - 38 * snap + 20 * recover;
                yaw += side * (26 * wind - 34 * snap + 10 * recover);
                roll += side * 12 * wind;
            }
            case FIRE_FORGE -> {
                float gather = move(age, 0, PyroMotion.GATHERED, Ease.SMOOTH), pulse = (float) Math.sin(age * .3) * .012F;
                spread = .4F - gather * .035F;
                height = -.42F + gather * .04F + pulse;
                pitch = -65 - gather * 15;
                yaw = side * 18;
                roll = side * 12;
            }
            case FIRE_RELEASE -> {
                float thrust = move(age, 0, PyroMotion.DRIVEN, Ease.SNAP) * (1 - move(age, PyroMotion.HELD_OUT, PyroMotion.DRAWN, Ease.SMOOTH));
                depth -= thrust * .31F;
                pitch = -58 - thrust * 36;
                spread -= thrust * .055F;
            }
            case FIRE_BREATH -> {
                float pressure = (float) Math.sin(age * .85 + side) * .012F;
                depth -= .03F + pressure;
                height -= .04F;
                pitch = -65 + pressure * 160;
                yaw = side * 13;
            }
            case FIRE_SHEPHERD -> {
                float pull = .5F + .5F * (float) Math.sin(age * .3 + (side > 0 ? 0 : Math.PI));
                spread += .12F * (1 - pull);
                depth -= .18F * (1 - pull);
                pitch = -65 - 25 * (1 - pull);
                yaw = side * (8 + 20 * pull);
                roll = side * 12;
            }
            case FIRE_CAUTERIZE -> {
                float open = move(age, PyroMotion.BOWED, PyroMotion.SEALED, Ease.SMOOTH);
                spread = .44F + open * .23F;
                depth = -.4F - open * .03F;
                height = -.5F + open * .03F;
                pitch = -88 + open * 8;
                yaw = side * (6 + open * 12);
                roll = side * (12 + open * 15);
            }
            case FIRE_SUN -> {
                float lift = move(age, 0, PyroMotion.LIFTED, Ease.SMOOTH);
                height = -.45F + lift * .35F;
                spread += lift * .18F;
                pitch = -75 + lift * 45;
                yaw = side * 12;
                roll = side * (10 + lift * 8);
            }
            case FIRE_SWEEP -> {
                float sweep = move(age, 0, PyroMotion.SWEPT, Ease.SMOOTH);
                spread = .35F + sweep * .25F;
                height = -.55F + sweep * .16F;
                depth = -.18F - sweep * .17F;
                pitch = -125 + sweep * 40;
                yaw = side * (-15 + sweep * 38);
            }
            case FIRE_DIVE -> {
                float tuck = move(age, 0, PyroMotion.DIVE_TUCKED, Ease.SMOOTH), plunge = move(age, PyroMotion.PLUNGING, PyroMotion.PLUNGED, Ease.SNAP);
                spread = .44F - tuck * .15F + plunge * .22F;
                height = -.42F + tuck * .08F - plunge * .12F;
                depth = -.27F - tuck * .08F + plunge * .19F;
                pitch = -74 - tuck * 15 - plunge * 27;
                yaw = side * (9 + tuck * 18 - plunge * 22);
            }
            case FIRE_RISE -> {
                // Thrown up past the top of the view with the bird, then eased down.
                float up = move(age, 0, PyroMotion.RISEN_UP, Ease.SNAP) * (1 - .45F * move(age, PyroMotion.RISE_HOLD, PyroMotion.RISE_DOWN, Ease.SMOOTH));
                spread = .43F + .12F * up; height = -.4F + .4F * up; pitch = -82 + 50 * up; roll = side * (4 + 8 * up);
            }
            case FIRE_AWAKEN -> {
                // Fists low at the belly, shaking; flung out past the top corners as the fire breaks out.
                float shake = (float) Math.sin(age * 2.4) * .012F * Beats.between(age, 0, PyroMotion.AWAKENED);
                float open = move(age, PyroMotion.AWAKENED, PyroMotion.AWAKE_OPEN, Ease.SNAP)
                        * (1 - .5F * move(age, PyroMotion.AWAKE_HELD, PyroMotion.AWAKE_SETTLED, Ease.SMOOTH));
                spread = Mth.lerp(open, .26F, .7F) + shake; height = Mth.lerp(open, -.6F, -.22F) + shake;
                depth = -.38F; pitch = Mth.lerp(open, -70, -115); yaw = -side * 25 * open; roll = side * 6;
            }
            default -> { }
        }
        stack.translate(side * spread, height, depth);
        stack.mulPose(Axis.YP.rotationDegrees(yaw));
        stack.mulPose(Axis.XP.rotationDegrees(pitch));
        stack.mulPose(Axis.ZP.rotationDegrees(roll));
    }

    /**
     * Firebending in first person. A punching fist drives in toward the crosshair and back while the other stays
     * raised at the edge of the view; kicks swing the arms for balance; a sweep plants both hands low; a dodge throws
     * the arms wide; a backflip flings them up out of sight.
     */
    private static void firebend(PoseStack stack, float side, boolean main, ArmPose pose, float age) {
        float spread = .43F, height = -.4F, depth = -.25F, pitch = -82, yaw = side * 5, roll = side * 4;
        switch (pose) {
            case FIRE_JAB, FIRE_CROSS -> {
                boolean striking = main == (pose == ArmPose.FIRE_CROSS);
                float punch = move(age, 0, PyroMotion.PUNCHED, Ease.SNAP) * (1 - move(age, PyroMotion.RETURNING, PyroMotion.RETURNED, Ease.SMOOTH));
                if (striking) {
                    spread = .4F - .2F * punch;
                    height = -.42F + .08F * punch;
                    depth = -.22F - .38F * punch;
                    pitch = -78 - 10 * punch;
                    yaw = side * (6 + 12 * punch);
                } else {
                    // The guard stays low at the edge of the view, out of the line of fire.
                    spread = .47F;
                    height = -.5F;
                    depth = -.27F;
                    pitch = -76;
                    yaw = side * 10;
                    roll = side * 10;
                }
            }
            case FIRE_KICK -> {
                float swing = (float) Math.sin(Math.PI * Math.clamp(age / 10F, 0, 1));
                if (main) {
                    spread = .5F + .18F * swing;
                    height = -.45F - .2F * swing;
                    pitch = -82 + 38 * swing;
                    yaw = side * (5 - 18 * swing);
                } else {
                    spread = .4F - .12F * swing;
                    height = -.38F + .04F * swing;
                    depth = -.3F;
                    yaw = side * (5 + 24 * swing);
                    roll = side * 10;
                }
            }
            case FIRE_SWEEP_KICK -> {
                float plant = smooth(age / 2F) * (1 - smooth((age - 10) / 4F));
                spread = .42F + .06F * plant;
                height = -.4F - .24F * plant;
                depth = -.25F - .08F * plant;
                pitch = -82 - 45 * plant;
                yaw = side * (5 + 6 * plant);
            }
            case FIRE_STEP -> {
                float wide = smooth(age / 1.5F) * (1 - smooth((age - 5) / 5F));
                spread = .43F + .25F * wide;
                height = -.4F - .04F * wide;
                pitch = -82 + 22 * wide;
                yaw = side * (5 - 30 * wide);
                roll = side * (4 + 20 * wide);
            }
            case FIRE_FLIP -> {
                float up = smooth(age / 2.5F) * (1 - smooth((age - 9) / 4F));
                height = -.4F + .55F * up;
                spread = .43F + .1F * up;
                pitch = -82 + 55 * up;
                roll = side * (4 + 10 * up);
            }
            case FIRE_PALM -> {
                // Dragon Coil's landing: the rear palm thrust in at the crosshair, the lead fist pulled down to the hip.
                float thrust = smooth(age / 2F) * (1 - smooth((age - 11) / 4F));
                if (main) {
                    spread = .4F - .22F * thrust;
                    height = -.42F + .1F * thrust;
                    depth = -.25F - .35F * thrust;
                    pitch = -80 - 8 * thrust;
                    yaw = side * (6 + 14 * thrust);
                    roll = side * (4 - 30 * thrust);
                } else {
                    spread = .5F;
                    height = -.4F - .28F * thrust;
                    depth = -.2F;
                    pitch = -82 - 30 * thrust;
                    yaw = side * 12;
                    roll = side * 12;
                }
            }
            default -> { }
        }
        stack.translate(side * spread, height, depth);
        stack.mulPose(Axis.YP.rotationDegrees(yaw));
        stack.mulPose(Axis.XP.rotationDegrees(pitch));
        stack.mulPose(Axis.ZP.rotationDegrees(roll));
    }

    /**
     * Electrokinesis's style in first person. A spark jab snaps in toward the crosshair with the fingers opening, the
     * guard held high at the edge of the view; the clap swings both hands in from the sides to meet just below the
     * crosshair; the slam drives the main hand down out of the bottom of the view; dodges fling both arms away.
     */
    private static void lightningStyle(PoseStack stack, float side, boolean main, ArmPose pose, float age) {
        float spread = .43F, height = -.4F, depth = -.25F, pitch = -82, yaw = side * 5, roll = side * 4;
        switch (pose) {
            case ELECTRO_JAB, ELECTRO_CROSS -> {
                boolean striking = main == (pose == ArmPose.ELECTRO_CROSS);
                float punch = smooth(age / 1.2F) * (1 - smooth((age - 3.5F) / 4F));
                if (striking) {
                    spread = .4F - .22F * punch;
                    height = -.42F + .1F * punch;
                    depth = -.22F - .4F * punch;
                    pitch = -80 - 12 * punch;
                    yaw = side * (6 + 14 * punch);
                    roll = side * (4 - 30 * punch);
                } else {
                    spread = .46F;
                    height = -.44F;
                    depth = -.28F;
                    pitch = -72;
                    yaw = side * 12;
                    roll = side * 12;
                }
            }
            case ELECTRO_CLAP -> {
                float meet = smooth((age - 1) / 1.5F), recover = smooth((age - 7) / 5F), open = 1 - smooth(age / 1.2F) * (1 - meet);
                float k = meet * (1 - recover);
                spread = .43F + .18F * (1 - open) * (1 - meet) - .3F * k;
                height = -.4F + .06F * k;
                depth = -.25F - .18F * k;
                pitch = -82 - 6 * k;
                yaw = side * (5 + 34 * k);
                roll = side * (4 - 70 * k);
            }
            case ELECTRO_SLAM -> {
                float drop = smooth(age / 2F) * (1 - smooth((age - 10) / 4F));
                if (main) {
                    height = -.4F - .32F * drop;
                    depth = -.25F - .12F * drop;
                    pitch = -82 - 60 * drop;
                } else {
                    spread = .43F + .2F * drop;
                    height = -.4F - .3F * drop;
                    pitch = -82 + 40 * drop;
                }
            }
            case ELECTRO_STEP, ELECTRO_FLASH -> {
                float flung = smooth(age / 1.2F) * (1 - smooth((age - 4) / 5F));
                spread = .43F + .28F * flung;
                height = -.4F - .12F * flung;
                pitch = -82 + (pose == ArmPose.ELECTRO_FLASH ? -6 : 30) * flung;
                yaw = side * (5 - 34 * flung);
                roll = side * (4 + 26 * flung);
            }
            default -> { }
        }
        stack.translate(side * spread, height, depth);
        stack.mulPose(Axis.YP.rotationDegrees(yaw));
        stack.mulPose(Axis.XP.rotationDegrees(pitch));
        stack.mulPose(Axis.ZP.rotationDegrees(roll));
    }

    /**
     * Hydrokinesis in first person. Every gesture keeps the hands at the edges of the view and moves them in arcs: the
     * whip hand rises out of the top corner and cracks down through the view; a lash flicks up from the bottom corner;
     * the heave lifts both hands from below; the octopus and the surf hold the arms out at the sides; daggers thrust in
     * toward the crosshair; calls and raises lift the palms.
     */
    /**
     * Geokinesis's earthbending in first person. The hands stay at the edges of the view: the lead hand held out as a bridge
     * and the rear fist low at the hip in stance; both palms rising up into view to lift a stone; a punch driven in toward
     * the crosshair; palms pressing down out of sight for a stomp; both hands thrust up past the top of the view for a
     * pillar and the forearms raised edge-on for a wall; a two-palm shove; arms straining up at the top corners for the
     * mountain, then hammered down; the lead hand raking across for a claw; a fist thrown straight out; a balance crouch;
     * palms hovering low over the ground; a fist raised and clenched; arms swept up and apart; and a low palm on the
     * side of a slide.
     */
    private static void earth(PoseStack stack, float side, boolean main, ArmPose pose, float age, float time) {
        float spread = .45F, height = -.48F, depth = -.28F, pitch = -78, yaw = side * 6, roll = side * 6;
        switch (pose) {
            case EARTH_STANCE -> {
                float set = smooth(age / 3F), breath = (float) Math.sin(time * .12F) * .01F;
                if (main) { spread = .5F; height = -.62F * set - .48F * (1 - set) + breath; depth = -.2F; pitch = -55; roll = side * 10; }
                else { spread = .38F; height = -.4F + breath; depth = -.36F * set - .28F * (1 - set); pitch = -85; yaw = side * -8; }
            }
            case EARTH_LIFT -> {
                float rise = smooth(age / 5F);
                spread = .42F - .08F * rise; height = -.75F + .3F * rise; depth = -.3F; pitch = -60 - 25 * rise; roll = side * (4 - 30 * rise);
            }
            case EARTH_STRIKE, EARTH_GAUNTLET -> {
                float punch = smooth(age / 1.5F), recover = smooth((age - 5) / 5F);
                float k = punch * (1 - recover);
                if (main) { spread = .45F - .25F * k; height = -.5F + .08F * k; depth = -.28F - .3F * k; pitch = -80 - 6 * k; yaw = side * (6 + 10 * k); }
                else { spread = .5F; height = -.62F; depth = -.2F; pitch = -55; }
            }
            case EARTH_STOMP -> {
                float raise = smooth(age / 2.5F), stamp = smooth((age - 2.5F) / 1.5F), recover = smooth((age - 9) / 5F);
                float up = raise * (1 - stamp), down = stamp * (1 - recover);
                spread = .5F; height = -.48F + .15F * up - .25F * down; depth = -.3F; pitch = -78 + 25 * down; roll = side * (6 + 20 * down);
            }
            case EARTH_RAISE, EARTH_TENT -> {
                float up = smooth((age - 1.5F) / 2.5F), recover = smooth((age - 9) / 5F), k = up * (1 - recover);
                spread = .46F + (pose == ArmPose.EARTH_TENT ? .15F * smooth((age - 3) / 5F) : 0);
                height = -.55F + .55F * k; depth = -.3F; pitch = -70 - 55 * k; roll = side * (6 + 8 * k);
            }
            case EARTH_WALL -> {
                float up = smooth((age - 1) / 2.5F), recover = smooth((age - 10) / 5F), k = up * (1 - recover);
                spread = .45F - .12F * k; height = -.5F + .22F * k; depth = -.32F; pitch = -80 - 20 * k; yaw = side * (6 + 25 * k); roll = side * (6 + 45 * k);
            }
            case EARTH_SHOVE -> {
                float thrust = smooth((age - 1.5F) / 1.5F), recover = smooth((age - 7) / 5F), k = thrust * (1 - recover);
                spread = .44F - .14F * k; height = -.48F + .05F * k; depth = -.25F - .25F * k; pitch = -84; roll = side * (6 - 40 * k);
            }
            case EARTH_HEAVE -> {
                float up = smooth(age / 4F), strain = (float) Math.sin(time * 1.7F) * .012F * up;
                spread = .5F + strain; height = -.48F + .42F * up; depth = -.34F; pitch = -78 - 50 * up; roll = side * (6 + 15 * up);
            }
            case EARTH_SLAM -> {
                float over = smooth(age / 1.2F), down = smooth((age - 1.2F) / 1.8F), recover = smooth((age - 8) / 5F);
                float up = over * (1 - down), low = down * (1 - recover);
                spread = .42F; height = -.48F + .5F * up - .25F * low; depth = -.3F; pitch = -78 - 60 * up + 20 * low;
            }
            case EARTH_CLAW -> {
                float rake = smooth(age / 1.8F), recover = smooth((age - 5) / 4F), k = rake * (1 - recover);
                if (!main) { spread = .5F - .4F * k; height = -.36F - .12F * k; depth = -.38F; pitch = -85; yaw = side * (-10 + 40 * k); roll = side * (10 - 20 * k); }
                else { spread = .5F; height = -.62F; depth = -.2F; pitch = -55; }
            }
            case EARTH_SURF -> {
                float open = smooth(age / 4F), sway = (float) Math.sin(time * .25F) * .02F;
                spread = .55F + .15F * open + sway; height = -.5F - .05F * open; depth = main ? -.2F : -.34F; pitch = -70 + (main ? 20 : 0) * open;
                yaw = side * (6 - 25 * open); roll = side * (6 + 25 * open);
            }
            case EARTH_LISTEN -> {
                float lay = smooth(age / 5F);
                spread = .52F; height = -.5F - .2F * lay; depth = -.32F; pitch = -78 + 35 * lay; roll = side * (6 + 10 * lay);
            }
            case EARTH_CRUSH -> {
                float up = smooth(age / 1.5F), clench = smooth((age - 2) / 2F), shake = (float) Math.sin(time * 2.3F) * .008F * clench;
                if (main) { spread = .4F + shake; height = -.48F + .25F * up - .06F * clench; depth = -.34F; pitch = -80 - 30 * up; }
                else { spread = .5F; height = -.62F; depth = -.2F; pitch = -55; }
            }
            case EARTH_SLIDE_LEFT, EARTH_SLIDE_RIGHT -> {
                boolean lowSide = (pose == ArmPose.EARTH_SLIDE_RIGHT) == (side > 0);
                float on = smooth(age / 1.5F) * (1 - smooth((age - 8) / 5F));
                spread = .5F + (lowSide ? .15F : -.05F) * on; height = -.48F - (lowSide ? .25F : 0) * on; depth = -.3F;
                pitch = -78 + (lowSide ? 30 : 0) * on; roll = side * (6 + (lowSide ? 30 : 0) * on);
            }
            case EARTH_AWAKEN -> {
                // Palms low over the ground, shaking; then thrust up with the earth, out past the top corners ("gone
                // above the view"), and held there under the rocks; then swung down and out to the sides of the view,
                // palms driving outward, as they are thrown.
                int awakened = com.jayptucker.heroesevolved.phasing.GeoMotion.AWAKENED;
                int thrown = awakened + com.jayptucker.heroesevolved.phasing.EarthGeometry.AWAKEN_THROW;
                float lay = smooth(age / 5F);
                float up = com.jayptucker.heroesevolved.motion.Beats.move(age, awakened, awakened + 3,
                        com.jayptucker.heroesevolved.motion.Beats.Ease.SNAP);
                float drive = com.jayptucker.heroesevolved.motion.Beats.move(age, thrown - 2, thrown + 1,
                        com.jayptucker.heroesevolved.motion.Beats.Ease.SNAP);
                float shake = age < awakened ? (float) Math.sin(time * 3.1F) * .01F * lay : 0;
                spread = Mth.lerp(drive, Mth.lerp(up, .52F, .8F), .95F) + shake;
                height = Mth.lerp(drive, Mth.lerp(up, -.5F - .2F * lay, -.06F), -.36F) + shake; depth = -.32F;
                pitch = Mth.lerp(drive, Mth.lerp(up, -78 + 35 * lay, -165), -88); roll = side * Mth.lerp(drive, 6 + 10 * lay * (1 - up), 34);
            }
            default -> { }
        }
        stack.translate(side * spread, height, depth);
        stack.mulPose(Axis.YP.rotationDegrees(yaw));
        stack.mulPose(Axis.XP.rotationDegrees(pitch));
        stack.mulPose(Axis.ZP.rotationDegrees(roll));
    }

    private static void water(PoseStack stack, float side, boolean main, ArmPose pose, float age) {
        float spread = .43F, height = -.4F, depth = -.25F, pitch = -82, yaw = side * 5, roll = side * 4;
        switch (pose) {
            case WATER_WHIP -> {
                if (main) {
                    float wind = smooth(age / 2F), crack = smooth((age - 2) / 1.6F), recover = smooth((age - 6) / 4F);
                    float up = wind * (1 - crack);
                    spread = .44F - .12F * crack * (1 - recover);
                    height = -.4F + .55F * up - .1F * crack * (1 - recover);
                    depth = -.25F - .2F * crack * (1 - recover);
                    pitch = -82 + 70 * up - 10 * crack * (1 - recover);
                    roll = side * (4 + 25 * up);
                } else {
                    spread = .48F; height = -.48F; pitch = -74; yaw = side * 10;
                }
            }
            case WATER_SNARE -> {
                float throwOut = smooth(age / 1.5F), haul = smooth((age - 4) / 4F);
                if (main) {
                    spread = .4F - .15F * throwOut + .1F * haul;
                    depth = -.25F - .3F * throwOut * (1 - haul);
                    height = -.42F + .06F * throwOut - .08F * haul;
                    pitch = -82 - 8 * throwOut + 30 * haul;
                } else {
                    spread = .47F; height = -.46F; pitch = -76 + 20 * haul;
                }
            }
            case WATER_HEAVE, WATER_RAISE, WATER_CALL -> {
                float lift = pose == ArmPose.WATER_HEAVE ? smooth((age - 2.5F) / 3F) * (1 - smooth((age - 9) / 5F))
                        : pose == ArmPose.WATER_RAISE ? smooth(age / 6F) * (1 - smooth((age - 12) / 6F)) : smooth(age / 5F);
                float circle = pose == ArmPose.WATER_CALL ? (float) Math.sin(age * .2F) * .04F * side : 0;
                spread = .45F + .05F * lift + circle;
                height = -.55F + .45F * lift;
                depth = -.28F;
                pitch = -70 + 40 * lift;
                roll = side * (8 - 4 * lift);
            }
            case WATER_OCTOPUS, WATER_SURF -> {
                float open = smooth(age / 4F), sway = (float) Math.sin(age * .18F) * .03F;
                boolean ahead = pose == ArmPose.WATER_SURF && !main;
                spread = .5F + .2F * open + sway;
                height = -.42F + (ahead ? .05F : -.08F) * open;
                depth = ahead ? -.32F : -.22F;
                pitch = -82 + (ahead ? 0 : 25) * open;
                yaw = side * (5 - 28 * open);
                roll = side * (4 + 30 * open);
            }
            case WATER_BURST -> {
                float fling = smooth(age / 1.5F) * (1 - smooth((age - 7) / 5F));
                spread = .45F + .3F * fling;
                height = -.4F + .05F * fling;
                pitch = -82 + 35 * fling;
                yaw = side * (5 - 36 * fling);
                roll = side * (4 + 32 * fling);
            }
            case WATER_LEAP, WATER_VAULT -> {
                float up = smooth(age / 2.5F) * (1 - smooth((age - 9) / 4F));
                height = -.4F + .55F * up;
                spread = .43F + .12F * up;
                pitch = -82 + 55 * up;
                roll = side * (4 + 12 * up);
            }
            case WATER_LASH, WATER_BACKHAND -> {
                boolean striking = main == (pose == ArmPose.WATER_BACKHAND);
                float flick = smooth(age / 1.3F) * (1 - smooth((age - 4) / 4F));
                if (striking) {
                    // Up from the bottom corner in a curve toward the crosshair, and back down.
                    spread = .44F - .2F * flick;
                    height = -.58F + .2F * flick;
                    depth = -.22F - .3F * flick;
                    pitch = -66 - 22 * flick;
                    yaw = side * (12 + 10 * flick);
                    roll = side * (14 - 40 * flick);
                } else {
                    spread = .47F; height = -.47F; depth = -.27F; pitch = -74; yaw = side * 10; roll = side * 10;
                }
            }
            case WATER_DAGGERS -> {
                float draw = smooth(age / 2F), thrust = smooth((age - 2) / 1.5F), recover = smooth((age - 7) / 5F);
                float k = thrust * (1 - recover);
                spread = .45F - .15F * k;
                height = -.42F + .05F * draw * (1 - thrust) + .06F * k;
                depth = -.2F + .06F * draw * (1 - thrust) - .3F * k;
                pitch = -82 - 6 * k;
                yaw = side * (6 + 14 * k);
            }
            case WATER_WHEEL -> {
                float out = smooth(age / 2F) * (1 - smooth((age - 10) / 4F));
                spread = .45F + .28F * out;
                height = -.45F - .08F * out;
                pitch = -82 + 30 * out;
                yaw = side * (5 - 34 * out);
                roll = side * (4 + 28 * out);
            }
            case WATER_FLOW -> {
                float wide = smooth(age / 1.5F) * (1 - smooth((age - 5) / 5F));
                spread = .43F + .22F * wide;
                height = -.4F - .1F * wide;
                pitch = -82 + 30 * wide;
                yaw = side * (5 - 26 * wide);
                roll = side * (4 + 18 * wide);
            }
            case WATER_PUSH -> {
                float brace = smooth(age / 3F), shake = (float) Math.sin(age * 2.3F) * .004F;
                spread = .43F - .18F * brace + shake;
                height = -.42F + .07F * brace + shake;
                depth = -.25F - .25F * brace;
                pitch = -82 - 6 * brace;
                yaw = side * (5 + 16 * brace);
                roll = side * (4 - 60 * brace);
            }
            case WATER_HEAL -> {
                float cup = smooth(age / 3F), press = smooth((age - 6) / 4F), recover = smooth((age - 15) / 5F);
                float k = cup * (1 - recover);
                spread = .43F - .2F * k + .08F * press;
                height = -.42F - .04F * k;
                depth = -.25F - .12F * press * (1 - recover);
                pitch = -82 + 8 * k;
                yaw = side * (5 + 30 * k);
                roll = side * (4 - 70 * k);
            }
            case WATER_AWAKEN -> {
                // The palms rise into view and circle, shaking, calling the water up; then flung out wide to the edges
                // as it bursts, and held there.
                float lift = smooth(age / 5F), circle = (float) Math.sin(age * .45F) * .04F * side;
                float burst = com.jayptucker.heroesevolved.motion.Beats.move(age, com.jayptucker.heroesevolved.hydro.HydroMotion.AWAKENED,
                        com.jayptucker.heroesevolved.hydro.HydroMotion.AWAKENED + 2, com.jayptucker.heroesevolved.motion.Beats.Ease.SNAP);
                float shake = age < com.jayptucker.heroesevolved.hydro.HydroMotion.AWAKENED ? (float) Math.sin(age * 3.3F) * .01F * lift : 0;
                spread = Mth.lerp(burst, .45F + .05F * lift + circle, .75F) + shake;
                height = Mth.lerp(burst, -.55F + .45F * lift, -.35F) + shake;
                depth = -.28F;
                pitch = Mth.lerp(burst, -70 + 40 * lift, -47);
                yaw = side * (5 - 36 * burst);
                roll = side * Mth.lerp(burst, 8 - 4 * lift, 36);
            }
            default -> { }
        }
        stack.translate(side * spread, height, depth);
        stack.mulPose(Axis.YP.rotationDegrees(yaw));
        stack.mulPose(Axis.XP.rotationDegrees(pitch));
        stack.mulPose(Axis.ZP.rotationDegrees(roll));
    }

    /**
     * The shared fighting-style poses in first person. Punches drive in toward the crosshair from the guard and back;
     * the flurry pumps both fists; the hook sweeps in from the side; the haymaker comes from behind the shoulder; the
     * uppercut rises from below; the hammer drops from the top of the view; swats flick across; ground and slide moves
     * take the hands down out of sight; dodges throw them out to the sides.
     */
    private static void fighting(PoseStack stack, float side, boolean main, ArmPose pose, float age) {
        float spread = .43F, height = -.4F, depth = -.25F, pitch = -82, yaw = side * 5, roll = side * 4;
        switch (pose) {
            case STYLE_JAB, STYLE_CROSS -> {
                boolean striking = main == (pose == ArmPose.STYLE_CROSS);
                float punch = smooth(age / 1.4F) * (1 - smooth((age - 4) / 4F));
                if (striking) {
                    spread = .4F - .2F * punch; height = -.42F + .08F * punch; depth = -.22F - .38F * punch;
                    pitch = -78 - 10 * punch; yaw = side * (6 + 12 * punch);
                } else { spread = .47F; height = -.48F; pitch = -74; yaw = side * 10; roll = side * 10; }
            }
            case SPEED_FLURRY -> {
                float on = smooth(age);
                float k = (.5F + .5F * (float) Math.sin(age * 3.1F + (main ? 0 : Math.PI))) * on;
                spread = .42F - .15F * k; depth = -.22F - .32F * k; height = -.42F + .06F * k; pitch = -80 - 8 * k;
                yaw = side * (6 + 10 * k);
            }
            case STYLE_HOOK -> {
                boolean striking = !main;
                float swing = smooth(age / 2F) * (1 - smooth((age - 6) / 4F));
                if (striking) {
                    spread = .55F - .4F * swing; height = -.4F + .05F * swing; depth = -.25F - .2F * swing;
                    yaw = side * (-10 + 50 * swing); roll = side * (4 - 40 * swing); pitch = -80;
                } else { spread = .47F; height = -.48F; pitch = -74; yaw = side * 10; roll = side * 10; }
            }
            case CRYO_UPPERCUT -> {
                if (main) {
                    float rise = Beats.move(age, -.8F, 1.5F, Ease.SNAP) * (1 - smooth((age - 7) / 4F));
                    spread = .32F; height = -.65F + .45F * rise; depth = -.3F - .1F * rise; pitch = -50 - 50 * rise;
                } else { spread = .47F; height = -.48F; pitch = -74; }
            }
            case SPEED_SKID_BACK -> {
                // The lead hand drops toward the ground ahead; the rear arm is flung back out of view.
                float kneel = smooth((age - 1) / 2.5F) * (1 - smooth((age - 12) / 5F));
                if (!main) {
                    spread = .45F + .05F * kneel; height = -.4F - .42F * kneel; depth = -.25F - .18F * kneel;
                    pitch = -82 + 32 * kneel; roll = side * (4 + 12 * kneel);
                } else {
                    spread = .43F + .15F * kneel; height = -.4F - .55F * kneel; pitch = -82 + 55 * kneel;
                }
            }
            case SPEED_SKID_LEFT, SPEED_SKID_RIGHT, SPEED_SKID_STOP -> {
                // Sliding right, the left hand goes down to the ground and the right arm swings up and out. A stop
                // turns side-on with the rear shoulder back, so the main hand brakes.
                float on = smooth(age / 1.5F) * (1 - smooth((age - 9) / 5F));
                boolean braking = pose == ArmPose.SPEED_SKID_STOP ? main : (pose == ArmPose.SPEED_SKID_RIGHT) == (side < 0);
                if (braking) {
                    spread = .43F + .3F * on; height = -.4F - .45F * on; depth = -.25F - .1F * on;
                    pitch = -82 + 35 * on; roll = side * (4 + 25 * on);
                } else {
                    spread = .43F + .25F * on; height = -.4F + .1F * on; pitch = -82 + 10 * on;
                    yaw = side * (5 + 15 * on); roll = side * (4 - 35 * on);
                }
            }
            case SPEED_WALL_RUN -> {
                // The fists pump up into the bottom corners and down out of the view in turn (each comes forward as its
                // leg drives back).
                float s = SpeedMotion.wallStride(age), k = .5F + .5F * (main ? -s : s);
                spread = .56F; height = Mth.lerp(k, -1.05F, -.6F); depth = -.34F; pitch = Mth.lerp(k, -65, -52);
                yaw = side * 10; roll = side * 8;
            }
            case SPEED_WALL_VAULT -> {
                // The main hand slaps down on the lip ahead, low in the view, and drops away as the body passes over it;
                // the other is flung back out of the view.
                float plant = Beats.move(age, -.8F, SpeedMotion.PLANTED, Ease.SNAP);
                float gone = Beats.move(age, SpeedMotion.PLANTED + .5F, SpeedMotion.THROUGH + 1, Ease.SMOOTH);
                if (main) {
                    // Gone the way the other hand went (out under the edge, back at the shoulder): dropped straight down
                    // from the plant, pushed forward, its top stayed in the bottom of the view.
                    spread = Mth.lerp(gone, Mth.lerp(plant, .56F, .34F), .6F); height = Mth.lerp(gone, Mth.lerp(plant, -1.05F, -.66F), -1.05F);
                    depth = Mth.lerp(gone, -.46F, -.25F); pitch = Mth.lerp(gone, Mth.lerp(plant, -65, -34), -65);
                    roll = side * Mth.lerp(gone, 10, 4);
                } else { spread = .6F; height = -1.05F; pitch = -65; }
            }
            case SPEED_WALL_FLIP -> {
                // Turning over backward the hands are gone below the view; the camera never turns with the body.
                spread = .56F; height = -1.05F; pitch = -65;
            }
            case VIBE_GROUND -> {
                // Both hands go below the view: a palm on the ground, the other tucked across the chest.
                float on = Beats.move(age, -.8F, VibeMotion.ARRIVED, Ease.SNAP) * (1 - Beats.move(age, 10, 14, Ease.SMOOTH));
                height = Mth.lerp(on, -.4F, -1.05F); pitch = Mth.lerp(on, -82, -65);
            }
            case SPEED_SLIDE -> {
                float drop = smooth(age / 2F) * (1 - smooth((age - 9) / 4F));
                height = -.4F - .3F * drop; depth = -.25F - .1F * drop; pitch = -82 - 50 * drop;
                spread = .43F + (main ? 0 : .15F) * drop;
            }
            case STYLE_SIDESTEP, KINETIC_BACKSTEP, CRYO_SPIN -> {
                float out = smooth(age / 1.2F) * (1 - smooth((age - 4) / 5F));
                spread = .43F + .25F * out; height = -.4F - .06F * out; pitch = -82 + 25 * out;
                yaw = side * (5 - 30 * out); roll = side * (4 + 22 * out);
            }
            case KINETIC_SWAT, KINETIC_SWAT_OFF -> {
                boolean striking = main == (pose == ArmPose.KINETIC_SWAT);
                if (striking) {
                    float flick = smooth(age / 1.2F), recover = smooth((age - 5) / 3F), k = flick * (1 - recover);
                    spread = .5F - .45F * k; height = -.38F + .04F * k; depth = -.3F;
                    yaw = side * (-15 + 55 * k); roll = side * (10 - 60 * k); pitch = -82;
                } else { spread = .47F; height = -.48F; pitch = -74; }
            }
            case KINETIC_LIFT -> {
                if (main) {
                    float lift = smooth(age / 3F) * (1 - smooth((age - 9) / 2F));
                    spread = .38F; height = -.45F + .25F * lift; depth = -.32F; pitch = -82 + 45 * lift; roll = side * (4 - 50 * lift);
                } else { spread = .47F; height = -.48F; pitch = -74; }
            }
            default -> { }
        }
        stack.translate(side * spread, height, depth);
        stack.mulPose(Axis.YP.rotationDegrees(yaw));
        stack.mulPose(Axis.XP.rotationDegrees(pitch));
        stack.mulPose(Axis.ZP.rotationDegrees(roll));
    }

    private static float move(float age, float from, float to, Ease ease) { return Beats.move(age, from, to, ease); }

    private static float smooth(float value) {
        float t = Math.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static void kinetic(PoseStack stack, float side, ArmPose pose, float time, float age) {
        float pull = .5F + .5F * (float) Math.sin(age * .38F + (side > 0 ? 0 : Math.PI));
        float thrust = Beats.move(age, -.8F, KineticMotion.ARRIVED, Ease.SNAP) * (1 - Beats.move(age, 4, 10, Ease.SMOOTH));
        float tension = (float) Math.sin(time * 2.3F) * .004F;
        float spread = pose == ArmPose.KINETIC_GATHER ? .48F + pull * .035F : .48F;
        float depth = switch (pose) {
            case KINETIC_GATHER -> -.25F - pull * .08F;
            case KINETIC_RELEASE -> -.24F - thrust * .18F;
            default -> -.25F;
        };
        float pitch = switch (pose) {
            case KINETIC_GATHER -> -70 - pull * 18;
            case KINETIC_RELEASE -> -72 - thrust * 18;
            default -> -82;
        };
        stack.translate(side * spread, -.42F + tension, depth);
        stack.mulPose(Axis.YP.rotationDegrees(side * (pose == ArmPose.KINETIC_GATHER ? 6 + pull * 8 : 8)));
        stack.mulPose(Axis.XP.rotationDegrees(pitch));
        stack.mulPose(Axis.ZP.rotationDegrees(side * (pose == ArmPose.KINETIC_GATHER ? 8 : 4)));
    }
}

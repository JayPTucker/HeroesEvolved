package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.electro.ElectroMotion;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.quake.QuakeMotion;
import com.jayptucker.heroesevolved.regeneration.RegenMotion;
import com.jayptucker.heroesevolved.telekinesis.KineticMotion;
import com.jayptucker.heroesevolved.sonic.SonicMotion;
import com.jayptucker.heroesevolved.speed.SpeedMotion;
import com.jayptucker.heroesevolved.flight.FlightMotion;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient;
import com.jayptucker.heroesevolved.cryo.CryoBlastGeometry;
import com.jayptucker.heroesevolved.cryo.CryoMotion;
import com.jayptucker.heroesevolved.mimicry.MimicMotion;
import com.jayptucker.heroesevolved.vibe.VibeMotion;
import com.jayptucker.heroesevolved.telepathy.TeleMotion;
import com.jayptucker.heroesevolved.time.TimeMotion;
import com.jayptucker.heroesevolved.phasing.GeoMotion;
import com.jayptucker.heroesevolved.hydro.HydroMotion;
import com.jayptucker.heroesevolved.pyro.PyroMotion;
import com.jayptucker.heroesevolved.shapeshift.ShapeMotion;
import com.jayptucker.heroesevolved.assembly.AssemblyMotion;
import com.jayptucker.heroesevolved.entity.CarryAnchorEntity;
import com.jayptucker.heroesevolved.entity.CarryGeometry;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.network.ClientFlightVisualState;
import com.jayptucker.heroesevolved.render.CryoRidePoseRenderer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Where each gesture puts the arms (and for some the legs): the target that
 * {@link BodyMotion} blends to and bends the body round. It runs at the end of
 * {@code PlayerModel#setupAnim}, because vanilla recalculates every limb angle
 * there; poses set any earlier (e.g. in a render event) are lost.
 */
public final class PowerArmPoses {
    private PowerArmPoses() {
    }

    /**
     * What besides a gesture is posing this body (carrying, flying, riding ice, an ice cast), or 0 for nothing. Keep it in
     * step with {@link #apply}: {@link BodyMotion} blends every change of it, as it does every change of gesture.
     */
    static int ambient(LivingEntity entity) {
        int id = entity.getId();
        if (entity.getVehicle() instanceof CarryAnchorEntity held && held.hold() == CarryGeometry.Hold.ARMS) return 1;
        CarryAnchorEntity anchor = CarryVisuals.anchor(entity);
        if (anchor != null) return 2 + anchor.hold().ordinal();
        if (!(entity instanceof Player player)) return 0;
        // Dampener Cuffs: hands behind the back, nothing else (capture/Cuffs).
        if (CuffsClient.cuffed(id)) return 1 << 16;
        // Falling into the new world (render/FreefallPoseRenderer): the whole body, nothing else.
        if (com.jayptucker.heroesevolved.render.FreefallPoseRenderer.falling(player)) return 1 << 17;
        // Sprawled in their crater under the volume's title.
        if (com.jayptucker.heroesevolved.client.newworld.VolumeTitle.sprawled(player)) return 1 << 20;
        int state = CryoRideClient.isRiding(id) ? 8 : 0;
        if (SetPieceClient.cryoCastTarget(id) != null) state |= 16;
        if (com.jayptucker.heroesevolved.render.SurfPoseRenderer.riding(player)) state |= 1 << 18;
        // A Worldwalker's blade drawn: it waits low behind them.
        if (ShardBlade.resting(player)) state |= 1 << 19;
        // A Redshift at a run (client/RedshiftRunPose).
        if (RedshiftRunPose.running(player)) state |= 1 << 21;
        // FLIGHT_BRACE raises the arms by these two, on the ground as well.
        if (ClientFlightVisualState.isPlunging(id)) state |= 512;
        if (ClientFlightVisualState.isBursting(id)) state |= 4096;
        if (player.onGround()) return state;
        if (ClientFlightVisualState.isDiving(id)) state |= 2048;
        if (!(player.getVehicle() instanceof CarryAnchorEntity) && ClientFlightVisualState.isFlightActive(id)) {
            state |= 32;
            if (ClientFlightVisualState.isTakingOff(id)) state |= 256;
            if (ClientFlightVisualState.isRolling(id)) state |= 1024;
        }
        if (ClientFlightVisualState.isFlightEnabled(id))
            state |= ClientFlightVisualState.isPyroFlight(id) ? 64 : player.isPassenger() ? 0 : 128;
        return state;
    }

    public static void apply(PlayerModel<?> model, LivingEntity entity, float ageInTicks) {
        boolean flying = entity instanceof Player player && !player.onGround()
                && !(player.getVehicle() instanceof CarryAnchorEntity)
                && ClientFlightVisualState.isFlightActive(player.getId());
        boolean flameFlight = entity instanceof Player flamePlayer && !flamePlayer.onGround()
                && ClientFlightVisualState.isPyroFlight(flamePlayer.getId())
                && ClientFlightVisualState.isFlightEnabled(flamePlayer.getId());
        int id = entity.getId();
        boolean hover = entity instanceof Player && !entity.onGround() && !flying && !flameFlight
                && !entity.isPassenger() && ClientFlightVisualState.isFlightEnabled(id);
        if (flying || flameFlight || hover) {
            float flutter = Mth.sin(ageInTicks * .22F) * .025F;
            float spread = ClientFlightVisualState.isDiving(id) ? .045F : .08F;
            float stagger = flameFlight ? .035F : hover ? .14F : .09F;
            if (ClientFlightVisualState.isRolling(id)) stagger = .22F;
            set(model.rightLeg, stagger + flutter, 0, spread);
            set(model.leftLeg, -stagger - flutter, 0, -spread);
            model.rightPants.copyFrom(model.rightLeg);
            model.leftPants.copyFrom(model.leftLeg);
        }
        ArmPose pose = ClientArmPoseState.get(entity.getId());
        if (entity instanceof Player && CuffsClient.cuffed(id) && ageInTicks != 0) {
            CuffsClient.pose(model, entity, ageInTicks);
            return;
        }
        // Falling into the new world: FreefallPoseRenderer turns the whole body; the limbs and head are set here from the
        // same stance. Vanilla's own first-person hand (age 0) is left as it is.
        if (entity instanceof Player faller && ageInTicks != 0) {
            var fall = com.jayptucker.heroesevolved.render.FreefallPoseRenderer.stance(faller, Mth.clamp(ageInTicks - entity.tickCount, 0, 1));
            if (fall != null) {
                com.jayptucker.heroesevolved.render.FreefallPoseRenderer.limbs(model, fall);
                return;
            }
        }
        // Thrown flat on their back in the crater, seen from straight above (VolumeTitle): one arm flung up past the head,
        // the other out low, the legs apart, the face turned aside.
        if (entity instanceof Player struck && ageInTicks != 0 && com.jayptucker.heroesevolved.client.newworld.VolumeTitle.sprawled(struck)) {
            set(model.rightArm, .06F, 0, 2.25F);
            set(model.leftArm, .1F, 0, -1.05F);
            set(model.rightLeg, .04F, 0, .16F);
            set(model.leftLeg, -.03F, 0, -.42F);
            model.head.xRot = -.06F;
            model.head.yRot = .55F;
            model.head.zRot = .12F;
            model.hat.copyFrom(model.head);
            model.rightSleeve.copyFrom(model.rightArm);
            model.leftSleeve.copyFrom(model.leftArm);
            model.rightPants.copyFrom(model.rightLeg);
            model.leftPants.copyFrom(model.leftLeg);
            return;
        }
        if (entity.getVehicle() instanceof CarryAnchorEntity held && held.hold() == CarryGeometry.Hold.ARMS) {
            carried(model, CarryGeometry.side(held.getVehicle()));
            return;
        }
        CarryAnchorEntity carryAnchor = CarryVisuals.anchor(entity);
        if (carryAnchor != null) {
            // Vanilla's empty-hand renderer also calls setupAnim; leave that arm below the view.
            if (CarryVisuals.isLocalFirstPersonCarrier(entity)) return;
            switch (carryAnchor.hold()) {
                case ARMS -> {
                    // One arm under the shoulders, one under the knees, both reaching forward and a little in.
                    set(model.rightArm, -1.05F, -.18F, .06F);
                    set(model.leftArm, -1.05F, .18F, -.06F);
                }
                case CRADLE -> {
                    // Wrapped around something held against the chest.
                    set(model.rightArm, -.95F, -.42F, .05F);
                    set(model.leftArm, -.95F, .42F, -.05F);
                }
                case OVERHEAD -> {
                    set(model.rightArm, -2.95F, .05F, .18F);
                    set(model.leftArm, -2.95F, -.05F, -.18F);
                }
            }
            model.rightSleeve.copyFrom(model.rightArm);
            model.leftSleeve.copyFrom(model.leftArm);
            return;
        }
        boolean iceRide = entity instanceof Player && CryoRideClient.isRiding(entity.getId());
        // Glacier Ride's skater (CryoRidePoseRenderer leans the whole body; the legs are set back under it here). Vanilla's
        // own first-person hand (age 0) is left as it is.
        CryoRidePoseRenderer.Stance skate = iceRide && ageInTicks != 0
                ? CryoRidePoseRenderer.stance((Player) entity, Mth.clamp(ageInTicks - entity.tickCount, 0, 1)) : null;
        if (skate != null) {
            set(model.rightLeg, skate.rightLegX(), 0, skate.rightLegZ());
            set(model.leftLeg, skate.leftLegX(), 0, skate.leftLegZ());
            model.rightPants.copyFrom(model.rightLeg); model.leftPants.copyFrom(model.leftLeg);
            // The eyes stay on the way ahead while the body leans.
            model.head.xRot -= skate.leanRadians();
            model.hat.copyFrom(model.head);
        }
        // Field Surf's rider (SurfPoseRenderer turns the whole body), the same way.
        var surf = entity instanceof Player rider && ageInTicks != 0
                ? com.jayptucker.heroesevolved.render.SurfPoseRenderer.stance(rider, Mth.clamp(ageInTicks - entity.tickCount, 0, 1)) : null;
        if (surf != null) {
            set(model.rightLeg, surf.rightLegX(), 0, surf.rightLegZ());
            set(model.leftLeg, surf.leftLegX(), 0, surf.leftLegZ());
            model.rightPants.copyFrom(model.rightLeg); model.leftPants.copyFrom(model.leftLeg);
            // The eyes stay on the way ahead while the body stands side-on.
            model.head.yRot -= surf.turn() * Mth.DEG_TO_RAD;
            model.hat.copyFrom(model.head);
        }
        if (entity instanceof Player player) {
            Vec3 frostTarget = SetPieceClient.cryoCastTarget(id);
            if (frostTarget != null) {
                float partial = Mth.clamp(ageInTicks - player.tickCount, 0, 1);
                frostArm(model.rightArm, player, partial, frostTarget, 1);
                frostArm(model.leftArm, player, partial, frostTarget, -1);
                model.rightSleeve.copyFrom(model.rightArm);
                model.leftSleeve.copyFrom(model.leftArm);
                return;
            }
        }
        if (pose == null) {
            if (skate != null) {
                set(model.rightArm, skate.rightArmX(), 0, skate.rightArmZ());
                set(model.leftArm, skate.leftArmX(), 0, skate.leftArmZ());
                model.rightSleeve.copyFrom(model.rightArm); model.leftSleeve.copyFrom(model.leftArm);
            } else if (surf != null) {
                set(model.rightArm, surf.rightArmX(), 0, surf.rightArmZ());
                set(model.leftArm, surf.leftArmX(), 0, surf.leftArmZ());
                model.rightSleeve.copyFrom(model.rightArm); model.leftSleeve.copyFrom(model.leftArm);
            } else if (flameFlight) {
                // Both palms push aft beside the hips; the shared Flight body supplies pitch and bank.
                float breath = Mth.sin(ageInTicks * .16F) * .018F;
                set(model.rightArm, .04F + breath, -.025F, .08F);
                set(model.leftArm, .04F - breath, .025F, -.08F);
                model.rightSleeve.copyFrom(model.rightArm);
                model.leftSleeve.copyFrom(model.leftArm);
            } else if (hover) {
                float sway = Mth.sin(ageInTicks * .14F) * .055F;
                set(model.rightArm, -.16F + sway, -.04F, .22F);
                set(model.leftArm, -.16F - sway, .04F, -.22F);
                model.rightSleeve.copyFrom(model.rightArm);
                model.leftSleeve.copyFrom(model.leftArm);
            } else if (flying) {
                // A leading fist and a trailing stabilizer give cruising a readable silhouette.
                float speed = (float) Math.clamp((entity instanceof Player player
                        ? com.jayptucker.heroesevolved.flight.FlightVisualGeometry.travel(player)
                        : entity.getDeltaMovement()).length() / 2.8, 0, 1);
                float turn = Mth.clamp(Mth.wrapDegrees(entity.getYRot() - entity.yRotO) * .015F, -.25F, .25F);
                float breath = Mth.sin(ageInTicks * .16F) * .018F;
                boolean rightHanded = entity.getMainArm() == HumanoidArm.RIGHT;
                ModelPart leading = rightHanded ? model.rightArm : model.leftArm;
                ModelPart trailing = rightHanded ? model.leftArm : model.rightArm;
                float side = rightHanded ? 1 : -1;
                boolean takeoff = ClientFlightVisualState.isTakingOff(id);
                set(leading, (takeoff ? -2.32F : -2.98F) + breath, side * -.07F, side * (.08F + turn));
                if (ClientFlightVisualState.isPlunging(id))
                    set(trailing, -2.98F - breath, side * .07F, side * (-.08F + turn));
                else
                    set(trailing, .12F - speed * .15F - breath, 0, side * (-.29F + turn));
                model.rightSleeve.copyFrom(model.rightArm);
                model.leftSleeve.copyFrom(model.leftArm);
            } else if (ShardBlade.resting(entity)) {
                // Drawn and waiting: only the sword arm is held, the rest stays vanilla's.
                boolean right = entity.getMainArm() == HumanoidArm.RIGHT;
                WorldwalkingPoses.rest(entity, right ? model.rightArm : model.leftArm);
                (right ? model.rightSleeve : model.leftSleeve).copyFrom(right ? model.rightArm : model.leftArm);
            } else if (RedshiftRunPose.apply(model, entity, ageInTicks)) {
                model.rightSleeve.copyFrom(model.rightArm);
                model.leftSleeve.copyFrom(model.leftArm);
                model.rightPants.copyFrom(model.rightLeg);
                model.leftPants.copyFrom(model.leftLeg);
            }
            return;
        }

        float aimX = -Mth.HALF_PI + model.head.xRot;
        float aimY = model.head.yRot;
        boolean rightHanded = entity.getMainArm() == HumanoidArm.RIGHT;
        ModelPart main = rightHanded ? model.rightArm : model.leftArm;
        // Inward rotation is negative for the right arm and positive for the left.
        float inward = rightHanded ? -1.0F : 1.0F;

        if (pose == ArmPose.PORTAL_CHANNEL && entity instanceof Player portalPlayer) {
            var channel = SetPieceClient.boundTo(com.jayptucker.heroesevolved.styles.Piece.END_PORTAL_CHANNEL, id);
            if (channel != null) {
                float partial = Mth.clamp(ageInTicks - entity.tickCount, 0, 1);
                Vec3 focus = com.jayptucker.heroesevolved.endportal.PortalGeometry.focus(channel.target(), channel.origin());
                frostArm(model.rightArm, portalPlayer, partial, focus, 1);
                frostArm(model.leftArm, portalPlayer, partial, focus, -1);
                float effort = .02F * Mth.sin(ageInTicks * .7F);
                model.rightArm.zRot += effort; model.leftArm.zRot -= effort;
                set(model.rightLeg, -.07F, .08F, .07F);
                set(model.leftLeg, .08F, -.08F, -.07F);
                model.rightPants.copyFrom(model.rightLeg); model.leftPants.copyFrom(model.leftLeg);
                model.rightSleeve.copyFrom(model.rightArm); model.leftSleeve.copyFrom(model.leftArm);
                return;
            }
        }

        if (ConjurePoses.owns(pose)) {
            ConjurePoses.third(model, pose, id, ageInTicks, aimX, aimY, main, rightHanded ? model.leftArm : model.rightArm, inward);
            model.rightSleeve.copyFrom(model.rightArm);
            model.leftSleeve.copyFrom(model.leftArm);
            return;
        }
        if (AmpPoses.owns(pose)) {
            AmpPoses.third(model, pose, id, ageInTicks, aimX, aimY, main, rightHanded ? model.leftArm : model.rightArm, inward);
            model.rightSleeve.copyFrom(model.rightArm);
            model.leftSleeve.copyFrom(model.leftArm);
            return;
        }
        if (RadiationPoses.owns(pose)) {
            RadiationPoses.third(model, pose, id, ageInTicks, aimX, aimY, main, rightHanded ? model.leftArm : model.rightArm, inward);
            model.rightSleeve.copyFrom(model.rightArm);
            model.leftSleeve.copyFrom(model.leftArm);
            return;
        }
        if (AbsorbPoses.owns(pose)) {
            AbsorbPoses.third(model, pose, id, ageInTicks, aimX, aimY, main, rightHanded ? model.leftArm : model.rightArm, inward);
            model.rightSleeve.copyFrom(model.rightArm);
            model.leftSleeve.copyFrom(model.leftArm);
            return;
        }
        if (UndonePoses.owns(pose)) {
            UndonePoses.third(model, pose, id, ageInTicks, main, rightHanded ? model.leftArm : model.rightArm, inward);
            model.rightSleeve.copyFrom(model.rightArm);
            model.leftSleeve.copyFrom(model.leftArm);
            model.rightPants.copyFrom(model.rightLeg);
            model.leftPants.copyFrom(model.leftLeg);
            return;
        }
        if (CutPoses.owns(pose)) {
            CutPoses.third(model, pose, id, ageInTicks, aimX, aimY, main, rightHanded ? model.leftArm : model.rightArm, inward);
            model.rightSleeve.copyFrom(model.rightArm);
            model.leftSleeve.copyFrom(model.leftArm);
            model.rightPants.copyFrom(model.rightLeg);
            model.leftPants.copyFrom(model.leftLeg);
            return;
        }
        if (KatanaClient.owns(pose)) {
            KatanaClient.third(model, entity, pose, main, rightHanded ? model.leftArm : model.rightArm);
            model.rightSleeve.copyFrom(model.rightArm);
            model.leftSleeve.copyFrom(model.leftArm);
            return;
        }
        if (OvergrowthPoses.owns(pose)) {
            OvergrowthPoses.third(model, pose, id, ageInTicks, aimX, aimY, main, rightHanded ? model.leftArm : model.rightArm, inward);
            model.rightSleeve.copyFrom(model.rightArm);
            model.leftSleeve.copyFrom(model.leftArm);
            return;
        }
        if (RebornPoses.owns(pose)) {
            RebornPoses.third(model, pose, id, ageInTicks, aimX, aimY, main, rightHanded ? model.leftArm : model.rightArm, inward);
            model.rightSleeve.copyFrom(model.rightArm);
            model.leftSleeve.copyFrom(model.leftArm);
            return;
        }
        if (AuroraPoses.owns(pose) || SunbornPoses.owns(pose) || WorldwalkingPoses.owns(pose) || RedshiftPoses.owns(pose)
                || ShadePoses.owns(pose)
                || EntropyPoses.owns(pose)
                || DuplicationPoses.owns(pose)
                || MiragePoses.owns(pose)) {
            ModelPart other = rightHanded ? model.leftArm : model.rightArm;
            if (AuroraPoses.owns(pose)) AuroraPoses.third(model, pose, id, ageInTicks, aimX, aimY, main, other, inward);
            else if (WorldwalkingPoses.owns(pose)) WorldwalkingPoses.third(model, pose, id, ageInTicks, aimX, aimY, main, other, inward);
            else if (RedshiftPoses.owns(pose)) RedshiftPoses.third(model, pose, id, ageInTicks, aimX, aimY, main, other, inward);
            else if (ShadePoses.owns(pose)) ShadePoses.third(model, pose, id, ageInTicks, aimX, aimY, main, other, inward);
            else if (MiragePoses.owns(pose)) MiragePoses.third(model, pose, id, ageInTicks, aimX, aimY, main, other, inward);
            else if (EntropyPoses.owns(pose)) EntropyPoses.third(model, pose, id, ageInTicks, aimX, aimY, main, other, inward);
            else if (DuplicationPoses.owns(pose)) DuplicationPoses.third(model, pose, id, ageInTicks, aimX, aimY, main, other, inward);
            else SunbornPoses.third(model, pose, id, ageInTicks, aimX, aimY, main, other, inward);
            model.rightSleeve.copyFrom(model.rightArm);
            model.leftSleeve.copyFrom(model.leftArm);
            return;
        }
        if (TrueBluePoses.owns(pose)) {
            TrueBluePoses.third(entity, pose, id, ageInTicks, aimX, aimY, main, rightHanded ? model.leftArm : model.rightArm, inward);
            model.rightSleeve.copyFrom(model.rightArm);
            model.leftSleeve.copyFrom(model.leftArm);
            return;
        }
        if (HeavyweightPoses.owns(pose)) {
            HeavyweightPoses.third(model, pose, id, ageInTicks, aimX, aimY, main, rightHanded ? model.leftArm : model.rightArm, inward);
            model.rightSleeve.copyFrom(model.rightArm);
            model.leftSleeve.copyFrom(model.leftArm);
            return;
        }
        if (KineticPoses.owns(pose)) {
            KineticPoses.third(model, pose, id, ageInTicks, aimX, aimY, main, rightHanded ? model.leftArm : model.rightArm, inward);
            model.rightSleeve.copyFrom(model.rightArm);
            model.leftSleeve.copyFrom(model.leftArm);
            return;
        }

        switch (pose) {
            // Electrokinesis (electro/ElectroMotion has the body): the lean back, the snap from the shoulder, off-centre.
            case ELECTRO_DRAW -> {
                // The lean back: the hand drawn back past the hip, palm up, loading; the other forward and low to counter it.
                float load = move(ClientArmPoseState.ageTicks(id), 0, ElectroMotion.DRAWN, Ease.SMOOTH);
                ModelPart off = rightHanded ? model.leftArm : model.rightArm;
                set(main, Mth.lerp(load, aimX + .3F, .62F), Mth.lerp(load, aimY, inward * .3F), -inward * (.1F + .12F * load));
                set(off, -.5F - .15F * load, -inward * .25F, inward * .22F);
            }
            case ELECTRO_CAST -> {
                // Snapped from behind the hip straight out along the aim (an instant move starts its arm early), held a
                // beat while the stroke lands, then let drop; the other hand swings back to the hip.
                float age = ClientArmPoseState.ageTicks(id), snap = move(age, -.8F, ElectroMotion.ARRIVED, Ease.SNAP), drop = move(age, 4, 11, Ease.SMOOTH);
                ModelPart off = rightHanded ? model.leftArm : model.rightArm;
                set(main, Mth.lerp(snap, .62F, aimX) + .7F * drop, Mth.lerp(snap, inward * .3F, aimY), -inward * (.05F + .17F * (1 - snap)));
                set(off, Mth.lerp(snap, -.5F, .3F), -inward * .22F, inward * (.22F + .18F * snap));
            }
            case ELECTRO_STREAM -> {
                // The tether: the arm out straight on it, tugged as each pulse runs down the line; the other hand back on the hip.
                float twitch = Mth.sin(ageInTicks * 2.4F) * .039F, tug = Mth.sin(ageInTicks * 1.26F) * .03F;
                ModelPart off = rightHanded ? model.leftArm : model.rightArm;
                set(main, aimX + twitch, aimY + tug * inward, -.06F * inward);
                set(off, .25F, -inward * .2F, inward * .3F);
            }
            case ELECTRO_CALL -> {
                // Two fingers raised overhead at the sky until the bolt lands, then whipped down at the spot as it does;
                // the other hand on the hip.
                float age = ClientArmPoseState.ageTicks(id);
                float lift = move(age, 0, ElectroMotion.RAISED, Ease.SMOOTH), whip = move(age, ElectroMotion.CALLED - 1, ElectroMotion.CALLED + 1, Ease.SNAP);
                ModelPart off = rightHanded ? model.leftArm : model.rightArm;
                set(main, Mth.lerp(whip, Mth.lerp(lift, -.6F, -2.75F), aimX + .1F), Mth.lerp(whip, inward * .12F * lift, aimY), -inward * .18F * (1 - whip));
                set(off, .18F, -inward * .45F, -.55F * inward);
            }
            case ELECTRO_COIL -> {
                // Drawing the charge up out of the floor: both hands low and wide, palms down, then gathered to the chest
                // round it, shivering harder as it packs.
                float gather = move(ClientArmPoseState.ageTicks(id), 0, ElectroMotion.COILED, Ease.SMOOTH), shiver = Mth.sin(ageInTicks * 2.9F) * .03F * gather;
                set(model.rightArm, Mth.lerp(gather, -.35F, -1.35F) + shiver, Mth.lerp(gather, 0, -.45F), Mth.lerp(gather, .95F, .12F));
                set(model.leftArm, Mth.lerp(gather, -.35F, -1.35F) - shiver, Mth.lerp(gather, 0, .45F), Mth.lerp(gather, -.95F, -.12F));
            }
            case ELECTRO_RELEASE -> {
                // Thrown wide and up to the front as the charge goes out of her, then let fall to her sides.
                float age = ClientArmPoseState.ageTicks(id), open = move(age, -.8F, ElectroMotion.ARRIVED, Ease.SNAP), fall = move(age, 5, 12, Ease.SMOOTH);
                float x = Mth.lerp(open, -1.35F, -1.3F) + 1.0F * fall, y = 1.15F * open * (1 - fall), z = .25F + .7F * fall;
                set(model.rightArm, x, y, z);
                set(model.leftArm, x, -y, -z);
            }
            case ELECTRO_RIDE -> {
                // The arms snap from the forward lean straight back past the hips: the body is the bolt.
                float sweep = smooth(ClientArmPoseState.ageTicks(id) / 1.5F);
                // Swept to 2.35 they rose behind her back once the body leans 30 degrees into the bolt.
                float x = -1.0F + 1.95F * sweep + Mth.sin(ageInTicks * 2.9F) * .03F;
                set(model.rightArm, x, 0, .3F + .15F * sweep);
                set(model.leftArm, x, 0, -.3F - .15F * sweep);
            }
            case ELECTRO_CUP -> {
                // Ball lightning slung sidearm: the hand cocked low behind the hip, swept out round the side and through
                // along the aim as the orb leaves (ElectroMotion.SLUNG), then let drop; the other hand up as a guard.
                float age = ClientArmPoseState.ageTicks(id), sling = move(age, ElectroMotion.COCKED, ElectroMotion.SLUNG, Ease.DRIVE),
                        settle = move(age, ElectroMotion.SLUNG + 3, ElectroMotion.CUP_SETTLED, Ease.SMOOTH), arc = Mth.sin(sling * Mth.PI);
                ModelPart off = rightHanded ? model.leftArm : model.rightArm;
                set(main, Mth.lerp(sling, .72F, aimX) + .55F * settle, Mth.lerp(sling, inward * .25F, aimY), -inward * (.2F + .7F * arc) * (1 - settle));
                set(off, -1.2F + .7F * settle, -inward * .4F * (1 - settle), inward * (.12F + .15F * settle));
            }
            case ELECTRO_LANCE -> {
                // The casting arm locked straight along the aim, kicked up by the recoil; the other hand braces it.
                float kick = 1 - smooth(ClientArmPoseState.ageTicks(id) / 6F);
                set(main, aimX - .22F * kick, aimY, -.05F * inward);
                set(rightHanded ? model.leftArm : model.rightArm, aimX + .32F - .1F * kick,
                        aimY - inward * .62F, -.1F * inward);
            }
            case ELECTRO_TOUCH -> {
                // A flat palm laid on the conductor, trembling as the current runs into the metal; the other arm held off.
                float reach = smooth(ClientArmPoseState.ageTicks(id) / 4F);
                float tremor = Mth.sin(ageInTicks * 3.1F) * .025F;
                set(main, Mth.lerp(reach, -.4F, aimX + .25F) + tremor, aimY + inward * .08F, -.1F * inward);
                set(rightHanded ? model.leftArm : model.rightArm, .32F, 0, -.42F * inward);
            }
            case ELECTRO_OVERCHARGE -> {
                // Fists clenched at the sides, arms locked and shaking harder as the current floods in, then flexed out.
                float age = ClientArmPoseState.ageTicks(id);
                float flood = move(age, 0, ElectroMotion.FLOODED, Ease.SMOOTH), flex = move(age, ElectroMotion.FLOODED, ElectroMotion.FLOODED + 3, Ease.SNAP);
                float shake = Mth.sin(ageInTicks * 3.7F) * (.02F + .05F * flood) * (1 - flex);
                set(model.rightArm, -.18F - .4F * flex + shake, 0, .22F + .5F * flex - shake);
                set(model.leftArm, -.18F - .4F * flex - shake, 0, -.22F - .5F * flex + shake);
            }
            case ELECTRO_GROUND -> {
                // Raised overhead, then driven palm-first down at the ground; the other arm thrown out for balance.
                float drive = move(ClientArmPoseState.ageTicks(id), ElectroMotion.DRIVE, ElectroMotion.DRIVEN, Ease.SNAP);
                set(main, Mth.lerp(drive, -2.85F, -.1F), 0, -.08F * inward);
                set(rightHanded ? model.leftArm : model.rightArm, -.25F - .2F * drive, 0, -.75F * inward);
            }
            case ELECTRO_POINT -> {
                // Two fingers flicked at the surface; the other hand on the hip.
                float flick = Mth.sin(Math.min(1, ClientArmPoseState.ageTicks(id) / 4F) * Mth.PI) * .18F;
                set(main, aimX - flick, aimY, -.05F * inward);
                set(rightHanded ? model.leftArm : model.rightArm, .18F, -inward * .45F, -.55F * inward);
            }
            case ELECTRO_HAUL -> {
                // Counterweight: the arm thrown dead straight at the metal, the other swept back as the body follows.
                float reach = move(ClientArmPoseState.ageTicks(id), 0, 3, Ease.DRIVE);
                set(main, Mth.lerp(reach, -.5F, aimX), aimY, -.04F * inward);
                set(rightHanded ? model.leftArm : model.rightArm, .55F * reach, -inward * .25F, -.45F * inward);
            }
            case MATTER_FORM -> {
                // Both hands raised, palms facing, framing the shape; then pushed apart as it snaps together.
                float age = ClientArmPoseState.ageTicks(id), frame = move(age, 0, AssemblyMotion.FRAMED, Ease.SMOOTH),
                        open = move(age, AssemblyMotion.FRAMED + 1, AssemblyMotion.FORMED, Ease.SMOOTH);
                set(model.rightArm, aimX + .05F, aimY - .32F - .18F * open, .12F + .25F * open);
                set(model.leftArm, aimX + .05F, aimY + .32F + .18F * open, -.12F - .25F * open);
                if (frame < 1) { model.rightArm.xRot = Mth.lerp(frame, -.5F, model.rightArm.xRot); model.leftArm.xRot = Mth.lerp(frame, -.5F, model.leftArm.xRot); }
            }
            case MATTER_FLICK -> {
                // The hand snapped forward from the shoulder, fingers flat; the other drawn back.
                float age = ClientArmPoseState.ageTicks(id), snap = move(age, 0, AssemblyMotion.FLICKED, Ease.SNAP),
                        settle = move(age, AssemblyMotion.FLICK_SETTLING, AssemblyMotion.FLICK_SETTLED, Ease.SMOOTH);
                set(main, Mth.lerp(snap, aimX + .9F, aimX) + .2F * settle, aimY, -.08F * inward);
                set(rightHanded ? model.leftArm : model.rightArm, .35F * snap, -inward * .3F, -.3F * inward);
            }
            case MATTER_PLANT -> {
                // Both palms pressed down toward the ground, then flicked up as the pad locks.
                float age = ClientArmPoseState.ageTicks(id), press = move(age, 0, AssemblyMotion.PRESSED, Ease.SMOOTH),
                        flick = move(age, AssemblyMotion.LOCKING, AssemblyMotion.LOCKED, Ease.SNAP);
                float x = Mth.lerp(press, -.6F, -.15F) - .9F * flick;
                set(model.rightArm, x, -.2F, .35F);
                set(model.leftArm, x, .2F, -.35F);
            }
            case MATTER_RAISE -> {
                // Both arms swept up from low to high as the turrets rise round you.
                // Low, outward is +z on the right arm; overhead it is -z (references/shapes.md), or the hands cross the face.
                float lift = move(ClientArmPoseState.ageTicks(id), 0, AssemblyMotion.RISEN, Ease.SMOOTH);
                set(model.rightArm, Mth.lerp(lift, .2F, -2.7F), 0, Mth.lerp(lift, .9F, -.35F));
                set(model.leftArm, Mth.lerp(lift, .2F, -2.7F), 0, Mth.lerp(lift, -.9F, .35F));
            }
            case MATTER_STRIDE -> {
                // Arms out to the sides, palms down: balancing on air.
                float sway = Mth.sin(ageInTicks * .25F) * .08F;
                set(model.rightArm, -.15F, 0, 1.25F + sway);
                set(model.leftArm, -.15F, 0, -1.25F + sway);
            }
            case MATTER_CALL -> {
                // An open hand held out, then drawn back to the chest: Matter, come home.
                float pull = move(ClientArmPoseState.ageTicks(id), 0, AssemblyMotion.CALLED, Ease.SMOOTH);
                set(main, Mth.lerp(pull, aimX, -1.1F), Mth.lerp(pull, aimY, aimY + inward * .6F), -.1F * inward);
                set(rightHanded ? model.leftArm : model.rightArm, -.2F, 0, -.2F * inward);
            }
            case MATTER_AWAKEN -> {
                // Both hands low before the knees, palms facing, framing a shape too big to hold, trembling; then
                // raised with it and pushed apart; then the main hand stays out, checking, and the other drops.
                float age = ClientArmPoseState.ageTicks(id);
                float frame = move(age, 0, 8, Ease.SMOOTH), shake = Mth.sin(ageInTicks * 2.2F) * .03F * Beats.between(age, 10, AssemblyMotion.AWAKENED);
                float rise = move(age, AssemblyMotion.AWAKENED, AssemblyMotion.AWAKE_RISEN, Ease.SMOOTH);
                float check = move(age, AssemblyMotion.AWAKE_RISEN, AssemblyMotion.AWAKE_CHECKED, Ease.SMOOTH);
                float x = Mth.lerp(frame, 0, -.9F) + Mth.lerp(rise, 0, -.6F);
                ModelPart other = rightHanded ? model.leftArm : model.rightArm;
                set(main, x + shake, inward * Mth.lerp(rise, .3F, .05F) * frame, -inward * Mth.lerp(rise, .1F, .4F) * frame);
                set(other, Mth.lerp(check, x - shake, -.3F), -inward * Mth.lerp(rise, .3F, .05F) * frame * (1 - check),
                        inward * Mth.lerp(rise, .1F, .4F) * frame);
            }
            case ELECTRO_REEL -> {
                // Winchline: the fist yanked back to the shoulder, the elbow driven behind, the other hand forward.
                float yank = smooth(ClientArmPoseState.ageTicks(id) / 3F);
                set(main, Mth.lerp(yank, aimX, -.55F), aimY + inward * .35F * yank, -.35F * inward * yank);
                set(rightHanded ? model.leftArm : model.rightArm, -.9F, -inward * .3F, .1F * inward);
            }
            case MIMIC_TOUCH -> {
                // An open palm laid flat on the person in front of you as the body leans in; the other hand at the heart.
                float reach = move(ClientArmPoseState.ageTicks(id), 0, MimicMotion.REACHED, Ease.SMOOTH);
                set(main, Mth.lerp(reach, -.6F, aimX + .12F), aimY, -.05F * inward);
                set(rightHanded ? model.leftArm : model.rightArm, -1.05F, -inward * .62F, .05F * inward);
            }
            case MIMIC_SHIFT -> {
                // A hand drawn to the heart as the old power goes, then opened outward, half a beat late, as the new one answers.
                float age = ClientArmPoseState.ageTicks(id);
                float draw = move(age, 0, MimicMotion.DRAWN, Ease.SMOOTH);
                float open = move(age, MimicMotion.DRAWN + MimicMotion.LATE, MimicMotion.OPENED, Ease.SMOOTH);
                set(main, Mth.lerp(open, -1.15F * draw, -.75F), Mth.lerp(open, inward * .75F * draw, -inward * .2F),
                        Mth.lerp(open, .05F, -.65F * inward));
                set(rightHanded ? model.leftArm : model.rightArm, -.15F, 0, .12F * inward);
            }
            case MIMIC_LASH -> {
                // The rear hand at the heart; the lead hand drawn to it, then thrown open at the foe like a whip's crack.
                float age = ClientArmPoseState.ageTicks(id);
                float lash = move(age, MimicMotion.COCKED, MimicMotion.LASHED, Ease.SNAP);
                float back = move(age, MimicMotion.LASH_BACK, MimicMotion.LASH_DONE, Ease.SMOOTH);
                float x = Mth.lerp(lash, -1.15F, aimX), y = Mth.lerp(lash, inward * .75F, aimY);
                set(main, Mth.lerp(back, x, -.25F), Mth.lerp(back, y, 0), Mth.lerp(lash, .05F, -.12F * inward));
                set(rightHanded ? model.leftArm : model.rightArm, -1.05F, -inward * .62F, .05F * inward);
            }
            case MIMIC_SURGE -> {
                // Both arms flung wide, palms forward, pushing out a little more on each heartbeat.
                float age = ClientArmPoseState.ageTicks(id);
                float open = move(age, 0, MimicMotion.SURGED, Ease.SNAP), pulse = MimicMotion.heartbeat(age) * .14F;
                set(model.rightArm, Mth.lerp(open, -.3F, -.5F), 0, Mth.lerp(open, .1F, 1.2F + pulse));
                set(model.leftArm, Mth.lerp(open, -.3F, -.5F), 0, Mth.lerp(open, -.1F, -1.2F - pulse));
            }
            case MIMIC_CALM -> {
                // A hand flat on the heart, breathing; the other held out palm down and pressed slowly toward the ground.
                float age = ClientArmPoseState.ageTicks(id);
                float press = move(age, 0, MimicMotion.PRESSED, Ease.SMOOTH), breathe = Mth.sin(ageInTicks * .3F) * .03F;
                set(rightHanded ? model.leftArm : model.rightArm, -1.05F + breathe, -inward * .62F, .05F * inward);
                set(main, Mth.lerp(press, -1.35F, -.35F), inward * .12F, -.1F * inward);
            }
            case MIMIC_ABSORB -> {
                // Both hands reached out toward the friend, then drawn in to the chest.
                float age = ClientArmPoseState.ageTicks(id);
                float reach = move(age, 0, MimicMotion.REACHED, Ease.SMOOTH);
                float pull = move(age, MimicMotion.HOLDING, MimicMotion.PULLED, Ease.SMOOTH);
                float x = Mth.lerp(pull, Mth.lerp(reach, -.4F, aimX), -1.1F);
                set(model.rightArm, x, Mth.lerp(pull, aimY - .12F, -.55F), 0);
                set(model.leftArm, x, Mth.lerp(pull, aimY + .12F, .55F), 0);
            }
            case MIMIC_SENSE -> {
                // A hand on the heart; the other open, low and a little out from the side, still, listening.
                float age = ClientArmPoseState.ageTicks(id);
                float settle = move(age, 0, MimicMotion.SETTLED, Ease.SMOOTH), sway = Mth.sin(ageInTicks * .12F) * .04F * settle;
                set(rightHanded ? model.leftArm : model.rightArm, -1.05F, -inward * .62F, .05F * inward);
                set(main, -.25F * settle + sway, 0, Mth.lerp(settle, 0, -.45F * inward));
            }
            case MIMIC_OPEN -> {
                // Both hands gathered at the heart, then opened wide and low, palms out, to everyone at once.
                float age = ClientArmPoseState.ageTicks(id);
                float in = move(age, -.8F, MimicMotion.GATHERED, Ease.SMOOTH);
                float open = move(age, MimicMotion.GATHERED, MimicMotion.SPREAD, Ease.SMOOTH);
                set(main, Mth.lerp(open, -1.0F * in, -.25F), inward * .8F * in * (1 - open), -inward * 1.25F * open);
                set(rightHanded ? model.leftArm : model.rightArm, Mth.lerp(open, -.9F * in, -.25F),
                        -inward * .75F * in * (1 - open), inward * 1.25F * open);
            }
            case MIMIC_ALL -> {
                // Both hands clasped at the heart, then driven out together at the foes: every voice at once.
                float age = ClientArmPoseState.ageTicks(id);
                float done = move(age, MimicMotion.ALL_BACK, MimicMotion.ALL_DONE, Ease.SMOOTH);
                float in = move(age, -.8F, MimicMotion.CLASPED, Ease.SMOOTH) * (1 - done);
                float out = move(age, MimicMotion.CLASPED, MimicMotion.LOOSED, Ease.DRIVE) * (1 - done);
                set(main, Mth.lerp(out, -1.0F * in, aimX), Mth.lerp(out, inward * .8F * in, aimY + inward * .15F), 0);
                set(rightHanded ? model.leftArm : model.rightArm, Mth.lerp(out, -.9F * in, aimX),
                        Mth.lerp(out, -inward * .75F * in, aimY - inward * .15F), 0);
            }
            case MIMIC_AWAKEN -> {
                // Both hands pressed over the heart as everyone's feelings pour in, shaking harder; then, half a beat
                // late, flung wide and low as it echoes them all back.
                float age = ClientArmPoseState.ageTicks(id);
                float go = move(age, MimicMotion.AWAKENED + MimicMotion.LATE, MimicMotion.AWAKENED + MimicMotion.LATE + 3, Ease.SNAP);
                float shake = Mth.sin(age * 2.3F) * .05F * Beats.between(age, 0, MimicMotion.AWAKENED) * (1 - go);
                set(main, Mth.lerp(go, -1.05F, -.3F) + shake, inward * .8F * (1 - go), -inward * 1.25F * go);
                set(rightHanded ? model.leftArm : model.rightArm, Mth.lerp(go, -.9F, -.3F) - shake, -inward * .75F * (1 - go),
                        inward * 1.25F * go);
            }
            case SPEED_GUARD -> {
                // A boxer's guard, both forearms up at the face, bouncing light on the toes with the body (SpeedMotion).
                float bounce = (float) Beats.wave(ClientArmPoseState.ageTicks(id), SpeedMotion.BOUNCE, .05);
                set(model.rightArm, -1.9F + bounce, -.58F, .1F);
                set(model.leftArm, -1.9F - bounce, .58F, -.1F);
            }
            case SPEED_SPLIT -> {
                // Flung low and wide, flickering between places faster than the eye: the mirage tears loose.
                float age = ClientArmPoseState.ageTicks(id);
                float flicker = age < SpeedMotion.FLICKER ? (float) Beats.wave(age, 1, .14) * (1 - age / SpeedMotion.FLICKER) : 0;
                set(model.rightArm, -.22F + flicker, 0, 1.0F - flicker);
                set(model.leftArm, -.22F - flicker, 0, -1.0F + flicker);
            }
            case SPEED_LUNGE -> {
                // Already driven through along the aim on the press; the other arm thrown back behind the run.
                float drive = move(ClientArmPoseState.ageTicks(id), -.8F, SpeedMotion.ARRIVED, Ease.SNAP);
                set(main, Mth.lerp(drive, aimX + 1.2F, aimX - .06F), aimY, -.04F * inward);
                set(rightHanded ? model.leftArm : model.rightArm, .85F * drive, 0, -.2F * inward);
            }
            case SPEED_AWAKEN -> {
                // Fingertips down by the feet in the set; one arm thrown forward and one back as she goes; both up at the stop.
                float age = ClientArmPoseState.ageTicks(id);
                float set = move(age, 0, SpeedMotion.AWAKENED - 4, Ease.SMOOTH);
                float go = move(age, SpeedMotion.AWAKENED, SpeedMotion.AWAKENED + 1.5F, Ease.SNAP);
                float stop = move(age, SpeedMotion.AWAKENED + 1.5F, SpeedMotion.AWAKENED + 5, Ease.SNAP);
                set(main, Mth.lerp(stop, Mth.lerp(go, -.35F * set, 1.05F), -1.25F), inward * .1F * stop, -.1F * inward);
                set(rightHanded ? model.leftArm : model.rightArm, Mth.lerp(stop, Mth.lerp(go, -.35F * set, -1.15F), -1.1F),
                        -inward * .1F * stop, .1F * inward);
            }
            case SPEED_SKID_BACK, SPEED_SKID_LEFT, SPEED_SKID_RIGHT, SPEED_SKID_STOP ->
                    speedSkid(model, pose, main, rightHanded ? model.leftArm : model.rightArm,
                            rightHanded ? model.rightLeg : model.leftLeg, rightHanded ? model.leftLeg : model.rightLeg,
                            inward, ClientArmPoseState.ageTicks(id));
            case SPEED_WALL_RUN, SPEED_WALL_VAULT, SPEED_WALL_FLIP ->
                    speedWall(model, pose, main, rightHanded ? model.leftArm : model.rightArm,
                            rightHanded ? model.rightLeg : model.leftLeg, rightHanded ? model.leftLeg : model.rightLeg,
                            inward, ClientArmPoseState.ageTicks(id));
            case SPEED_THROW -> {
                // Cocked back over the shoulder, then whipped through like a javelin; the other hand sights the target.
                float age = ClientArmPoseState.ageTicks(id);
                float whip = move(age, SpeedMotion.COCKED, SpeedMotion.WHIPPED, Ease.DRIVE), follow = move(age, SpeedMotion.WHIPPED + 1, 9, Ease.SMOOTH);
                set(main, Mth.lerp(whip, -2.75F, aimX + .35F) + .5F * follow, aimY - inward * .25F * (1 - whip),
                        -.25F * inward * (1 - whip));
                set(rightHanded ? model.leftArm : model.rightArm, Mth.lerp(whip, aimX, .4F), aimY, .1F * inward);
            }
            case SPEED_ESCORT -> {
                // One arm reaching out and round the shoulders beside you; the other pumping back.
                float pump = Mth.sin(ageInTicks * 1.2F) * .25F;
                set(main, -1.25F, inward * .2F, -.62F * inward);
                set(rightHanded ? model.leftArm : model.rightArm, .7F + pump, 0, .08F * inward);
            }
            case SPEED_STILL -> {
                // Open hands held a little out from the sides, perfectly still while the world crawls.
                float settle = move(ClientArmPoseState.ageTicks(id), 0, 4, Ease.SMOOTH);
                set(model.rightArm, -.32F * settle, .12F * settle, .42F * settle);
                set(model.leftArm, -.32F * settle, -.12F * settle, -.42F * settle);
            }
            case SONIC_CRY, SONIC_SCREAM, SONIC_PLUCK, SONIC_CLENCH, SONIC_WALL, SONIC_SHOVE, SONIC_VAULT, SONIC_DIVE,
                    SONIC_GATHER, SONIC_RELEASE, SONIC_CUP, SONIC_SNAP, SONIC_HOWL, SONIC_LISTEN, SONIC_HUM, SONIC_HUSH,
                    SONIC_CONDUCT, SONIC_SING, SONIC_AWAKEN ->
                    sonic(model, pose, main, rightHanded ? model.leftArm : model.rightArm, inward, aimX, aimY,
                            ClientArmPoseState.ageTicks(id), ageInTicks);
            case QUAKE_PALM, QUAKE_PALM_OFF, QUAKE_TUNE, QUAKE_CLENCH, QUAKE_PUNCH_DOWN, QUAKE_PLUNGE, QUAKE_UPHEAVAL, QUAKE_BEAM,
                    QUAKE_FLY, QUAKE_RUMBLE, QUAKE_AFTERSHOCK, QUAKE_FEEL, QUAKE_FRACTURED, QUAKE_UPPERCUT, QUAKE_TRACE, QUAKE_SHELL,
                    QUAKE_BRACE, QUAKE_RELEASE, QUAKE_DASH, QUAKE_TOUCH, QUAKE_ROOT, QUAKE_RECOIL, QUAKE_AWAKEN ->
                    quake(model, pose, main, rightHanded ? model.leftArm : model.rightArm, inward, aimX, aimY,
                            ClientArmPoseState.ageTicks(id), ageInTicks, rightHanded);
            case VIBE_PALM, VIBE_OPEN, VIBE_READ, VIBE_GUARD, VIBE_LOCK, VIBE_LANCE, VIBE_CROSS, VIBE_STEP, VIBE_CHANNEL, VIBE_HOP, VIBE_RIFT, VIBE_AWAKEN,
                    VIBE_BLAST, VIBE_REVERB, VIBE_STREAM, VIBE_PUNCH, VIBE_RETURN, VIBE_MARK ->
                    vibe(pose, main, rightHanded ? model.leftArm : model.rightArm, inward, aimX, aimY, ClientArmPoseState.ageTicks(id));
            case TIME_HALT, TIME_SNAP, TIME_PLANT, TIME_RECALL, TIME_WIND, TIME_FRAME, TIME_THROW, TIME_DRAW, TIME_TURN,
                    TIME_CRUSH, TIME_BLINK, TIME_STILL, TIME_SPLIT, TIME_KNEEL, TIME_KNELT, TIME_SLIP, TIME_EXECUTE ->
                    time(pose, main, rightHanded ? model.leftArm : model.rightArm, inward, aimX, aimY,
                            ClientArmPoseState.ageTicks(id), ageInTicks);
            case DENSITY_BRACE, DENSITY_BURST, DENSITY_PRESS, DENSITY_CLOSE, DENSITY_GRASP ->
                    density(pose, main, rightHanded ? model.leftArm : model.rightArm, inward, aimX, aimY,
                            ClientArmPoseState.ageTicks(id), ageInTicks);
            case EARTH_CROSS -> fighting(model, ArmPose.STYLE_CROSS,
                            main, rightHanded ? model.leftArm : model.rightArm, rightHanded ? model.rightLeg : model.leftLeg,
                            rightHanded ? model.leftLeg : model.rightLeg, inward, aimX, aimY, ClientArmPoseState.ageTicks(id));
            case REGEN_HOOK -> fighting(model, ArmPose.STYLE_HOOK, main, rightHanded ? model.leftArm : model.rightArm,
                            rightHanded ? model.rightLeg : model.leftLeg, rightHanded ? model.leftLeg : model.rightLeg,
                            inward, aimX, aimY, ClientArmPoseState.ageTicks(id));
            case KINETIC_SIDESTEP -> fighting(model, ArmPose.STYLE_SIDESTEP, main, rightHanded ? model.leftArm : model.rightArm,
                            rightHanded ? model.rightLeg : model.leftLeg, rightHanded ? model.leftLeg : model.rightLeg,
                            inward, aimX, aimY, ClientArmPoseState.ageTicks(id));
            case REGEN_MEND, REGEN_OFFER, REGEN_STREAM, REGEN_BRACE, REGEN_LEAP, REGEN_LAND, REGEN_EMBRACE, REGEN_PAYBACK,
                    REGEN_INJECT, REGEN_FLING, REGEN_DRAW, REGEN_PUMP, REGEN_HARDEN, REGEN_RISE, REGEN_COMPRESS,
                    REGEN_DEFY , REGEN_HAYMAKER, REGEN_HEADBUTT, REGEN_TACKLE, REGEN_GUARD, REGEN_AWAKEN ->
                    regen(pose, main, rightHanded ? model.leftArm : model.rightArm, inward, aimX, aimY,
                            ClientArmPoseState.ageTicks(id), ageInTicks);
            case TELE_READ, TELE_SUGGEST, TELE_LINK, TELE_PUPPET, TELE_NIGHTMARE, TELE_COMMAND, TELE_LISTEN, TELE_WEAVE,
                    TELE_PERSUADE, TELE_MEMORY, TELE_HIVE, TELE_AWAKEN ->
                    telepathy(pose, main, rightHanded ? model.leftArm : model.rightArm, inward, aimX, aimY,
                            ClientArmPoseState.ageTicks(id), ageInTicks);
            case FLIGHT_COIL -> {
                float gather = move(ClientArmPoseState.ageTicks(id), 0, FlightMotion.COILED, Ease.SMOOTH);
                float reach = -1.17F + .49F * gather;
                set(model.rightArm, reach, -.16F - .39F * gather, .38F - .17F * gather);
                set(model.leftArm, reach, .16F + .39F * gather, -.38F + .17F * gather);
            }
            case FLIGHT_BRACE -> {
                boolean travel = ClientFlightVisualState.isPlunging(id) || ClientFlightVisualState.isBursting(id);
                float pitch = travel ? -2.95F : -1.12F;
                set(model.rightArm, pitch, -.08F, .11F);
                set(model.leftArm, pitch, .08F, -.11F);
            }
            case FLIGHT_ROLL -> {
                float tuck = Mth.sin(ClientFlightVisualState.rollProgress(id) * Mth.PI);
                set(model.rightArm, -.26F - .65F * tuck, -.09F - .35F * tuck, .48F - .34F * tuck);
                set(model.leftArm, -.26F - .65F * tuck, .09F + .35F * tuck, -.48F + .34F * tuck);
            }
            case FLIGHT_CLAP -> {
                float close = move(ClientArmPoseState.ageTicks(id), 0, FlightMotion.CLAPPED, Ease.SMOOTH);
                set(model.rightArm, -.92F - .28F * close, -.52F * close, .95F - .84F * close);
                set(model.leftArm, -.92F - .28F * close, .52F * close, -.95F + .84F * close);
            }
            case FLIGHT_CAST -> {
                float sweep = Mth.sin(Mth.PI * Beats.between(ClientArmPoseState.ageTicks(id), 0, FlightMotion.CAST));
                set(main, aimX + .35F - .55F * sweep, aimY, -.20F * inward);
                set(rightHanded ? model.leftArm : model.rightArm, -.52F, -inward * .24F, .34F * inward);
            }
            case FLIGHT_LAND -> {
                // One hand slapped to the ground, the other flung back and out for balance; both lifted as she rises.
                float age = ClientArmPoseState.ageTicks(id), rise = move(age, FlightMotion.RISING, FlightMotion.RISEN, Ease.SMOOTH);
                set(main, -.05F - .35F * rise, 0, -inward * .05F);
                set(rightHanded ? model.leftArm : model.rightArm, .9F - .6F * rise, 0, inward * (.6F - .3F * rise));
            }
            case FLIGHT_CALL -> {
                // A hand set on the spot; the other raised over her head, then driven down as the column slams.
                float age = ClientArmPoseState.ageTicks(id);
                float point = move(age, -.8F, FlightMotion.POINTED, Ease.SNAP), slam = move(age, FlightMotion.CALLED - 3, FlightMotion.CALLED, Ease.DRIVE);
                set(main, aimX + .4F * (1 - point), aimY, -.05F * inward);
                set(rightHanded ? model.leftArm : model.rightArm, Mth.lerp(slam, -2.85F, aimX + .1F), aimY * slam,
                        -inward * .25F * (1 - slam));
            }
            case FLIGHT_LIFT -> {
                // Both hands up, holding what she lifts.
                float raise = move(ClientArmPoseState.ageTicks(id), 0, 5, Ease.SMOOTH);
                set(model.rightArm, Mth.lerp(raise, -1.3F, -2.85F), -.12F, 0);
                set(model.leftArm, Mth.lerp(raise, -1.3F, -2.85F), .12F, 0);
            }
            case FLIGHT_UPPERCUT -> {
                // The fist comes up from the hip after the body has uncurled; the other arm pulled back.
                float age = ClientArmPoseState.ageTicks(id);
                float rise = move(age, -.4F, FlightMotion.STRUCK, Ease.DRIVE), ease = move(age, FlightMotion.STRUCK + 3, FlightMotion.STRUCK + 9, Ease.SMOOTH);
                set(main, Mth.lerp(rise, .3F, -3.0F) + .8F * ease, 0, -inward * .08F);
                set(rightHanded ? model.leftArm : model.rightArm, .6F, 0, inward * .3F);
            }
            case FLIGHT_AWAKEN -> {
                // A hand on the ground in the crouch, the other on the knee; flung down and back as she launches.
                float age = ClientArmPoseState.ageTicks(id), go = move(age, FlightMotion.AWAKENED, FlightMotion.AWAKENED + 2, Ease.SNAP);
                set(main, Mth.lerp(go, -.05F, .7F), 0, -inward * Mth.lerp(go, .05F, .3F));
                set(rightHanded ? model.leftArm : model.rightArm, Mth.lerp(go, -.3F, .7F), 0, inward * Mth.lerp(go, .2F, .3F));
            }
            case CRYO_LANCE -> {
                float age=ClientArmPoseState.ageTicks(entity.getId()),draw=smooth(age/CryoMotion.DRAWN),
                        release=move(age,CryoMotion.THROWN-1,CryoMotion.THROWN+.5F,Ease.DRIVE);
                ModelPart brace=rightHanded?model.leftArm:model.rightArm;
                set(main,-.8F-draw*.25F-release*.6F,aimY+inward*(.7F*draw-.8F*release),-inward*.18F);
                set(brace,aimX+.08F,aimY-inward*.12F,inward*.08F);
            }
            case CRYO_GUARD -> {
                float age=ClientArmPoseState.ageTicks(entity.getId()),fold=smooth(age/8F),open=smooth((age-8)/8F);
                set(model.rightArm,-1.1F,-.12F-.52F*fold+.44F*open,.12F+.35F*open);
                set(model.leftArm,-1.1F,.12F+.52F*fold-.44F*open,-.12F-.35F*open);
            }
            case CRYO_SNAP -> {
                float age=ClientArmPoseState.ageTicks(entity.getId()),pull=smooth(age/4F),snap=smooth((age-4)/4F);
                set(model.rightArm,-1.25F-.25F*pull+1.1F*snap,-.12F,.10F+.32F*snap);
                set(model.leftArm,-1.25F-.25F*pull+1.1F*snap,.12F,-.10F-.32F*snap);
            }
            case CRYO_LOOM -> {
                float weave=Mth.sin(ClientArmPoseState.ageTicks(entity.getId())*.45F)*.18F;
                set(model.rightArm,-1.05F+weave,-.18F+weave*.4F,.18F);
                set(model.leftArm,-1.05F-weave,.18F+weave*.4F,-.18F);
            }
            case CRYO_SHELTER -> {
                float cradle=smooth(ClientArmPoseState.ageTicks(entity.getId())/12F);
                set(model.rightArm,-.7F-cradle*.35F,-.48F+cradle*.13F,.22F);
                set(model.leftArm,-.7F-cradle*.35F,.48F-cradle*.13F,-.22F);
            }
            case CRYO_STARS -> {
                float open=smooth(ClientArmPoseState.ageTicks(entity.getId())/14F);
                set(model.rightArm,aimX+.12F,aimY-.08F+open*.9F,.06F);
                set(model.leftArm,aimX+.12F,aimY+.08F-open*.9F,-.06F);
            }
            case CRYO_WEAVE -> {
                float age = ClientArmPoseState.ageTicks(entity.getId());
                float brace = smooth(age / 3F), tremor = Mth.sin(age * .72F) * .025F;
                set(model.rightArm, aimX + (1 - brace) * .42F + tremor, aimY + .06F, .04F);
                set(model.leftArm, aimX + (1 - brace) * .42F - tremor, aimY - .06F, -.04F);
            }
            case CRYO_SCULPT -> {
                float lift = smooth(ClientArmPoseState.ageTicks(entity.getId()) / 18F);
                set(model.rightArm, -.45F - lift * .9F, -.15F + lift * .45F, .12F);
                set(model.leftArm, -.45F - lift * .9F, .15F - lift * .45F, -.12F);
            }
            case CRYO_PRISON -> {
                float close = smooth(ClientArmPoseState.ageTicks(entity.getId()) / 14F);
                set(model.rightArm, aimX + .12F, aimY - .42F + close * .3F, .20F - close * .12F);
                set(model.leftArm, aimX + .12F, aimY + .42F - close * .3F, -.20F + close * .12F);
            }
            case CRYO_SHATTER -> {
                // Thrown open on the hit.
                float snap = move(ClientArmPoseState.ageTicks(entity.getId()), -.8F, CryoMotion.ARRIVED, Ease.SNAP);
                set(model.rightArm, -1.2F + snap * .5F, -.1F + snap * .9F, .08F + snap * .25F);
                set(model.leftArm, -1.2F + snap * .5F, .1F - snap * .9F, -.08F - snap * .25F);
            }
            case CRYO_WHITEOUT -> {
                float rise = smooth(ClientArmPoseState.ageTicks(entity.getId()) / CryoMotion.ROSE);
                set(model.rightArm, -.65F - rise * .65F, -.12F + rise * 1.05F, .08F);
                set(model.leftArm, -.65F - rise * .65F, .12F - rise * 1.05F, -.08F);
            }
            case CRYO_JAB, CRYO_CROSS -> fighting(model, pose == ArmPose.CRYO_JAB ? ArmPose.STYLE_JAB : ArmPose.STYLE_CROSS, main,
                            rightHanded ? model.leftArm : model.rightArm, rightHanded ? model.rightLeg : model.leftLeg,
                            rightHanded ? model.leftLeg : model.rightLeg, inward, aimX, aimY, ClientArmPoseState.ageTicks(id));
            case CRYO_GROUND -> {
                // Both palms flat on the ice under a body folded down to them, both aimed so the turn doesn't carry them
                // (one thrown back, xRot .6 or 0, rose behind her back: the 30-degree turn carries the rear shoulder round).
                float age = ClientArmPoseState.ageTicks(id);
                float on = move(age, -.8F, 1.5F, Ease.SNAP) * (1 - move(age, 10, 14, Ease.SMOOTH));
                set(main, -.12F * on, inward * .1F * on, -inward * .06F * on);
                set(rightHanded ? model.leftArm : model.rightArm, -.12F * on, -inward * .1F * on, inward * .06F * on);
            }
            case ELECTRO_AWAKEN -> {
                // Fists clenched at the chest, jittering harder as the current climbs; then thrown up in a V at the sky.
                float age = ClientArmPoseState.ageTicks(id), up = move(age, com.jayptucker.heroesevolved.electro.ElectroMotion.AWAKENED, com.jayptucker.heroesevolved.electro.ElectroMotion.AWAKENED + 2, Ease.SNAP);
                float jitter = Mth.sin(age * 2.6F) * .05F * Beats.between(age, 0, com.jayptucker.heroesevolved.electro.ElectroMotion.AWAKENED) * (1 - up);
                set(main, Mth.lerp(up, -1.0F, -2.5F) + jitter, inward * .8F * (1 - up), inward * .55F * up);
                set(rightHanded ? model.leftArm : model.rightArm, Mth.lerp(up, -1.0F, -2.5F) - jitter, -inward * .8F * (1 - up),
                        -inward * .55F * up);
            }
            case CRYO_AWAKEN -> {
                // Hugging herself and shaking as the cold climbs; then flung low and wide as the dome breaks out.
                float age = ClientArmPoseState.ageTicks(id), go = move(age, CryoMotion.AWAKENED, CryoMotion.AWAKENED + 2, Ease.SNAP);
                float shiver = Mth.sin(age * 2.1F) * .04F * Beats.between(age, 0, CryoMotion.AWAKENED) * (1 - go);
                set(main, Mth.lerp(go, -1.0F, -.25F) + shiver, inward * .8F * (1 - go), -inward * 1.1F * go);
                set(rightHanded ? model.leftArm : model.rightArm, Mth.lerp(go, -1.0F, -.25F) - shiver, -inward * .8F * (1 - go),
                        inward * 1.1F * go);
            }
            case CRYO_SURF -> {
                set(model.rightArm, -.8F, -.2F, .18F);
                set(model.leftArm, -.35F, .15F, -.65F);
            }

            case FORCE_JAB, FORCE_CROSS -> fighting(model, pose == ArmPose.FORCE_JAB ? ArmPose.STYLE_JAB : ArmPose.STYLE_CROSS, main,
                            rightHanded ? model.leftArm : model.rightArm, rightHanded ? model.rightLeg : model.leftLeg,
                            rightHanded ? model.leftLeg : model.rightLeg, inward, aimX, aimY, ClientArmPoseState.ageTicks(id));
            case FORCE_FLIP -> firebend(model, entity, ArmPose.FIRE_FLIP, main, rightHanded ? model.leftArm : model.rightArm,
                            rightHanded ? model.rightLeg : model.leftLeg, rightHanded ? model.leftLeg : model.rightLeg,
                            inward, aimX, aimY, ClientArmPoseState.ageTicks(id));
            case FORCE_SIDESTEP -> fighting(model, ArmPose.STYLE_SIDESTEP, main, rightHanded ? model.leftArm : model.rightArm,
                            rightHanded ? model.rightLeg : model.leftLeg, rightHanded ? model.leftLeg : model.rightLeg,
                            inward, aimX, aimY, ClientArmPoseState.ageTicks(id));
            case SUN_CRESCENT -> {
                // The heel goes low across her, then up and out: the same way its arc of light is drawn. The arms go
                // against it, one across the chest and one flung back.
                float age = ClientArmPoseState.ageTicks(id);
                float lift = move(age, -.6F, 2, Ease.SNAP) * (1 - move(age, 7, com.jayptucker.heroesevolved.sunborn.SunbornMotion.CRESCENT_DOWN, Ease.SMOOTH)),
                        swept = move(age, .5F, com.jayptucker.heroesevolved.sunborn.SunbornMotion.CRESCENT_SWEPT, Ease.SMOOTH);
                ModelPart off = rightHanded ? model.leftArm : model.rightArm;
                set(rightHanded ? model.rightLeg : model.leftLeg, -Mth.lerp(swept, .75F, 1.95F) * lift,
                        inward * Mth.lerp(swept, .75F, -.7F) * lift, 0);
                set(rightHanded ? model.leftLeg : model.rightLeg, .1F * lift, 0, inward * .06F * lift);
                set(main, Mth.lerp(swept, -.5F, -1.15F) * lift, inward * Mth.lerp(swept, -.2F, .75F) * lift, 0);
                set(off, Mth.lerp(swept, -.9F, .55F) * lift, 0, inward * Mth.lerp(swept, .3F, .95F) * lift);
            }
            // Lodestone's blows throw the shared arms and legs; only the body is theirs (AuroraMotion).
            case AURORA_JAB, AURORA_CROSS -> fighting(model, pose == ArmPose.AURORA_JAB ? ArmPose.STYLE_JAB : ArmPose.STYLE_CROSS, main,
                            rightHanded ? model.leftArm : model.rightArm, rightHanded ? model.rightLeg : model.leftLeg,
                            rightHanded ? model.leftLeg : model.rightLeg, inward, aimX, aimY, ClientArmPoseState.ageTicks(id));
            case AURORA_KICK, AURORA_SWEEP, AURORA_BACKFLIP -> firebend(model, entity,
                            pose == ArmPose.AURORA_SWEEP ? ArmPose.FIRE_SWEEP_KICK : pose == ArmPose.AURORA_BACKFLIP ? ArmPose.FIRE_FLIP : ArmPose.FIRE_KICK,
                            main, rightHanded ? model.leftArm : model.rightArm,
                            rightHanded ? model.rightLeg : model.leftLeg, rightHanded ? model.leftLeg : model.rightLeg,
                            inward, aimX, aimY, ClientArmPoseState.ageTicks(id));
            // Vibe's kick and sidestep throw the shared arms and legs; only the body is theirs (VibeMotion).
            case VIBE_KICK -> firebend(model, entity, ArmPose.FIRE_KICK, main, rightHanded ? model.leftArm : model.rightArm,
                            rightHanded ? model.rightLeg : model.leftLeg, rightHanded ? model.leftLeg : model.rightLeg,
                            inward, aimX, aimY, ClientArmPoseState.ageTicks(id));
            case VIBE_SIDESTEP -> fighting(model, ArmPose.STYLE_SIDESTEP, main, rightHanded ? model.leftArm : model.rightArm,
                            rightHanded ? model.rightLeg : model.leftLeg, rightHanded ? model.leftLeg : model.rightLeg,
                            inward, aimX, aimY, ClientArmPoseState.ageTicks(id));
            case FORCE_GROUND -> {
                // The main palm flat on the floor under a body folded down to it (aimed, so the turn doesn't carry it);
                // the other forearm stays up across the chest, sheltering.
                float age = ClientArmPoseState.ageTicks(id);
                float on = move(age, -.8F, 1.5F, Ease.SNAP) * (1 - move(age, 10, 14, Ease.SMOOTH));
                set(main, -.12F * on, inward * .1F * on, -inward * .06F * on);
                set(rightHanded ? model.leftArm : model.rightArm, -1.5F * on, -inward * .9F * on, inward * .1F * on);
            }
            case FORCE_AWAKEN -> {
                // Forearms crossed in front of the face, shaking harder as the field builds; then thrown open, low and wide.
                float age = ClientArmPoseState.ageTicks(id);
                float go = move(age, com.jayptucker.heroesevolved.invisibility.ForceMotion.AWAKENED, com.jayptucker.heroesevolved.invisibility.ForceMotion.AWAKENED + 2, Ease.SNAP);
                float shake = Mth.sin(age * 2.3F) * .05F * Beats.between(age, 0, com.jayptucker.heroesevolved.invisibility.ForceMotion.AWAKENED) * (1 - go);
                set(main, Mth.lerp(go, -1.75F, -.5F) + shake, inward * .75F * (1 - go), -inward * 1.2F * go);
                set(rightHanded ? model.leftArm : model.rightArm, Mth.lerp(go, -1.55F, -.5F) - shake, -inward * .75F * (1 - go),
                        inward * 1.2F * go);
            }
            case FORCE_SHIELD -> {
                float age = ClientArmPoseState.ageTicks(entity.getId());
                float open = smooth(age / 4F), sway = Mth.sin(age * .2F) * .03F;
                set(model.rightArm, aimX + .1F - open * .05F + sway, aimY - .12F - open * .16F, .08F + open * .12F);
                set(model.leftArm, aimX + .1F - open * .05F - sway, aimY + .12F + open * .16F, -.08F - open * .12F);
            }
            case FORCE_PUSH -> {
                float age = ClientArmPoseState.ageTicks(entity.getId());
                float draw = smooth(age / 2F) * (1 - smooth((age - 2) / 2F)), recover = smooth((age - 6) / 6F);
                set(model.rightArm, aimX + .55F * draw + .25F * recover, aimY - .1F, .06F + .1F * draw);
                set(model.leftArm, aimX + .55F * draw + .25F * recover, aimY + .1F, -.06F - .1F * draw);
            }
            case FORCE_BUILD -> {
                float sweep = smooth(ClientArmPoseState.ageTicks(entity.getId()) / 10F);
                set(model.rightArm, -.45F - sweep * .55F, -.2F + sweep * .05F, .1F + sweep * .55F);
                set(model.leftArm, -.45F - sweep * .55F, .2F - sweep * .05F, -.1F - sweep * .55F);
            }
            case FORCE_BUBBLE -> {
                float open = smooth(ClientArmPoseState.ageTicks(entity.getId()) / 6F);
                ModelPart off = rightHanded ? model.leftArm : model.rightArm;
                set(main, aimX + .2F * (1 - open), aimY, -inward * (.05F + .1F * open));
                set(off, -.55F - .25F * open, -inward * .25F, inward * .3F);
            }
            case FORCE_CRUSH -> {
                float age = ClientArmPoseState.ageTicks(entity.getId());
                float close = smooth(age / 8F), shake = Mth.sin(age * 2.1F) * .03F * close;
                set(model.rightArm, aimX + .05F + shake, aimY - .35F + close * .3F, .2F - close * .1F);
                set(model.leftArm, aimX + .05F - shake, aimY + .35F - close * .3F, -.2F + close * .1F);
            }
            case FORCE_NOVA -> {
                float age = ClientArmPoseState.ageTicks(entity.getId());
                float gather = smooth(age / 12F), fling = smooth((age - 20) / 3F);
                set(model.rightArm, -1.15F * gather * (1 - fling) - .5F * fling, .5F * gather * (1 - fling), .1F + 1.3F * fling);
                set(model.leftArm, -1.15F * gather * (1 - fling) - .5F * fling, -.5F * gather * (1 - fling), -.1F - 1.3F * fling);
            }
            case OPTICAL_SPLIT, OPTICAL_VEIL, OPTICAL_DISPERSE -> {
                float age = ClientArmPoseState.ageTicks(entity.getId());
                float open = smooth(age / (pose == ArmPose.OPTICAL_DISPERSE ? 9F : 16F));
                float spread = pose == ArmPose.OPTICAL_DISPERSE ? .8F : .45F;
                float height = pose == ArmPose.OPTICAL_VEIL ? -.85F + open * .5F : -1.15F + open * .15F;
                set(model.rightArm, height, -.35F + open * .28F, .06F + open * spread);
                set(model.leftArm, height, .35F - open * .28F, -.06F - open * spread);
            }
            case FIRE_LASH -> {
                float age = ClientArmPoseState.ageTicks(entity.getId());
                float wind = move(age, 0, PyroMotion.WOUND, Ease.SMOOTH), snap = move(age, PyroMotion.WOUND, PyroMotion.SNAPPED, Ease.SNAP),
                        recover = move(age, PyroMotion.LASH_RECOVERING, PyroMotion.LASH_RECOVERED, Ease.SMOOTH);
                ModelPart brace = rightHanded ? model.leftArm : model.rightArm;
                set(main, -.45F - wind * .5F - snap * .9F + recover * .5F,
                        aimY + inward * (.7F * wind - .8F * snap + .25F * recover),
                        -inward * (.3F * wind - .22F * snap));
                set(brace, -.55F, -inward * .2F, inward * .2F);
            }
            case FIRE_FORGE -> {
                float age = ClientArmPoseState.ageTicks(entity.getId());
                float gather = move(age, 0, PyroMotion.GATHERED, Ease.SMOOTH), breathe = Mth.sin(age * .3F) * .025F;
                set(model.rightArm, -1.0F - gather * .35F + breathe, -.35F + gather * .12F, .16F);
                set(model.leftArm, -1.0F - gather * .35F - breathe, .35F - gather * .12F, -.16F);
            }
            case FIRE_RELEASE -> {
                float age = ClientArmPoseState.ageTicks(entity.getId());
                float thrust = move(age, 0, PyroMotion.DRIVEN, Ease.SNAP) * (1 - move(age, PyroMotion.HELD_OUT, PyroMotion.DRAWN, Ease.SMOOTH));
                ModelPart brace = rightHanded ? model.leftArm : model.rightArm;
                set(main, aimX + .82F * (1 - thrust), aimY + inward * .08F, -inward * .12F);
                set(brace, -.62F - .25F * thrust, -inward * .31F, inward * .33F);
            }
            case FIRE_BREATH -> {
                float age = ClientArmPoseState.ageTicks(entity.getId());
                float pressure = Mth.sin(age * .60F) * .09F;
                set(model.rightArm, aimX + .48F + pressure, aimY - .31F, .13F);
                set(model.leftArm, aimX + .48F - pressure, aimY + .31F, -.13F);
            }
            case FIRE_SHEPHERD -> {
                float age = ClientArmPoseState.ageTicks(entity.getId());
                float right = .5F + .5F * Mth.sin(age * .3F), left = 1 - right;
                set(model.rightArm, -1.2F + right * .55F, -.45F + right * .3F, .3F);
                set(model.leftArm, -1.2F + left * .55F, .45F - left * .3F, -.3F);
            }
            case FIRE_CAUTERIZE -> {
                float age = ClientArmPoseState.ageTicks(entity.getId());
                float open = move(age, PyroMotion.BOWED, PyroMotion.SEALED, Ease.SMOOTH);
                set(model.rightArm, -1.1F + open * .4F, -.65F * (1 - open), .12F + open * 1.0F);
                set(model.leftArm, -1.1F + open * .4F, .65F * (1 - open), -.12F - open * 1.0F);
            }
            case FIRE_SUN -> {
                float age = ClientArmPoseState.ageTicks(entity.getId());
                float lift = move(age, 0, PyroMotion.LIFTED, Ease.SMOOTH), pulse = Mth.sin(age * .24F) * .025F;
                set(model.rightArm, -1.1F - lift * 1.85F + pulse, -.2F * (1 - lift), .18F - lift * .5F);
                set(model.leftArm, -1.1F - lift * 1.85F - pulse, .2F * (1 - lift), -.18F + lift * .5F);
            }
            case FIRE_SWEEP -> {
                float age = ClientArmPoseState.ageTicks(entity.getId());
                float sweep = move(age, 0, PyroMotion.SWEPT, Ease.SMOOTH);
                set(model.rightArm, -.5F - sweep * .7F, -.5F + sweep * .65F, .2F + sweep * .45F);
                set(model.leftArm, -.5F - sweep * .7F, .5F - sweep * .65F, -.2F - sweep * .45F);
            }
            case FIRE_DIVE -> {
                float age = ClientArmPoseState.ageTicks(entity.getId());
                float tuck = move(age, 0, PyroMotion.DIVE_TUCKED, Ease.SMOOTH), plunge = move(age, PyroMotion.PLUNGING, PyroMotion.PLUNGED, Ease.SNAP);
                set(model.rightArm, -.85F - tuck * .28F + plunge * 1.65F, -.35F + plunge * .26F, .21F);
                set(model.leftArm, -.85F - tuck * .28F + plunge * 1.65F, .35F - plunge * .26F, -.21F);
            }
            case FIRE_RISE -> {
                // Phoenix: thrown up overhead with the bird, then eased down to the shoulders.
                float age = ClientArmPoseState.ageTicks(entity.getId());
                float up = move(age, 0, PyroMotion.RISEN_UP, Ease.SNAP) * (1 - .45F * move(age, PyroMotion.RISE_HOLD, PyroMotion.RISE_DOWN, Ease.SMOOTH));
                set(model.rightArm, Mth.lerp(up, -.6F, -2.9F), Mth.lerp(up, -.3F, 0), Mth.lerp(up, .1F, -.35F));
                set(model.leftArm, Mth.lerp(up, -.6F, -2.9F), Mth.lerp(up, .3F, 0), -Mth.lerp(up, .1F, -.35F));
                // Overhead, outward is the other sign from a low arm's (references/shapes.md); the old shared ARMS_RAISED's crossed the fists over the face.
            }
            case FIRE_AWAKEN -> {
                // Fists drawn in to the belly, shaking harder with each breath; thrown wide as the fire breaks out
                // (wide is a side swing on a low arm), then lowered into the stance.
                float age = ClientArmPoseState.ageTicks(entity.getId());
                float shake = Mth.sin(ageInTicks * 2.4F) * .05F * Beats.between(age, 0, PyroMotion.AWAKENED);
                float open = move(age, PyroMotion.AWAKENED, PyroMotion.AWAKE_OPEN, Ease.SNAP)
                        * (1 - .5F * move(age, PyroMotion.AWAKE_HELD, PyroMotion.AWAKE_SETTLED, Ease.SMOOTH));
                set(model.rightArm, Mth.lerp(open, -.8F, -.55F) + shake, Mth.lerp(open, -.55F, 0), Mth.lerp(open, .05F, 2.0F));
                set(model.leftArm, Mth.lerp(open, -.8F, -.55F) - shake, Mth.lerp(open, .55F, 0), -Mth.lerp(open, .05F, 2.0F));
            }
            case EARTH_STANCE, EARTH_LIFT, EARTH_STRIKE, EARTH_STOMP, EARTH_RAISE, EARTH_WALL, EARTH_SHOVE, EARTH_HEAVE,
                    EARTH_SLAM, EARTH_CLAW, EARTH_GAUNTLET, EARTH_SURF, EARTH_LISTEN, EARTH_CRUSH, EARTH_TENT, EARTH_SLIDE_LEFT,
                    EARTH_SLIDE_RIGHT, EARTH_AWAKEN ->
                    earthbend(pose, main, rightHanded ? model.leftArm : model.rightArm,
                            rightHanded ? model.rightLeg : model.leftLeg, rightHanded ? model.leftLeg : model.rightLeg,
                            inward, aimX, aimY, ClientArmPoseState.ageTicks(id), ageInTicks, rightHanded);
            case FIRE_JAB, FIRE_CROSS, FIRE_KICK, FIRE_SWEEP_KICK, FIRE_STEP, FIRE_FLIP, FIRE_PALM ->
                    firebend(model, entity, pose, main, rightHanded ? model.leftArm : model.rightArm,
                            rightHanded ? model.rightLeg : model.leftLeg, rightHanded ? model.leftLeg : model.rightLeg,
                            inward, aimX, aimY, ClientArmPoseState.ageTicks(id));
            case ELECTRO_JAB, ELECTRO_CROSS, ELECTRO_CLAP, ELECTRO_SLAM, ELECTRO_STEP, ELECTRO_FLASH ->
                    lightningStyle(model, entity, pose, main, rightHanded ? model.leftArm : model.rightArm,
                            rightHanded ? model.rightLeg : model.leftLeg, rightHanded ? model.leftLeg : model.rightLeg,
                            inward, aimX, aimY, ClientArmPoseState.ageTicks(id));
            case STYLE_JAB, STYLE_CROSS, SPEED_FLURRY, STYLE_HOOK, CRYO_UPPERCUT,
                    VIBE_GROUND, SPEED_SLIDE, STYLE_SIDESTEP, KINETIC_BACKSTEP, CRYO_SPIN, KINETIC_SWAT, KINETIC_SWAT_OFF, KINETIC_LIFT ->
                    fighting(model, pose, main, rightHanded ? model.leftArm : model.rightArm,
                            rightHanded ? model.rightLeg : model.leftLeg, rightHanded ? model.leftLeg : model.rightLeg,
                            inward, aimX, aimY, ClientArmPoseState.ageTicks(id));
            case WATER_WHIP, WATER_SNARE, WATER_HEAVE, WATER_OCTOPUS, WATER_BURST, WATER_SURF, WATER_LEAP, WATER_CALL,
                    WATER_LASH, WATER_BACKHAND, WATER_DAGGERS, WATER_WHEEL, WATER_FLOW, WATER_VAULT,
                    WATER_PUSH, WATER_RAISE, WATER_HEAL, WATER_AWAKEN ->
                    waterbend(model, entity, pose, main, rightHanded ? model.leftArm : model.rightArm,
                            rightHanded ? model.rightLeg : model.leftLeg, rightHanded ? model.leftLeg : model.rightLeg,
                            inward, aimX, aimY, ClientArmPoseState.ageTicks(id));
            case SHIFT_STUDY -> {
                // Two fingers at the temple, tapping as the shape is learned; the other arm folded under the elbow.
                float age = ClientArmPoseState.ageTicks(id);
                float raise = move(age, 0, ShapeMotion.STUDIED, Ease.SMOOTH), tap = Mth.sin(age * .9F) * .04F * raise;
                set(main, -2.45F * raise + tap, inward * .18F * raise, -inward * .62F * raise);
                set(rightHanded ? model.leftArm : model.rightArm, -1.0F * raise, -inward * .78F * raise, inward * .05F);
            }
            case SHIFT_SWEEP -> {
                // A palm raised before the face and drawn down over it, the plates following the hand.
                float age = ClientArmPoseState.ageTicks(id);
                float raise = move(age, 0, ShapeMotion.FACED, Ease.SMOOTH), sweep = move(age, ShapeMotion.FACED, ShapeMotion.SWEPT, Ease.SMOOTH);
                set(main, -2.6F * raise + 2.05F * sweep, inward * .5F * raise * (1 - .4F * sweep), inward * .22F * raise);
                set(rightHanded ? model.leftArm : model.rightArm, -.2F * raise, 0, -inward * .28F * raise);
            }
            case SHIFT_LUNGE -> {
                // The arm thrown straight along the aim as it lengthens; the other drawn back for balance.
                float age = ClientArmPoseState.ageTicks(id);
                float throwOut = move(age, 0, ShapeMotion.LUNGED, Ease.SNAP) * (1 - move(age, ShapeMotion.LUNGE_HELD, ShapeMotion.LUNGE_BACK, Ease.SMOOTH));
                set(main, Mth.lerp(throwOut, -.4F, aimX), aimY * throwOut, -.04F * inward);
                set(rightHanded ? model.leftArm : model.rightArm, .45F * throwOut, 0, -inward * .2F * throwOut);
            }
            case SHIFT_TOUCH -> {
                // An open palm pressed to the creature; the other hand loose at the side.
                float reach = move(ClientArmPoseState.ageTicks(id), 0, ShapeMotion.TOUCHED, Ease.SMOOTH);
                set(main, Mth.lerp(reach, -.6F, aimX + .1F), aimY, -.05F * inward);
                set(rightHanded ? model.leftArm : model.rightArm, -.25F, 0, -inward * .15F);
            }
            case SHIFT_SHED -> {
                // Shoulders rolled back as you step out of a shell: both arms swung back and out, then loose again.
                float age = ClientArmPoseState.ageTicks(id);
                float roll = move(age, 0, ShapeMotion.SHED, Ease.SNAP) * (1 - move(age, ShapeMotion.SHED_EASING, ShapeMotion.SHED_EASED, Ease.SMOOTH));
                set(model.rightArm, .85F * roll, 0, .35F * roll);
                set(model.leftArm, .85F * roll, 0, -.35F * roll);
            }
            case SHIFT_REFLECT -> {
                // A flat palm raised between you and your attacker, like a mirror held up; the other arm drawn in.
                float age = ClientArmPoseState.ageTicks(id);
                float raise = move(age, 0, ShapeMotion.UP, Ease.SNAP) * (1 - move(age, ShapeMotion.HELD, ShapeMotion.LET_GO, Ease.SMOOTH));
                set(main, Mth.lerp(raise, -.3F, aimX - .15F), aimY * raise, inward * .1F * raise);
                set(rightHanded ? model.leftArm : model.rightArm, -.7F * raise, -inward * .5F * raise, 0);
            }
            case SHIFT_GUARD -> {
                // Forearms crossed over the chest as the plates lock on, held, then let go.
                float age = ClientArmPoseState.ageTicks(id);
                float cross = move(age, 0, ShapeMotion.UP, Ease.SNAP) * (1 - move(age, ShapeMotion.HELD, ShapeMotion.LET_GO, Ease.SMOOTH));
                set(model.rightArm, -1.35F * cross, -.75F * cross, 0);
                set(model.leftArm, -1.35F * cross, .75F * cross, 0);
            }
            case SHIFT_SLAM -> {
                // Both fists raised high and driven down to the ground.
                float age = ClientArmPoseState.ageTicks(id);
                float raise = move(age, 0, ShapeMotion.RAISED, Ease.SMOOTH), drive = move(age, ShapeMotion.RAISED, ShapeMotion.DRIVEN, Ease.SNAP);
                float x = Mth.lerp(drive, -2.9F * raise, -.3F);
                set(model.rightArm, x, -.2F, .15F);
                set(model.leftArm, x, .2F, -.15F);
            }
            case SHIFT_NIGHTMARE -> {
                // Arms flung wide and up as the nightmare rears, held, then dropped.
                float age = ClientArmPoseState.ageTicks(id);
                float fling = move(age, 0, ShapeMotion.FLUNG, Ease.SNAP) * (1 - move(age, ShapeMotion.REARED, ShapeMotion.DROPPED, Ease.SMOOTH)), shake = Mth.sin(age * 1.9F) * .04F * fling;
                set(model.rightArm, -.6F * fling + shake, 0, 1.75F * fling);
                set(model.leftArm, -.6F * fling - shake, 0, -1.75F * fling);
            }
            case SHIFT_AWAKEN -> {
                // Fingers pressed to the temple, the other arm hugged round the ribs, while the change comes; then both
                // thrown open low and wide as it unrolls (wide is a side swing on a low arm), and let hang.
                float age = ClientArmPoseState.ageTicks(id);
                float press = move(age, 0, 6, Ease.SMOOTH), open = move(age, ShapeMotion.AWAKENED, ShapeMotion.AWAKE_OPEN, Ease.SMOOTH)
                        * (1 - .7F * move(age, ShapeMotion.AWAKE_OPEN + 4, ShapeMotion.AWAKE_SETTLED, Ease.SMOOTH));
                float out = move(age, ShapeMotion.AWAKENED, ShapeMotion.AWAKENED + 2, Ease.SMOOTH);
                set(main, Mth.lerp(out, -2.35F * press, -.35F), Mth.lerp(out, inward * .1F * press, 0),
                        Mth.lerp(out, inward * .55F * press, -inward * 1.3F * open));
                set(rightHanded ? model.leftArm : model.rightArm, Mth.lerp(out, -.9F * press, -.35F),
                        Mth.lerp(out, -inward * .65F * press, 0), Mth.lerp(out, 0, inward * 1.3F * open));
            }
            case TWO_HANDS -> {
                set(model.rightArm, aimX, aimY - 0.15F, 0);
                set(model.leftArm, aimX, aimY + 0.15F, 0);
            }
            case WIND_ARMS -> {
                // Both arms straight out along the aim, each hand whipping round a tight circle (the two turning
                // opposite ways), so a funnel of wind spins off each palm.
                float spin = ageInTicks * 1.9F, r = .3F;
                set(model.rightArm, aimX + Mth.sin(spin) * r, aimY - .06F + Mth.cos(spin) * r, 0);
                set(model.leftArm, aimX + Mth.sin(-spin) * r, aimY + .06F + Mth.cos(-spin) * -r, 0);
            }
            case KINETIC_GATHER -> {
                float pull = .5F + .5F * Mth.sin(ClientArmPoseState.ageTicks(entity.getId()) * .38F);
                set(model.rightArm, -1.32F + pull * .42F, aimY * .35F - .22F, .32F);
                set(model.leftArm, -1.32F + (1 - pull) * .42F, aimY * .35F + .22F, -.32F);
            }
            case KINETIC_HOLD -> {
                float tension = Mth.sin(ageInTicks * 2.3F) * .014F;
                ModelPart brace = rightHanded ? model.leftArm : model.rightArm;
                set(main, aimX + .16F + tension, aimY + inward * .12F, -inward * .12F);
                set(brace, -.92F - tension, aimY * .35F - inward * .25F, inward * .4F);
            }
            case EARTH_SINK -> {
                set(model.rightArm, -.25F, 0, .55F);
                set(model.leftArm, -.25F, 0, -.55F);
            }
            case KINETIC_RELEASE -> {
                float releaseAge = ClientArmPoseState.ageTicks(entity.getId());
                float thrust = move(releaseAge, -.8F, KineticMotion.ARRIVED, Ease.SNAP) * (1 - move(releaseAge, 4, 10, Ease.SMOOTH));
                ModelPart brace = rightHanded ? model.leftArm : model.rightArm;
                set(main, aimX + .18F - thrust * .3F, aimY + inward * .06F, -inward * .08F);
                set(brace, aimX + .75F - thrust * .32F, aimY - inward * .3F, inward * .28F);
            }
        }

        // setupAnim copied the limbs onto the skin's outer layer before we moved them; copy again. The legs too: the
        // earth gestures and Quake's rooted stance once left the outer trousers standing straight.
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }

    /**
     * A player carried in someone's arms: the arm on the carrier's side goes up around their neck,
     * the other rests across the body, and the legs fold over the carrier's arm.
     */
    private static void carried(PlayerModel<?> model, int side) {
        ModelPart hug = side > 0 ? model.rightArm : model.leftArm, rest = side > 0 ? model.leftArm : model.rightArm;
        set(hug, -2.1F, side * .25F, side * .9F);
        set(rest, -.55F, side * -.2F, side * .35F);
        set(model.rightLeg, -1.25F, .12F, .04F);
        set(model.leftLeg, -1.1F, -.12F, -.04F);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }

    /**
     * Sonic Resonance's arms. Her body is {@link SonicMotion}, on the same beats; every move acts on the key press, so the
     * arms are already most of the way there at age 0 (a move started before 0) and the drama comes after. Where both
     * arms do the same thing, the other one is a little behind or a little different, never a mirror.
     */
    private static void sonic(PlayerModel<?> model, ArmPose pose, ModelPart main, ModelPart off, float inward,
                              float aimX, float aimY, float age, float ageInTicks) {
        switch (pose) {
            case SONIC_CRY -> {
                // The voice goes out and the arms are thrown back by it, fists low and wide, the other a beat behind.
                float out = move(age, -.8F, SonicMotion.VOICE, Ease.SNAP), late = move(age, -.4F, SonicMotion.VOICE + .6F, Ease.SNAP);
                float settle = move(age, SonicMotion.THROWN, SonicMotion.STEADY + 2, Ease.SMOOTH);
                set(main, 1.0F * out * (1 - .45F * settle), 0, -inward * .58F * out);
                set(off, .9F * late * (1 - .45F * settle), 0, inward * .5F * late);
            }
            case SONIC_SCREAM -> {
                // Braced further back and wider, shaking while the scream lasts and pushed with each pulse.
                float shake = Mth.sin(age * 4.1F) * .05F, open = move(age, -1, 2, Ease.SNAP);
                float pulse = (float) Beats.wave(age, SonicMotion.PULSE, .06) * Beats.settled(age, 2);
                set(main, (.8F + shake + pulse) * open, 0, -inward * (.85F - shake) * open);
                set(off, (.72F - shake + pulse) * open, 0, inward * (.9F + shake) * open);
            }
            case SONIC_PLUCK -> {
                // A hand flicks out past the aim as if plucking a string, then falls away; the other hangs loose.
                float flick = move(age, -.6F, SonicMotion.FLICKED, Ease.SNAP), follow = move(age, SonicMotion.FLICKED + 1, 7, Ease.SMOOTH);
                set(main, Mth.lerp(flick, -1.0F, aimX + .1F) + .25F * follow, aimY + Mth.lerp(flick, inward * .5F, -inward * .35F), -inward * .1F);
                set(off, -.15F, 0, inward * .1F);
            }
            case SONIC_CLENCH -> {
                // The arm out at the Note, the fist closing and wrenched back as it breaks.
                float pull = move(age, 0, 2.5F, Ease.SNAP);
                set(main, aimX + .45F * pull, aimY + inward * .12F * pull, 0);
                set(off, -.25F + .15F * pull, 0, inward * .15F);
            }
            case SONIC_WALL -> {
                // Both palms raised flat to the front, a little apart: holding the wall up.
                float raise = move(age, -1, 1.5F, Ease.SNAP);
                set(main, Mth.lerp(raise, 0, aimX - .05F), aimY - inward * .26F * raise, 0);
                set(off, Mth.lerp(raise, 0, aimX - .02F), aimY + inward * .3F * raise, 0);
            }
            case SONIC_SHOVE -> {
                // Drawn in to the chest, then a two-handed shove straight along the aim as she steps into it.
                float drive = move(age, SonicMotion.DRAWN, SonicMotion.DRIVEN, Ease.DRIVE);
                set(main, Mth.lerp(drive, -1.0F, aimX - .1F), aimY + Mth.lerp(drive, inward * .6F, -inward * .12F), 0);
                set(off, Mth.lerp(drive, -1.05F, aimX - .06F), aimY + Mth.lerp(drive, -inward * .6F, inward * .12F), 0);
            }
            case SONIC_VAULT -> {
                // Flung up and out as the cry at the ground throws the body away.
                float fling = move(age, -.8F, 1.5F, Ease.SNAP), late = move(age, -.3F, 2, Ease.SNAP), settle = move(age, 8, 12, Ease.SMOOTH);
                set(main, -2.5F * fling * (1 - .3F * settle), 0, -inward * .45F * fling);
                set(off, -2.3F * late * (1 - .3F * settle), 0, inward * .5F * late);
            }
            case SONIC_DIVE -> {
                // Pinned back along the body, streamlined for the plunge.
                float flutter = Mth.sin(age * 2.3F) * .03F;
                set(main, .45F + flutter, 0, -inward * .08F);
                set(off, .5F - flutter, 0, inward * .1F);
            }
            case SONIC_GATHER -> {
                // Raised wide, then drawn in to the chest as the Crescendo builds, trembling more as it fills. Raised to
                // the front, an arm spreads with y, not z (z only spins it about its own length).
                float built = move(age, 0, SonicMotion.BUILT, Ease.SMOOTH), tremble = Mth.sin(age * 3.3F) * .035F * built;
                float x = Mth.lerp(built, -1.75F, -1.25F) + tremble;
                set(main, x, inward * Mth.lerp(built, -.85F, .7F), 0);
                set(off, x - .08F - tremble * 2, -inward * Mth.lerp(built, -.8F, .63F), 0);
            }
            case SONIC_RELEASE -> {
                // Flung wide and back from the chest, the body open as everything goes out; then they sink.
                float fling = move(age, -.5F, SonicMotion.OUT, Ease.SNAP), late = move(age, 0, SonicMotion.OUT + .5F, Ease.SNAP);
                float settle = move(age, 5, 12, Ease.SMOOTH);
                set(main, Mth.lerp(fling, -1.25F, .4F) * (1 - .6F * settle), 0, -inward * 1.3F * fling * (1 - .5F * settle));
                set(off, Mth.lerp(late, -1.25F, .35F) * (1 - .6F * settle), 0, inward * 1.2F * late * (1 - .5F * settle));
            }
            case SONIC_CUP -> {
                // A hand cupped at the mouth to put the whole voice through one point.
                float lift = move(age, -1, 1.2F, Ease.SNAP);
                set(main, -2.05F * lift, inward * .55F * lift, 0);
                set(off, .2F, 0, inward * .12F);
            }
            case SONIC_SNAP -> {
                // A hand up beside the head snaps forward at the point, and follows through.
                float snap = move(age, 0, SonicMotion.FLICKED, Ease.DRIVE), follow = move(age, SonicMotion.FLICKED, 6, Ease.SMOOTH);
                set(main, Mth.lerp(snap, -2.7F, aimX) + .2F * follow, Mth.lerp(snap, -inward * .15F, aimY), 0);
                set(off, -.2F, 0, inward * .12F);
            }
            case SONIC_HOWL -> {
                // Arms flung low and wide, hands open, shaking with the howl.
                float spread = move(age, -1, 1.5F, Ease.SNAP), shake = Mth.sin(age * 3.7F) * .04F;
                set(main, -.35F * spread + shake, 0, -inward * (1.0F * spread - shake));
                set(off, -.3F * spread - shake, 0, inward * (1.05F * spread + shake));
            }
            case SONIC_LISTEN -> {
                // A hand to the ear; the other held out flat a moment later, feeling for the echo.
                float lift = move(age, 0, 3, Ease.SMOOTH), feel = move(age, 1, 4, Ease.SMOOTH);
                set(main, -2.6F * lift, 0, inward * .3F * lift);
                set(off, -.95F * feel, 0, inward * .5F * feel);
            }
            case SONIC_HUM -> {
                // Arms crossed over the chest, rising and falling with the low hum and her breath.
                float breath = (float) Beats.wave(age, 18, .04), cross = move(age, 0, 3, Ease.SMOOTH), under = move(age, .5F, 3.5F, Ease.SMOOTH);
                set(main, (-1.05F + breath) * cross, inward * .85F * cross, 0);
                set(off, (-1.25F - breath) * under, -inward * .85F * under, 0);
            }
            case SONIC_HUSH -> {
                // A finger to the lips; the other hand settles low, palm down, quieting the air.
                float lift = move(age, 0, 3, Ease.SMOOTH), low = move(age, 1, 4, Ease.SMOOTH);
                set(main, -2.0F * lift, inward * .5F * lift, 0);
                set(off, -.55F * low, 0, inward * .45F * low);
            }
            case SONIC_CONDUCT -> {
                // A conductor's raised hands, then four downbeats as the waves stack, the other hand half a tick behind.
                float raise = move(age, 0, SonicMotion.RAISED, Ease.SMOOTH);
                set(main, -2.55F * raise + 1.3F * SonicMotion.downbeat(age), 0, -inward * .3F);
                set(off, -2.45F * raise + 1.2F * SonicMotion.downbeat(age - .5F), 0, inward * .3F);
            }
            case SONIC_AWAKEN -> {
                // Hands clamped over her ears, shaking more and more; flung low and wide by the scream; then lowered.
                float cover = move(age, 0, 6, Ease.SMOOTH), open = move(age, SonicMotion.AWAKENED, SonicMotion.AWAKENED + 1.5F, Ease.SNAP);
                float rest = move(age, SonicMotion.AWAKENED + 10, SonicMotion.AWAKENED + 25, Ease.SMOOTH);
                float shake = age < SonicMotion.AWAKENED ? Mth.sin(age * 3.7F) * .05F * Beats.between(age, 0, SonicMotion.AWAKENED) : 0;
                set(main, Mth.lerp(open, -2.6F * cover, -.35F + .3F * rest) + shake, 0,
                        Mth.lerp(open, inward * .35F * cover, -inward * (1.0F - .6F * rest)));
                set(off, Mth.lerp(open, -2.6F * cover, -.3F + .3F * rest) - shake, 0,
                        Mth.lerp(open, -inward * .35F * cover, inward * (1.05F - .6F * rest)));
            }
            case SONIC_SING -> {
                // Arms opened in song, palms up, swaying with her weight.
                float open = move(age, 0, 5, Ease.SMOOTH), sway = (float) Beats.wave(age, SonicMotion.SWAY, .06);
                set(main, -1.1F * open + sway, -inward * .2F * open, -inward * .8F * open);
                set(off, -1.05F * open - sway, inward * .2F * open, inward * .85F * open);
            }
            default -> { }
        }
    }

    /**
     * Quake's arms, with the same conventions as {@link #sonic}: {@code main} casts, {@code off} is the other arm; an arm
     * swings outward with {@code z = -inward * k} (main) or {@code z = inward * k} (off). Her body is {@link QuakeMotion},
     * on the same beats. An arm it gives {@code aim} 1 is posed where it points in the world; the torso carries the rest.
     * Only a hanging arm spreads with {@code z}: level, it needs {@code y} (outward is {@code -inward * k} for main), and
     * overhead, {@code z} works the other way round.
     */
    private static void quake(PlayerModel<?> model, ArmPose pose, ModelPart main, ModelPart off, float inward,
                              float aimX, float aimY, float age, float ageInTicks, boolean rightHanded) {
        float shake = Mth.sin(ageInTicks * 4.3F) * .018F;
        ModelPart mainLeg = rightHanded ? model.rightLeg : model.leftLeg, offLeg = rightHanded ? model.leftLeg : model.rightLeg;
        switch (pose) {
            case QUAKE_PALM, QUAKE_PALM_OFF -> {
                // Driven out with the shoulder. The blast kicks the hand up and throws the other arm wide for balance.
                boolean second = pose == ArmPose.QUAKE_PALM_OFF;
                ModelPart thrust = second ? off : main, back = second ? main : off;
                float sign = second ? -1 : 1;
                float kick = move(age, QuakeMotion.THRUST, QuakeMotion.KNOCKED, Ease.SNAP);
                float calm = move(age, QuakeMotion.KNOCKED, QuakeMotion.BRACED, Ease.SMOOTH);
                set(thrust, aimX - .34F * kick + .28F * calm, aimY + sign * inward * .05F, 0);
                set(back, .8F - .45F * kick - .15F * calm, 0, sign * inward * (.15F + .75F * kick - .5F * calm));
            }
            case QUAKE_TUNE -> {
                // A hand out at the target; the other grips its wrist and feels each pulse come back.
                float rock = QuakeMotion.rock(age);
                set(main, aimX + shake - .1F * rock, aimY + inward * .16F, 0);
                set(off, aimX + .1F - .06F * rock, aimY - inward * .74F, 0);
            }
            case QUAKE_CLENCH -> {
                // The hand closes and is wrenched in to the belly; the other tears away behind her.
                float ease = move(age, 1.4F, 4.5F, Ease.SMOOTH);
                set(main, -.75F + .15F * ease, inward * (.85F - .1F * ease), 0);
                set(off, .95F - .35F * ease, 0, inward * (.7F - .25F * ease));
            }
            case QUAKE_PUNCH_DOWN -> {
                // Up past the ear, then straight into the ground; the other arm is thrown up behind, a moment late.
                float slam = move(age, QuakeMotion.RAISED, QuakeMotion.SLAM, Ease.DRIVE);
                float throwBack = move(age, QuakeMotion.RAISED + .5F, QuakeMotion.SLAM + 1, Ease.SNAP);
                float settle = move(age, 4.5F, 9, Ease.SMOOTH), jar = Beats.jolt(age, QuakeMotion.SLAM, 4);
                set(main, Mth.lerp(slam, -2.95F, -.1F), 0, -inward * .06F);
                set(off, Mth.lerp(throwBack, -.7F, 1.25F - .4F * settle) + .2F * jar, 0, inward * Mth.lerp(throwBack, .25F, .6F));
            }
            case QUAKE_PLUNGE -> {
                // Both fists locked together behind her head, ready to hammer the landing; the legs trail behind the fall.
                float draw = move(age, 0, 7, Ease.SMOOTH);
                set(main, -2.3F - .25F * draw + shake, inward * .2F, 0);
                set(off, -2.3F - .25F * draw - shake, -inward * .2F, 0);
                set(mainLeg, .3F + .35F * draw, 0, -inward * .06F);
                set(offLeg, .1F + .15F * draw, 0, inward * .06F);
            }
            case QUAKE_UPHEAVAL -> {
                // Both palms swept up with the body, the off hand a beat behind, as if the whole line hung from them.
                float lift = move(age, 0, QuakeMotion.SWEPT, Ease.SNAP), late = move(age, .6F, QuakeMotion.SWEPT + .8F, Ease.SNAP);
                float ease = move(age, 4, 10, Ease.SMOOTH);
                set(main, Mth.lerp(lift, .1F, -2.65F) + 1.3F * ease, -inward * .65F * ease, inward * Mth.lerp(lift, -.3F, .38F) * (1 - ease));
                set(off, Mth.lerp(late, .25F, -2.3F) + 1.05F * ease, inward * .75F * ease, -inward * Mth.lerp(late, -.4F, .45F) * (1 - ease));
            }
            case QUAKE_BEAM -> {
                // Both palms pressed out along the aim, one a little higher, kicked up as the beam opens.
                float kick = 1 - move(age, 1.2F, 7, Ease.SMOOTH);
                set(main, aimX + shake - .22F * kick, aimY + inward * .12F, 0);
                set(off, aimX + .07F - shake - .22F * kick, aimY - inward * .12F, 0);
            }
            case QUAKE_FLY -> {
                // Thrust down and back, palms to the ground: the beam carries her, and her legs stream out behind.
                set(main, .62F + shake, 0, -inward * .28F);
                set(off, .5F - shake, 0, inward * .22F);
                set(mainLeg, .42F, 0, -inward * .05F);
                set(offLeg, .16F, 0, inward * .05F);
            }
            case QUAKE_RUMBLE -> {
                // Palms pressing the ground down, each in turn as her weight comes over it.
                float roll = Mth.sin(age * Mth.TWO_PI / 14);
                set(main, -.4F + .16F * roll + shake, 0, -inward * (.62F - .12F * roll));
                set(off, -.4F - .16F * roll - shake, 0, inward * (.62F + .12F * roll));
            }
            case QUAKE_AFTERSHOCK -> {
                // Both fists together from overhead into the ground.
                float slam = move(age, QuakeMotion.RAISED, QuakeMotion.SLAM, Ease.DRIVE);
                set(main, Mth.lerp(slam, -3.05F, -.04F), 0, inward * .22F * slam);
                set(off, Mth.lerp(slam, -2.85F, -.04F), 0, -inward * .22F * slam);
            }
            case QUAKE_FEEL -> {
                // A palm laid on the ground; the other hand rests on the knee.
                float reach = move(age, 0, 5, Ease.SMOOTH);
                set(main, -.16F * reach, 0, 0);
                set(off, -.55F * reach, 0, inward * .1F);
            }
            case QUAKE_FRACTURED -> {
                // One arm clutched by the other: she curls round the pain, and the shaking dies down.
                float hurt = Mth.sin(ageInTicks * 6.1F) * Mth.lerp(move(age, 3, 34, Ease.SMOOTH), .07F, .015F);
                set(main, -.95F + hurt, inward * .95F, 0);
                set(off, -.55F - hurt, -inward * .5F, 0);
            }
            case QUAKE_UPPERCUT -> {
                // The fist drops behind the hip as she coils, then comes up last, after the hips and the shoulder.
                float coil = move(age, 0, QuakeMotion.COILED, Ease.SMOOTH);
                float rise = move(age, QuakeMotion.COILED + .4F, QuakeMotion.STRUCK, Ease.DRIVE);
                float ease = move(age, QuakeMotion.STRUCK + 2, QuakeMotion.STRUCK + 7, Ease.SMOOTH);
                set(main, Mth.lerp(rise, .35F + .6F * coil, -3.0F + .7F * ease), 0, -inward * .08F);
                set(off, Mth.lerp(rise, -1.25F, .65F - .4F * ease), -inward * .6F * (1 - rise), inward * .35F * rise);
            }
            case QUAKE_TRACE -> {
                // Fingers on the ground, trailed across in front of her; the other arm swings out behind for balance.
                float sweep = move(age, 0, QuakeMotion.WRITTEN, Ease.SMOOTH), leave = move(age, QuakeMotion.WRITTEN, 16, Ease.SMOOTH);
                set(main, -.5F * leave, 0, -inward * Mth.lerp(sweep, .34F, -.28F));
                set(off, .65F + .2F * sweep - .4F * leave, 0, inward * (.75F - .3F * leave));
            }
            case QUAKE_SHELL -> {
                // Crossed at the chest, then flung wide, palms out, one higher than the other, holding the air apart.
                float fling = move(age, QuakeMotion.CROSSED, QuakeMotion.FLUNG, Ease.SNAP), hold = move(age, QuakeMotion.FLUNG, 7, Ease.SMOOTH);
                set(main, Mth.lerp(fling, -1.15F, -1.95F) + .22F * hold + shake * fling,
                        inward * Mth.lerp(fling, .95F, -1.15F + .1F * hold), 0);
                set(off, Mth.lerp(fling, -1.3F, -1.5F) + .1F * hold - shake * fling,
                        -inward * Mth.lerp(fling, .95F, -1.05F + .1F * hold), 0);
            }
            case QUAKE_BRACE -> {
                // Forearms crossed up in front of the face, taking the hits.
                set(main, -1.75F + shake * .6F, inward * .85F, 0);
                set(off, -1.5F - shake * .6F, -inward * .85F, 0);
            }
            case QUAKE_RELEASE -> {
                // Out of the brace, both palms driven out with the lunge, then thrown up by what they let go.
                float kick = move(age, QuakeMotion.THRUST, QuakeMotion.KNOCKED + .4F, Ease.SNAP);
                float calm = move(age, QuakeMotion.KNOCKED + .4F, 8, Ease.SMOOTH);
                float up = .42F * kick - .34F * calm;
                set(main, aimX - .04F - up, aimY - inward * (.1F + .2F * kick), 0);
                set(off, aimX + .06F - up * .8F, aimY + inward * (.1F + .26F * kick), 0);
            }
            case QUAKE_RECOIL -> {
                // Both palms fired along the aim and thrown up by the blast; the legs swing ahead as she is thrown back.
                float kick = move(age, 0, 1.5F, Ease.SNAP), calm = move(age, 3, 8, Ease.SMOOTH);
                float up = .55F * kick - .4F * calm;
                set(main, aimX - .04F - up, aimY - inward * (.1F + .15F * kick), 0);
                set(off, aimX + .06F - up * .85F, aimY + inward * (.1F + .2F * kick), 0);
                set(mainLeg, -.55F * kick + .45F * calm, 0, -inward * .06F);
                set(offLeg, -.25F * kick + .2F * calm, 0, inward * .06F);
            }
            case QUAKE_AWAKEN -> {
                // Forearms up, hands open and shaking harder and harder; then flung down and out; then raised to look at.
                float build = move(age, 0, QuakeMotion.AWAKENED, Ease.DRIVE), raise = move(age, 0, 8, Ease.SMOOTH);
                float fling = move(age, QuakeMotion.AWAKENED, QuakeMotion.AWAKENED + 2.5F, Ease.SNAP);
                float look = move(age, QuakeMotion.AWAKENED + 6, QuakeMotion.AWAKENED + 15, Ease.SMOOTH);
                float tremor = Mth.sin(ageInTicks * 4.3F) * (.01F + .07F * build) * (1 - fling);
                // Raised to the face, where she can see them; the torso is folded, so they need more than level.
                float x = Mth.lerp(fling, -1.75F * raise, .25F) - 1.45F * look;
                set(main, x + tremor, inward * (.4F * (1 - fling) + .3F * look), -inward * .95F * fling * (1 - look));
                set(off, x - tremor, -inward * (.4F * (1 - fling) + .3F * look), inward * .95F * fling * (1 - look));
            }
            case QUAKE_DASH -> {
                // Palms flung back at the air behind her, one further than the other.
                float ease = move(age, 3, 11, Ease.SMOOTH);
                set(main, 1.15F - .45F * ease, 0, -inward * .26F);
                set(off, .85F - .35F * ease, 0, inward * .42F);
            }
            case QUAKE_TOUCH -> {
                // A palm laid flat and leaned on, held still; the other arm hangs back, ready.
                float reach = move(age, 0, 4, Ease.SMOOTH);
                set(main, Mth.lerp(reach, aimX + .4F, aimX + .1F), aimY - inward * .1F, 0);
                set(off, .3F, 0, inward * .22F);
            }
            case QUAKE_ROOT -> {
                // The fists rise with the knee and are driven down and out with the stomp.
                float stomp = move(age, QuakeMotion.LIFTED, QuakeMotion.STOMPED, Ease.DRIVE);
                float settle = move(age, QuakeMotion.STOMPED + 1, QuakeMotion.STOMPED + 5, Ease.SMOOTH);
                set(main, Mth.lerp(stomp, -.35F, .2F - .4F * settle), 0, -inward * Mth.lerp(stomp, .25F, .7F - .2F * settle));
                set(off, Mth.lerp(stomp, -1.2F, .05F - .25F * settle), 0, inward * Mth.lerp(stomp, .5F, .6F - .1F * settle));
            }
            default -> { }
        }
    }

    /** Regeneration's gestures, with the same conventions as {@link #sonic}. */
    private static void regen(ArmPose pose, ModelPart main, ModelPart off, float inward, float aimX, float aimY,
                              float age, float ageInTicks) {
        float shake = Mth.sin(ageInTicks * 4.1F) * .03F;
        switch (pose) {
            case REGEN_MEND -> {
                // Both hands pressed to the wound, then flexed out as it closes and she straightens through it.
                float flex = move(age, RegenMotion.CLOSING, RegenMotion.CLOSED, Ease.SNAP);
                set(main, Mth.lerp(flex, -1.0F, -.3F), inward * .8F * (1 - flex), -inward * .5F * flex);
                set(off, Mth.lerp(flex, -1.1F, -.3F), -inward * .8F * (1 - flex), inward * .5F * flex);
            }
            case REGEN_OFFER, REGEN_STREAM -> {
                // The cut palm held out to them; the other hand grips the forearm (and keeps it there while the blood flows).
                float reach = move(age, -.5F, 3, Ease.SNAP), tremble = pose == ArmPose.REGEN_STREAM ? shake : 0;
                set(main, Mth.lerp(reach, -.5F, aimX + .2F) + tremble, aimY, 0);
                set(off, Mth.lerp(reach, -.5F, aimX + .45F), aimY - inward * .45F, 0);
            }
            case REGEN_BRACE -> {
                // Chest out, arms spread low and back: daring it.
                float open = smooth(age / 4F);
                set(main, .3F * open, 0, -inward * .45F * open);
                set(off, .3F * open, 0, inward * .45F * open);
            }
            case REGEN_LEAP -> {
                // Arms flung up as she throws herself off.
                set(main, -2.9F + shake, 0, -inward * .35F);
                set(off, -2.9F - shake, 0, inward * .35F);
            }
            case REGEN_LAND -> {
                // Both fists in the crater with her as she lands, then down at her sides as she stands out of it.
                float slam = move(age, -.8F, 1, Ease.SNAP), stand = move(age, 3, 10, Ease.SMOOTH);
                set(main, Mth.lerp(slam, -2.5F, -.05F) + .2F * stand, 0, -inward * (.12F + .2F * stand));
                set(off, Mth.lerp(slam, -2.5F, -.05F) + .2F * stand, 0, inward * (.12F + .2F * stand));
            }
            case REGEN_EMBRACE -> {
                // Arms opened wide in front, drawing her friends in.
                float open = smooth(age / 5F);
                set(main, -1.3F * open, -inward * .6F * open, 0);
                set(off, -1.3F * open, inward * .6F * open, 0);
            }
            case REGEN_PAYBACK -> {
                // Hands pulled to the chest, then thrown open wide.
                float fling = move(age, RegenMotion.PULLED, RegenMotion.FLUNG, Ease.SNAP);
                // Raised to the front, an arm opens with y: z only spun them about their own length, and they never opened.
                set(main, Mth.lerp(fling, -1.1F, -1.3F), Mth.lerp(fling, inward * .85F, -inward * 1.15F), 0);
                set(off, Mth.lerp(fling, -1.1F, -1.3F), Mth.lerp(fling, -inward * .85F, inward * 1.15F), 0);
            }
            case REGEN_INJECT -> {
                // A hand driven into the friend; the other holds her own elbow where the blood was drawn.
                float drive = move(age, -.5F, 2, Ease.SNAP);
                set(main, Mth.lerp(drive, -.8F, aimX + .3F), aimY, 0);
                set(off, -.6F, -inward * .9F, 0);
            }
            case REGEN_FLING -> {
                // The cut palm swept across from the far side, flinging the blood out.
                float sweep = move(age, -.5F, 3, Ease.SNAP);
                set(main, -1.4F, Mth.lerp(sweep, inward * .9F, -inward * .8F), 0);
                set(off, .2F, 0, inward * .15F);
            }
            case REGEN_DRAW -> {
                // A palm on their wound, drawing it in to her own chest.
                float pull = move(age, RegenMotion.DRAWN_FROM, RegenMotion.DRAWN, Ease.SMOOTH);
                set(main, Mth.lerp(pull, aimX, -1.2F), Mth.lerp(pull, aimY, inward * .6F), 0);
                set(off, -.2F, 0, inward * .12F);
            }
            case REGEN_PUMP -> {
                // Both fists up at the shoulders, flexing: the adrenaline hits.
                float lift = smooth(age / 3F);
                set(main, -.3F + shake, 0, -inward * 1.45F * lift);
                set(off, -.3F - shake, 0, inward * 1.45F * lift);
            }
            case REGEN_HARDEN -> {
                // Fists tensed at her sides, trembling as the body learns.
                set(main, .1F + shake, 0, -inward * .25F);
                set(off, .1F - shake, 0, inward * .25F);
            }
            case REGEN_RISE -> {
                // One hand pushing off the ground, the other swung up for balance.
                float push = move(age, 0, 6, Ease.SMOOTH);
                set(main, Mth.lerp(push, -.05F, .1F), 0, -inward * .1F);
                // Swung up for balance as she comes up, and dropped once she is standing.
                set(off, Mth.lerp(push, -.4F, -1.6F) * (1 - move(age, 6, 11, Ease.SMOOTH)), 0, inward * .4F);
            }
            case REGEN_COMPRESS -> {
                // Both hands locked together on their chest, pumping.
                // Straight down onto the chest of the friend she kneels over, pressing with every push of her hips.
                float pump = RegenMotion.pressed(age) * .25F;
                set(main, -.3F + pump, inward * .35F, 0);
                set(off, -.3F + pump, -inward * .35F, 0);
            }
            case REGEN_HAYMAKER -> {
                // From behind the shoulder, through on the press with everything behind it; the other fist guards.
                float swing = move(age, -.8F, RegenMotion.ARRIVED, Ease.DRIVE), recover = move(age, 6, 10, Ease.SMOOTH);
                float x = Mth.lerp(swing, .5F, aimX + .1F);
                set(main, Mth.lerp(recover, x, -1.3F), Mth.lerp(swing, -inward * .8F, inward * .45F) * (1 - recover),
                        -inward * .4F * (1 - swing));
                set(off, -1.3F, -inward * .55F, inward * .15F);
            }
            case REGEN_HEADBUTT -> {
                // Hands drawn back to the hips as the head is driven forward.
                float on = move(age, 0, RegenMotion.BUTTED, Ease.SNAP) * (1 - move(age, 6, 11, Ease.SMOOTH));
                set(main, .55F * on, inward * .1F, -inward * .3F * on);
                set(off, .55F * on, -inward * .1F, inward * .3F * on);
            }
            case REGEN_TACKLE -> {
                // Shoulder down: the lead arm tucked across the chest, the rear driving back.
                float on = move(age, 0, 1.5F, Ease.SNAP) * (1 - move(age, 8, 12, Ease.SMOOTH));
                set(off, -1.1F * on, -inward * .9F * on, 0);
                set(main, .6F * on, inward * .15F, -inward * .25F * on);
            }
            case REGEN_GUARD -> {
                // Forearms crossed in front of the face.
                float on = move(age, 0, 1.5F, Ease.SNAP);
                set(main, -1.85F * on, inward * .85F * on, 0);
                set(off, -1.75F * on, -inward * .75F * on, 0);
            }
            case REGEN_AWAKEN -> {
                // A hand pressed to the wound, shaking, the other hanging; flung wide as it closes; lowered, fists at her sides.
                float press = move(age, 0, 6, Ease.SMOOTH), open = move(age, RegenMotion.AWAKENED, RegenMotion.AWAKENED + 3, Ease.SNAP);
                float lower = move(age, RegenMotion.AWAKENED + 10, RegenMotion.AWAKENED + 25, Ease.SMOOTH);
                float tremble = age < RegenMotion.AWAKENED ? shake * Beats.between(age, 0, RegenMotion.AWAKENED) * 2 : 0;
                // Low and out to the sides, so z spreads them sideways and the chest is left open.
                float wide = Mth.lerp(lower, 1.3F, .45F), x = Mth.lerp(lower, -.15F, .25F);
                set(main, Mth.lerp(open, -1.0F * press, x) + tremble, inward * .8F * press * (1 - open), -inward * wide * open);
                set(off, Mth.lerp(open, -.3F * press, x) - tremble, 0, inward * (.1F * (1 - open) + wide * open));
            }
            case REGEN_DEFY -> {
                // Arms out to the sides, palms open: come and try.
                float open = smooth(age / 4F);
                set(main, -.6F * open, 0, -inward * .9F * open);
                set(off, -.6F * open, 0, inward * .9F * open);
            }
            default -> { }
        }
    }

    private static void vibe(ArmPose pose, ModelPart main, ModelPart off, float inward, float aimX, float aimY, float age) {
        float settle = move(age, VibeMotion.SETTLING, VibeMotion.SETTLED, Ease.SMOOTH);
        switch (pose) {
            case VIBE_PALM -> {
                // The palm, on the press: out at once and kicked up as the air rings; the other hand snapped to the chest.
                float out = move(age, -.8F, VibeMotion.ARRIVED, Ease.SNAP), calm = move(age, 6, 12, Ease.SMOOTH);
                float kick = VibeMotion.ringing(age, VibeMotion.ARRIVED), shiver = .07F * VibeMotion.shiver(age, VibeMotion.ARRIVED);
                set(main, aimX + .7F * (1 - out) - .2F * kick + .34F * calm + shiver, aimY - inward * .09F, inward * .08F);
                set(off, -1.0F * out * (1 - calm), -inward * .8F * out * (1 - calm), 0);
            }
            case VIBE_CROSS -> {
                // Both wrists crossed in front, then pulled apart, ringing.
                float apart = move(age, .5F, 2.5F, Ease.SNAP), calm = move(age, 7, 13, Ease.SMOOTH), shiver = .06F * VibeMotion.shiver(age, 2.5F);
                set(main, aimX + .3F * (1 - apart) + .5F * calm + shiver, aimY + inward * (.36F - .62F * apart), inward * .23F);
                set(off, aimX + .36F * (1 - apart) + .5F * calm - shiver, aimY - inward * (.36F - .62F * apart), -inward * .23F);
            }
            case VIBE_PUNCH -> {
                // Swung from behind the hip right through to the aim and stopped dead there, shaking with what it
                // cracked; the other arm whipped back off the chest.
                float through = move(age, -.6F, VibeMotion.ARRIVED, Ease.DRIVE), calm = move(age, 6, 12, Ease.SMOOTH);
                float shiver = .1F * VibeMotion.shiver(age, VibeMotion.ARRIVED);
                set(main, Mth.lerp(through, .7F, aimX) + .4F * calm + shiver, Mth.lerp(through, 0, aimY), -inward * .2F * (1 - through));
                set(off, Mth.lerp(through, -1.0F, .7F) * (1 - calm), -inward * .8F * (1 - through), inward * .3F * through * (1 - calm));
            }
            case VIBE_BLAST -> {
                // The lead hand out on the line from the first tick, trembling as the note is found; kicked up as it
                // breaks, while the other hand is thrown back off the chest.
                float found = VibeMotion.FOUND_PALM, go = move(age, found - 1, found, Ease.DRIVE);
                float kick = VibeMotion.ringing(age, found), shiver = .08F * VibeMotion.shiver(age, found), tune = .035F * VibeMotion.tremor(age, found);
                set(main, aimX + .1F * (1 - go) - .3F * kick + .3F * settle + tune + shiver, aimY - inward * .06F, inward * .06F);
                set(off, Mth.lerp(go, -1.0F, .75F) * (1 - settle), -inward * .8F * (1 - go), inward * .3F * go * (1 - settle));
            }
            case VIBE_LANCE -> {
                // The lead arm on the line; the other hand drawn straight back along it like a string, then let go
                // and dropped behind.
                float found = VibeMotion.FOUND_HEAVY, draw = move(age, 0, found - 2, Ease.SMOOTH), go = move(age, found - .5F, found + .5F, Ease.SNAP);
                float calm = move(age, found + 8, found + 14, Ease.SMOOTH);
                float kick = VibeMotion.ringing(age, found), shiver = .08F * VibeMotion.shiver(age, found), tune = .03F * VibeMotion.tremor(age, found);
                set(main, aimX - .26F * kick + .3F * calm + tune + shiver, aimY, inward * .04F);
                set(off, Mth.lerp(go, aimX + .1F, .5F) * (1 - calm), Mth.lerp(go, inward * (1.9F * draw - .1F), 0), inward * .3F * go * (1 - calm));
            }
            case VIBE_REVERB -> {
                // Both hands out and crossed at the wrists while the pitch climbs; pulled wide apart as it breaks.
                float found = VibeMotion.FOUND_HEAVY, apart = move(age, found - .5F, found + .5F, Ease.SNAP), calm = move(age, found + 8, found + 14, Ease.SMOOTH);
                float shiver = .07F * VibeMotion.shiver(age, found), tune = .035F * VibeMotion.tremor(age, found);
                set(main, aimX + .25F * (1 - apart) - .1F * apart + 1.1F * calm + tune + shiver, aimY + inward * (.4F - 1.45F * apart) * (1 - calm), inward * .2F * (1 - apart));
                set(off, aimX + .3F * (1 - apart) - .1F * apart + 1.1F * calm - tune - shiver, aimY - inward * (.4F - 1.45F * apart) * (1 - calm), -inward * .2F * (1 - apart));
            }
            case VIBE_STREAM -> {
                // Arm locked out at what it pours on, kicked by every pulse; the other hand gripping its wrist.
                float reach = move(age, 0, VibeMotion.GATHERED, Ease.SNAP), kick = VibeMotion.pulse(age), shake = .03F * Mth.sin(age * 3.4F);
                set(main, aimX + .4F * (1 - reach) - .14F * kick + shake, aimY - inward * .04F, inward * (.05F + shake));
                set(off, aimX + .3F - .1F * kick, aimY - inward * .6F * reach, -inward * .1F);
            }
            case VIBE_RETURN -> {
                // The palm out to catch what the guard banked, driven back as the rings land; then it throws them, and
                // is kicked up. The other hand comes off the breach and is thrown back.
                float caught = VibeMotion.CAUGHT, go = move(age, caught - .5F, caught + .5F, Ease.SNAP), give = move(age, 0, caught - .5F, Ease.SNAP) * (1 - go);
                float kick = VibeMotion.ringing(age, caught + .5F), calm = move(age, caught + 9, caught + 14, Ease.SMOOTH);
                float shiver = .08F * VibeMotion.shiver(age, caught + .5F);
                set(main, aimX - .3F * give - .3F * kick + .3F * calm + shiver, aimY - inward * (.06F + .25F * give), inward * .06F);
                set(off, Mth.lerp(go, aimX, .75F) * (1 - calm), Mth.lerp(go, aimY + inward * .2F, 0), inward * .3F * go * (1 - calm));
            }
            case VIBE_MARK -> {
                // A flick of the lead hand at the spot; the other stays down.
                float out = move(age, -.8F, VibeMotion.ARRIVED, Ease.SNAP), back = move(age, 4, 9, Ease.SMOOTH);
                set(main, aimX + .9F * (1 - out) + .7F * back, aimY - inward * .05F, inward * .05F);
                set(off, .12F * out * (1 - back), 0, 0);
            }
            case VIBE_OPEN -> {
                float open = move(age, 0, VibeMotion.TORN, Ease.SMOOTH);
                set(main, -1.52F + .22F * settle, inward * (.26F - .79F * open), inward * (.08F + .31F * open));
                set(off, -1.52F + .22F * settle, -inward * (.26F - .79F * open), -inward * (.08F + .31F * open));
            }
            case VIBE_READ -> {
                float sight = move(age, VibeMotion.SIGHTING, VibeMotion.SIGHTED, Ease.SMOOTH);
                set(main, aimX - .76F * sight, aimY + inward * (.08F + .50F * sight), inward * .13F);
                set(off, -.27F, -.11F * inward, -.22F * inward);
            }
            case VIBE_GUARD -> {
                // Both palms flat on the breach held in front, at face height and a shoulder's width apart, shaking
                // with it.
                float up = move(age, 0, 3, Ease.SMOOTH), shake = .02F * Mth.sin(age * 3F);
                set(main, aimX - .3F + .9F * (1 - up) + shake, aimY - inward * .3F, 0);
                set(off, aimX - .3F + .9F * (1 - up) - shake, aimY + inward * .3F, 0);
            }
            case VIBE_LOCK -> {
                // Palms pressed down and out over the floor while its figure climbs; thrown up in a V as the space lets go.
                float sink = move(age, 0, VibeMotion.SUNK, Ease.SMOOTH), up = move(age, VibeMotion.LOCKED - 1.5F, VibeMotion.LOCKED + .5F, Ease.SNAP);
                float calm = move(age, VibeMotion.LOCKED + 5, VibeMotion.LOCKED + 9, Ease.SMOOTH), tune = .04F * VibeMotion.tremor(age, VibeMotion.LOCKED - 1.5F);
                float x = Mth.lerp(up, -1.0F * sink, -2.5F) * (1 - calm), z = Mth.lerp(up, -.7F * sink, .55F) * (1 - calm);
                set(main, x + tune, 0, inward * z);
                set(off, x - tune, 0, -inward * z);
            }
            case VIBE_STEP -> {
                set(main, -1.38F + .36F * settle, inward * .18F, .13F * inward);
                set(off, .47F - .29F * settle, 0, -.29F * inward);
            }
            case VIBE_RIFT -> {
                // Both arms up at the sky, shaking; when the ring is full, dragged down hard.
                float up = move(age, 0, VibeMotion.RAISED, Ease.SMOOTH), down = move(age, VibeMotion.DRAGGING, VibeMotion.DRAGGED, Ease.SNAP), shake = .05F * net.minecraft.util.Mth.sin(age * 3.1F) * (1 - down);
                set(main, -2.95F * up + 2.3F * down + shake, inward * (.22F - .1F * down), inward * (.35F - .2F * down));
                set(off, -2.95F * up + 2.3F * down - shake, -inward * (.22F - .1F * down), -inward * (.35F - .2F * down));
            }
            case VIBE_HOP -> {
                // Forearms crossed up in front of the face, diving through.
                float tuck = move(age, 0, VibeMotion.TUCKED, Ease.SNAP) * (1 - move(age, VibeMotion.OPENING, VibeMotion.LANDED, Ease.SMOOTH));
                set(main, -1.2F - .9F * tuck, inward * (.2F + .45F * tuck), inward * .3F);
                set(off, -1.2F - .9F * tuck, -inward * (.2F + .45F * tuck), -inward * .3F);
            }
            case VIBE_CHANNEL -> {
                // Arm locked straight at the tear, shaking with the blast; the other hand drawn back to brace.
                float reach = move(age, 0, VibeMotion.REACHED, Ease.SMOOTH), shake = .035F * net.minecraft.util.Mth.sin(age * 2.7F);
                set(main, aimX + .5F * (1 - reach) + shake, aimY - inward * .04F, inward * (.05F + shake));
                set(off, -.38F - .2F * reach, -.36F * inward, -.33F * inward);
            }
            case VIBE_AWAKEN -> {
                // The lead hand out, feeling for the frequency, the other crossed under it, trembling as it is found;
                // then both pulled apart and the body knocked back, the lead arm still up on the tear's edge.
                float go = move(age, VibeMotion.AWAKENED, VibeMotion.AWAKENED + 2, Ease.SNAP);
                float shake = .04F * Mth.sin(age * 2.7F) * Beats.between(age, 0, VibeMotion.AWAKENED) * (1 - go);
                set(main, Mth.lerp(go, -1.45F, -1.6F) + shake, Mth.lerp(go, inward * .35F, -inward * .55F), inward * .1F);
                set(off, Mth.lerp(go, -1.25F, -.35F) - shake, -inward * .7F * (1 - go), inward * 1.1F * go);
            }
            default -> { }
        }
    }

    /**
     * Space-Time's skill gestures, with the same conventions as {@link #telepathy}: {@code main} casts, {@code off} is
     * the other arm; {@code y = inward * k} turns the main arm across the body ({@code -inward} for the other arm).
     */
    private static void time(ArmPose pose, ModelPart main, ModelPart off, float inward, float aimX, float aimY,
                             float age, float ageInTicks) {
        switch (pose) {
            case TIME_HALT -> {
                // A palm thrust out, fingers spread, held as the clock locks, then drawn back a touch into a fist.
                float push = move(age, 0, TimeMotion.THRUST, Ease.SNAP), settle = move(age, TimeMotion.CLOSING, TimeMotion.CLOSED, Ease.SMOOTH);
                set(main, aimX + .5F * (1 - push) + .15F * settle, aimY, -.05F * inward);
                set(off, .2F, 0, inward * .15F);
            }
            case TIME_SNAP -> {
                // A hand raised beside the head snaps its fingers: a small flick at the third tick.
                float rise = move(age, 0, TimeMotion.RAISED, Ease.SMOOTH), flick = Mth.sin(Beats.between(age, TimeMotion.RAISED, TimeMotion.SNAPPED) * Mth.PI) * .25F;
                set(main, -2.05F * rise + flick, -inward * .2F, -inward * .3F);
                set(off, .1F, 0, inward * .1F);
            }
            case TIME_PLANT -> {
                // Raised, then pressed palm-first down at the ground ahead; the other arm out for balance.
                float press = move(age, TimeMotion.PRESSING, TimeMotion.PRESSED, Ease.SNAP);
                set(main, Mth.lerp(press, -2.2F, -.55F), inward * .1F, -.05F * inward);
                set(off, -.3F, 0, inward * .6F);
            }
            case TIME_RECALL -> {
                // A hand drawn to the chest as if for a pocket watch, then flicked open out to the side.
                float open = move(age, TimeMotion.OPENING, TimeMotion.OPENED, Ease.SNAP);
                set(main, Mth.lerp(open, -1.1F, -1.4F), Mth.lerp(open, inward * .65F, -inward * .2F),
                        Mth.lerp(open, inward * .1F, -inward * .35F));
                set(off, -.2F, 0, inward * .1F);
            }
            case TIME_WIND -> {
                // A hand at the chest turning a crown backward, the other cupped beneath it.
                float lift = move(age, 0, TimeMotion.LIFTED, Ease.SMOOTH), turn = Mth.sin(ageInTicks * 1.4F) * .12F * lift;
                set(main, -1.2F * lift, inward * .55F * lift, turn);
                set(off, -.95F * lift, -inward * .45F * lift, 0);
            }
            case TIME_FRAME -> {
                // Both hands raised before the face, framing a point ahead like a photograph.
                float lift = move(age, 0, TimeMotion.FRAMED, Ease.SMOOTH);
                set(main, Mth.lerp(lift, -.3F, aimX + .1F), aimY - inward * .18F * lift, -inward * .1F * lift);
                set(off, Mth.lerp(lift, -.3F, aimX + .1F), aimY + inward * .18F * lift, inward * .1F * lift);
            }
            case TIME_THROW -> {
                // Raised back, then swept forward along the aim; the other arm swings back.
                float whip = move(age, TimeMotion.WHIPPING, TimeMotion.WHIPPED, Ease.SNAP);
                set(main, Mth.lerp(whip, -2.6F, aimX + .2F), aimY, -inward * .2F * (1 - whip));
                set(off, Mth.lerp(whip, aimX, .3F), 0, inward * .1F);
            }
            case TIME_DRAW -> {
                // A blade drawn from the opposite hip and slashed out across the body.
                float draw = move(age, 0, TimeMotion.DRAWN, Ease.SNAP);
                set(main, Mth.lerp(draw, -.4F, aimX + .1F), Mth.lerp(draw, inward * .9F, -inward * .7F),
                        Mth.lerp(draw, inward * .3F, -inward * .2F));
                set(off, .2F, 0, inward * .2F);
            }
            case TIME_TURN -> {
                // A crown twisted forward at the chest, then flicked out at the target.
                float flick = move(age, TimeMotion.FLICKING, TimeMotion.FLICKED, Ease.SNAP), turn = -Mth.sin(ageInTicks * 1.4F) * .12F * (1 - flick);
                set(main, Mth.lerp(flick, -1.1F, aimX), Mth.lerp(flick, inward * .5F, aimY), turn - .05F * inward * flick);
                set(off, -.25F, 0, inward * .12F);
            }
            case TIME_CRUSH -> {
                // Reached out at a point in space, then the fingers close on it and the arm is drawn in a touch.
                float reach = move(age, 0, TimeMotion.REACHED, Ease.SMOOTH);
                float close = move(age, TimeMotion.CLOSING_IN, TimeMotion.CRUSHED, Ease.SNAP);
                set(main, Mth.lerp(reach, -.3F, aimX) + .2F * close, aimY + inward * .08F * close, -inward * .1F * close);
                set(off, -.2F * reach, 0, inward * .2F);
            }
            case TIME_BLINK -> {
                // Both arms drawn in tight for the step through space, then square again where it lands.
                float fold = move(age, 0, TimeMotion.FOLDED, Ease.SNAP) * (1 - move(age, TimeMotion.FOLDED, TimeMotion.UNFOLDED, Ease.SMOOTH));
                set(main, -.7F * fold, inward * .45F * fold, inward * .1F * fold);
                set(off, -.7F * fold, -inward * .45F * fold, -inward * .1F * fold);
            }
            case TIME_STILL -> {
                // Fists drawn in before the chest, shaking with the strain; then locked, and nothing moves.
                float in = move(age, 0, TimeMotion.CLENCHED, Ease.SMOOTH);
                float lock = move(age, TimeMotion.CLENCHED, TimeMotion.LOCKED, Ease.SNAP);
                float shake = Mth.sin(age * 2.9F) * .05F * in * (1 - lock);
                float x = Mth.lerp(lock, -1.2F * in, -.95F);
                set(main, x + shake, inward * .5F * in, inward * .15F * in);
                set(off, x - shake, -inward * .5F * in, -inward * .15F * in);
            }
            case TIME_SPLIT -> {
                // The palm pressed flat to the chest, trembling; then flung out to the side after the other self.
                float in = move(age, 0, TimeMotion.PRESSED_IN, Ease.SMOOTH);
                float torn = move(age, TimeMotion.SHUDDERED, TimeMotion.TORN, Ease.SNAP);
                float home = move(age, TimeMotion.TORN_HELD, TimeMotion.SPLIT_DONE, Ease.SMOOTH);
                float shake = Mth.sin(age * 3.1F) * .06F * in * (1 - torn);
                float reach = torn * (1 - home);
                set(main, Mth.lerp(reach, -1.1F * in, -.5F) + shake, Mth.lerp(reach, inward * .7F * in, 0),
                        Mth.lerp(reach, inward * .1F * in, -inward * 1.0F));
                set(off, -.25F * in + .1F * reach, -inward * .1F * in, inward * (.15F * in + .2F * reach));
            }
            case TIME_KNEEL -> {
                // Dropped onto the knee: the sword fist drawn in to the chest, the other hand slapped onto the forward
                // knee a little past it and settling.
                float down = move(age, 0, TimeMotion.DROPPED, Ease.SNAP), settle = move(age, TimeMotion.DROPPED, TimeMotion.KNELT, Ease.SMOOTH);
                set(main, -.95F * down, inward * .45F * down, inward * .15F * down);
                set(off, Mth.lerp(down, .1F, -.4F) + .12F * settle, -inward * .05F * down, -inward * .06F * down);
            }
            case TIME_KNELT -> {
                // Held on the knee, dead still: the sword fist at the chest, the other hand braced on the forward knee.
                set(main, -.95F, inward * .45F, inward * .15F);
                set(off, -.28F, -inward * .05F, -inward * .06F);
            }
            case TIME_SLIP -> {
                // Jolted forward: the free hand thrown down at the ground ahead to catch it, the sword fist shaking at the
                // chest; then both back as they were on the knee.
                float slip = move(age, 0, TimeMotion.SLIPPED, Ease.SNAP) * (1 - move(age, TimeMotion.CAUGHT, TimeMotion.SLIP_DONE, Ease.SMOOTH));
                float shake = Mth.sin(age * 2.9F) * .06F * slip * (1 - .6F * Beats.between(age, TimeMotion.SLIPPED, TimeMotion.CAUGHT));
                set(main, -.95F + .25F * slip + shake, inward * .45F, inward * .15F);
                set(off, Mth.lerp(slip, -.28F, .3F) - shake, -inward * .05F, -inward * (.06F + .08F * slip));
            }
            case TIME_EXECUTE -> {
                // Drawn up overhead, the other hand out over him; down, and stopped above the one in the way; the other arm
                // thrown up between them; and both sinking.
                float up = move(age, 0, TimeMotion.BLOW_RAISED, Ease.SMOOTH), fall = move(age, TimeMotion.BLOW_FALLS, TimeMotion.BLOW_STOPPED, Ease.DRIVE);
                float shrink = move(age, TimeMotion.BLOW_STOPPED, TimeMotion.BLOW_SHRINKS, Ease.SNAP);
                float down = move(age, TimeMotion.BLOW_SHRINKS + 6, TimeMotion.BLOW_LOWERED, Ease.SMOOTH);
                float shake = Mth.sin(age * 2.7F) * .03F * up * (1 - fall) + Mth.sin(age * 2.3F) * .035F * shrink * (1 - down);
                set(main, Mth.lerp(down, Mth.lerp(shrink, Mth.lerp(fall, -2.75F * up, -1.95F), -2.1F), -.15F) + shake,
                        inward * .12F * up * (1 - down), -inward * .12F * up * (1 - down));
                set(off, Mth.lerp(down, Mth.lerp(shrink, -.85F * up, -1.25F), -.1F) - shake, -inward * (.1F * up + .35F * shrink) * (1 - down), inward * .2F * up * (1 - .6F * down));
            }
            default -> { }
        }
    }

    /**
     * Geokinesis's skill gestures, with the same conventions as {@link #time}: {@code main} casts, {@code off} is the other
     * arm; {@code z = -inward * k} swings the main arm outward ({@code inward * k} for the other).
     */
    private static void density(ArmPose pose, ModelPart main, ModelPart off, float inward, float aimX, float aimY,
                                float age, float ageInTicks) {
        switch (pose) {
            case DENSITY_BRACE -> {
                // Fists clenched low at the sides, elbows out, a tremor of held weight.
                float set = move(age, 0, GeoMotion.BRACED, Ease.SMOOTH), shake = Mth.sin(ageInTicks * 2.6F) * .015F;
                set(main, -.3F * set + shake, inward * .15F * set, -inward * .32F * set);
                set(off, -.3F * set - shake, -inward * .15F * set, inward * .32F * set);
            }
            case DENSITY_BURST -> {
                // The weight let go: both arms flung out and down from the brace.
                float k = move(age, 0, GeoMotion.BURST, Ease.SNAP);
                set(main, Mth.lerp(k, -.35F, .15F), 0, -inward * Mth.lerp(k, .3F, 1.15F));
                set(off, Mth.lerp(k, -.35F, .15F), 0, inward * Mth.lerp(k, .3F, 1.15F));
            }
            case DENSITY_PRESS -> {
                // Raised, then a palm pressed down at the far point; the other arm out for balance.
                float press = move(age, GeoMotion.PRESSING, GeoMotion.PRESSED, Ease.SMOOTH);
                set(main, Mth.lerp(press, -2.1F, aimX + .25F), aimY, -inward * .05F);
                set(off, -.3F, 0, inward * .55F);
            }
            case DENSITY_CLOSE -> {
                // Both hands raised together, then pressed down and closed, as if shutting a lid.
                float rise = move(age, 0, GeoMotion.CLOSE_RISEN, Ease.SMOOTH), press = move(age, GeoMotion.CLOSE_RISEN, GeoMotion.CLOSED, Ease.SNAP);
                float x = Mth.lerp(press, -2F * rise, -.75F);
                set(main, x, inward * Mth.lerp(press, .25F, .55F), inward * .1F);
                set(off, x, -inward * Mth.lerp(press, .25F, .55F), -inward * .1F);
            }
            case DENSITY_GRASP -> {
                // A hand thrust straight up through the rock, clutching; the other braced down.
                float thrust = move(age, 0, GeoMotion.GRASPED, Ease.SNAP), clutch = Mth.sin(Mth.clamp((age - 2F) / 4F, 0, 1) * Mth.PI) * .15F;
                set(main, -3F * thrust + clutch, 0, -inward * .1F);
                set(off, .2F, 0, inward * .25F);
            }
            default -> { }
        }
    }

    /**
     * Telepathy's gestures, with the same conventions as {@link #sonic}: {@code main} casts, {@code off} is the other arm;
     * an arm swings outward with {@code z = -inward * k} (main) or {@code z = inward * k} (off). The temple is
     * {@code (-2.35, inward * .1, inward * .55)}: the arm raised and turned in until two fingers touch beside the eye.
     */
    private static void telepathy(ArmPose pose, ModelPart main, ModelPart off, float inward, float aimX, float aimY,
                                  float age, float ageInTicks) {
        switch (pose) {
            case TELE_READ -> {
                // Two fingers at the temple, trembling a little; the other hand reaching toward the mind.
                float lift = move(age, 0, TeleMotion.LIFTED, Ease.SMOOTH), tremble = Mth.sin(ageInTicks * 2.1F) * .02F;
                set(main, -2.35F * lift + tremble, inward * .1F * lift, inward * .55F * lift);
                set(off, Mth.lerp(lift, -.2F, aimX + .35F), aimY * .6F, inward * .08F);
            }
            case TELE_SUGGEST -> {
                // A palm out at the mind, then lowered slowly: easy now.
                float press = move(age, TeleMotion.PRESSING, TeleMotion.PRESSED, Ease.SMOOTH);
                set(main, Mth.lerp(press, aimX, -.85F), aimY + inward * .1F, -inward * .1F);
                set(off, -.15F, 0, inward * .1F);
            }
            case TELE_LINK -> {
                // Both hands to the temples, then opened outward to every mind around.
                float lift = move(age, 0, TeleMotion.LIFTED, Ease.SMOOTH), open = move(age, TeleMotion.OPENING, TeleMotion.OPENED, Ease.SMOOTH);
                float x = Mth.lerp(open, -2.35F * lift, -1.3F), y = .1F * lift * (1 - open), z = Mth.lerp(open, .55F * lift, -1.0F);
                set(main, x, inward * y, inward * z);
                set(off, x, -inward * y, -inward * z);
            }
            case TELE_PUPPET -> {
                // Both hands raised before the face, fingers hooked down as if on strings, twitching the body along.
                float raise = move(age, 0, TeleMotion.LIFTED, Ease.SMOOTH);
                float a = Mth.sin(ageInTicks * 1.7F) * .05F, b = Mth.sin(ageInTicks * 1.7F + 1.5F) * .05F;
                set(main, Mth.lerp(raise, 0, aimX - .45F) + a, aimY + inward * .15F, 0);
                set(off, Mth.lerp(raise, 0, aimX - .2F) + b, aimY - inward * .3F, inward * .1F);
            }
            case TELE_NIGHTMARE -> {
                // A hand drawn down over the face, then flung out at the mind; the other held back, low and wide.
                float draw = move(age, 0, TeleMotion.DRAWN, Ease.SMOOTH), fling = move(age, TeleMotion.DRAWN, TeleMotion.FLUNG, Ease.SNAP);
                set(main, Mth.lerp(fling, -2.6F + .7F * draw, aimX - .1F), Mth.lerp(fling, inward * .6F, aimY), 0);
                set(off, .3F * fling, 0, inward * .35F);
            }
            case TELE_COMMAND -> {
                // Two fingers raised beside the head, then a sharp point at the mind.
                float raise = move(age, 0, TeleMotion.POINTING - .5F, Ease.SMOOTH), snap = move(age, TeleMotion.POINTING, TeleMotion.POINTED, Ease.SNAP);
                set(main, Mth.lerp(snap, -2.6F * raise, aimX - .05F), Mth.lerp(snap, inward * .2F, aimY), 0);
                set(off, -.9F, -inward * .5F, 0);
            }
            case TELE_LISTEN -> {
                // Fingers at both temples, still, listening.
                float lift = move(age, 0, TeleMotion.LIFTED, Ease.SMOOTH), breath = Mth.sin(ageInTicks * .3F) * .02F;
                set(main, -2.45F * lift + breath, inward * .15F * lift, inward * .6F * lift);
                set(off, -2.45F * lift - breath, -inward * .15F * lift, -inward * .6F * lift);
            }
            case TELE_WEAVE -> {
                // Hands weaving opposite circles before the chest, spinning the dream.
                float turn = age * .45F;
                set(main, -1.25F + Mth.sin(turn) * .18F, inward * (.35F + Mth.cos(turn) * .18F), 0);
                set(off, -1.25F + Mth.sin(turn + Mth.PI) * .18F, -inward * (.35F + Mth.cos(turn + Mth.PI) * .18F), 0);
            }
            case TELE_PERSUADE -> {
                // An open palm held out to the mind, swaying gently; the other hand on the heart.
                float reach = move(age, 0, TeleMotion.REACHED, Ease.SMOOTH), sway = Mth.sin(ageInTicks * .2F) * .04F;
                set(main, Mth.lerp(reach, -.3F, aimX + .1F) + sway, aimY + inward * .05F, -inward * .05F);
                set(off, -1.0F * reach, -inward * .8F * reach, 0);
            }
            case TELE_MEMORY -> {
                // A palm passed slowly before the eyes, wiping back through time.
                float lift = move(age, 0, TeleMotion.LIFTED, Ease.SMOOTH), sweep = move(age, 0, TeleMotion.SWEPT, Ease.SMOOTH);
                set(main, -1.9F * lift, Mth.lerp(sweep, inward * .6F, -inward * .4F), 0);
                set(off, -.2F, 0, inward * .12F);
            }
            case TELE_HIVE -> {
                // Palms raised, then pressed outward to the friends being linked.
                float raise = move(age, 0, TeleMotion.RAISED, Ease.SMOOTH), open = move(age, TeleMotion.OPENING, TeleMotion.OPENED, Ease.SMOOTH);
                float x = Mth.lerp(open, -2.0F * raise, -1.4F), out = Mth.lerp(open, .5F * raise, 1.1F);
                set(main, x, 0, -inward * out);
                set(off, x, 0, inward * out);
            }
            case TELE_AWAKEN -> {
                // Fingers at both temples as every mind near floods in, shaking harder; then, as it breaks through, the
                // arms flung open, low and wide.
                float lift = move(age, -.8F, TeleMotion.LIFTED, Ease.SMOOTH);
                float go = move(age, TeleMotion.AWAKENED, TeleMotion.AWAKENED + 2, Ease.SNAP);
                float shake = Mth.sin(age * 2.3F) * .04F * Beats.between(age, 0, TeleMotion.AWAKENED) * (1 - go);
                set(main, Mth.lerp(go, -2.45F * lift, -.3F) + shake, inward * .15F * lift * (1 - go),
                        Mth.lerp(go, inward * .6F * lift, -inward * 1.2F));
                set(off, Mth.lerp(go, -2.45F * lift, -.3F) - shake, -inward * .15F * lift * (1 - go),
                        Mth.lerp(go, -inward * .6F * lift, inward * 1.2F));
            }
            default -> { }
        }
    }

    /**
     * Firebending, with the conventions of {@link #telepathy}: {@code main} is the rear (cross) arm and {@code off} the
     * lead (jab) arm; {@code rear} and {@code lead} are the legs on those sides. {@code y = inward * k} turns the main
     * arm across the body, and {@code z = -inward * k} lifts it outward (the other side takes the opposite signs).
     * The whole body's turn (the roundhouse's twist, the sweep's spin, the backflip) is {@code FightingStylePoseRenderer}.
     */
    private static void firebend(PlayerModel<?> model, LivingEntity entity, ArmPose pose, ModelPart main, ModelPart off,
                                 ModelPart rear, ModelPart lead, float inward, float aimX, float aimY, float age) {
        switch (pose) {
            case FIRE_JAB, FIRE_CROSS -> {
                // A fist snapped out along the aim and drawn back to guard; the other fist stays up at the chin.
                float punch = move(age, 0, PyroMotion.PUNCHED, Ease.SNAP) * (1 - move(age, PyroMotion.RETURNING, PyroMotion.RETURNED, Ease.SMOOTH));
                boolean cross = pose == ArmPose.FIRE_CROSS;
                ModelPart striking = cross ? main : off, guard = cross ? off : main;
                float side = cross ? inward : -inward;
                set(striking, Mth.lerp(punch, -1.3F, aimX + .04F), Mth.lerp(punch, side * .5F, aimY + side * .1F),
                        Mth.lerp(punch, -side * .1F, 0));
                set(guard, -1.4F, -side * .55F, side * .12F);
                // A fighting stance: lead foot forward, rear foot back, the rear one driving the cross.
                set(lead, -.28F - (cross ? 0 : .08F * punch), 0, inward * .05F);
                set(rear, .32F + (cross ? .12F * punch : 0), 0, -inward * .05F);
            }
            case FIRE_KICK -> {
                // The rear leg chambers, swings round at hip height from its own side across, and comes back down.
                float chamber = move(age, 0, PyroMotion.CHAMBERED, Ease.SMOOTH), swing = move(age, 1.5F, PyroMotion.SWUNG, Ease.SMOOTH),
                        recover = move(age, PyroMotion.KICK_RECOVERING, PyroMotion.KICK_DOWN, Ease.SMOOTH);
                float lift = chamber * (1 - recover);
                set(rear, -1.45F * lift, Mth.lerp(swing, -inward * .95F, inward * .55F) * lift, -inward * .32F * lift);
                set(lead, .12F * lift, 0, inward * .08F * lift);
                // Arms flung out for balance: the rear arm swings back as the leg goes forward.
                set(main, .55F * swing * (1 - recover), inward * .2F, -inward * (.35F + .5F * lift));
                set(off, -1.1F * (1 - recover) - .2F, -inward * .45F * lift, inward * (.25F + .6F * lift));
            }
            case FIRE_SWEEP_KICK -> {
                // Dropped low on the lead leg; the rear leg swept straight out at the ankle; both hands to the ground.
                float settle = smooth(age / 2F) * (1 - smooth((age - 10) / 4F));
                set(rear, -.12F * settle, -inward * .35F * settle, -inward * 1.3F * settle);
                set(lead, -.95F * settle, inward * .15F * settle, inward * .1F * settle);
                set(main, -.6F * settle, 0, -inward * .3F * settle);
                set(off, -.6F * settle, 0, inward * .3F * settle);
            }
            case FIRE_STEP -> {
                // The palm on the far side shoves out against the jet's direction; the near arm guards; feet tucked.
                Vec3 travel = entity instanceof Player player
                        ? com.jayptucker.heroesevolved.flight.FlightVisualGeometry.travel(player) : entity.getDeltaMovement();
                float yaw = entity.yBodyRot * Mth.DEG_TO_RAD;
                double sideways = travel.x * -Math.cos(yaw) + travel.z * -Math.sin(yaw);
                double ahead = travel.x * -Math.sin(yaw) + travel.z * Math.cos(yaw);
                float settle = 1 - smooth((age - 5) / 5F);
                if (ahead < -Math.abs(sideways)) {
                    // Straight back: both palms thrust forward, the jets pushing from the hands.
                    set(main, -1.45F * settle, inward * .2F, -inward * .1F);
                    set(off, -1.45F * settle, -inward * .2F, inward * .1F);
                } else {
                    // Moving to the player's right means the left palm pushes out to the left, and the other way.
                    boolean towardRight = sideways > 0;
                    ModelPart push = towardRight ? model.leftArm : model.rightArm;
                    ModelPart near = towardRight ? model.rightArm : model.leftArm;
                    float out = towardRight ? -1 : 1;
                    set(push, -.15F * settle, 0, out * 1.45F * settle);
                    set(near, -1.25F * settle, out * .45F * settle, out * .1F);
                }
                set(model.rightLeg, -.35F * settle, 0, .12F * settle);
                set(model.leftLeg, -.25F * settle, 0, -.12F * settle);
            }
            case FIRE_FLIP -> {
                // Arms thrown up and back over the head; the knees drawn in through the turn, then straight to land.
                float throwUp = smooth(age / 2.5F) * (1 - smooth((age - 9) / 4F));
                float tuck = Mth.sin(Mth.PI * Mth.clamp(age / 11F, 0, 1));
                set(main, -2.85F * throwUp, 0, -inward * .35F * throwUp);
                set(off, -2.85F * throwUp, 0, inward * .35F * throwUp);
                set(rear, -1.35F * tuck, 0, -inward * .1F);
                set(lead, -1.5F * tuck, 0, inward * .1F);
            }
            case FIRE_PALM -> {
                // Dragon Coil's landing: a low horse stance, feet wide and knees bent; the rear palm thrust out at the
                // foe, fingers up, and the lead fist drawn back to the hip.
                float settle = smooth(age / 2F) * (1 - smooth((age - 11) / 4F));
                set(main, Mth.lerp(settle, -.4F, aimX + .05F), aimY + inward * .12F * settle, -inward * .08F * settle);
                set(off, -.35F * settle, -inward * .25F * settle, inward * .55F * settle);
                set(rear, -.55F * settle, 0, -inward * .42F * settle);
                set(lead, -.55F * settle, 0, inward * .42F * settle);
            }
            default -> { }
        }
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }

    /**
     * Electrokinesis's fighting style, with the conventions of {@link #firebend} ({@code main} the rear arm, {@code off}
     * the lead). Quicker and more upright than firebending: a boxer's guard, sparks snapped from open fingers, a clap,
     * a slam to one knee, and dodges with the arms flung back like a body pulled along by its own bolt.
     */
    private static void lightningStyle(PlayerModel<?> model, LivingEntity entity, ArmPose pose, ModelPart main, ModelPart off,
                                       ModelPart rear, ModelPart lead, float inward, float aimX, float aimY, float age) {
        switch (pose) {
            case ELECTRO_JAB, ELECTRO_CROSS -> {
                // Snapped out faster than a firebender's fist and pulled straight back to a high guard.
                float punch = smooth(age / 1.2F) * (1 - smooth((age - 3.5F) / 4F));
                boolean cross = pose == ArmPose.ELECTRO_CROSS;
                ModelPart striking = cross ? main : off, guard = cross ? off : main;
                float side = cross ? inward : -inward;
                set(striking, Mth.lerp(punch, -1.55F, aimX + .02F), Mth.lerp(punch, side * .42F, aimY + side * .06F),
                        Mth.lerp(punch, -side * .08F, side * .05F));
                set(guard, -1.75F, -side * .48F, side * .1F);
                set(lead, -.22F - (cross ? 0 : .06F * punch), 0, inward * .04F);
                set(rear, .26F + (cross ? .1F * punch : 0), 0, -inward * .04F);
            }
            case ELECTRO_CLAP -> {
                // Both arms thrown wide, then swung in to meet palm to palm in front of the chest, held as the fan goes.
                float wind = smooth(age / 1.2F), meet = smooth((age - 1) / 1.5F), recover = smooth((age - 7) / 5F);
                float x = Mth.lerp(meet, -1.1F, aimX + .25F);
                float across = Mth.lerp(meet, -.85F, .42F) * wind;
                set(main, Mth.lerp(recover, x, -.2F), inward * across * (1 - recover), -inward * .55F * wind * (1 - meet));
                set(off, Mth.lerp(recover, x, -.2F), -inward * across * (1 - recover), inward * .55F * wind * (1 - meet));
                float stance = 1 - recover;
                set(lead, -.32F * stance, 0, inward * .1F * stance);
                set(rear, .3F * stance, 0, -inward * .1F * stance);
            }
            case ELECTRO_SLAM -> {
                // Dropped onto the rear fist on the floor in front (the body folds 62 degrees to it, the arm aimed and
                // nearly straight); the lead arm flung wide and low for balance (thrown back, the folded body carried it
                // up behind her back).
                float drop = smooth(age / 2F) * (1 - smooth((age - 10) / 4F));
                set(main, Mth.lerp(drop, -1.5F, -.1F), inward * .15F * drop, -inward * .08F);
                set(off, -.3F * drop, -inward * .1F, inward * (.1F + .9F * drop));
                set(lead, -1.25F * drop, 0, inward * .08F * drop);
                set(rear, .95F * drop, 0, -inward * .12F * drop);
            }
            case ELECTRO_STEP, ELECTRO_FLASH -> {
                // Pulled along by the bolt: both arms flung back behind the body, legs together, then settling.
                float flung = smooth(age / 1.2F) * (1 - smooth((age - 4) / 5F));
                boolean back = pose == ArmPose.ELECTRO_FLASH;
                set(main, (back ? -.9F : .65F) * flung, inward * .12F, -inward * (.35F + .3F * flung));
                set(off, (back ? -.9F : .65F) * flung, -inward * .12F, inward * (.35F + .3F * flung));
                set(lead, (back ? -.5F : -.2F) * flung, 0, inward * .06F);
                set(rear, (back ? .15F : .2F) * flung, 0, -inward * .06F);
            }
            default -> { }
        }
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }

    /**
     * Geokinesis's earthbending, after Hung Gar. The feet are always set wide and low and the power comes up from them:
     * a bridge arm out in front and a fist chambered at the hip; palms rising to lift a stone; a straight punch from the
     * hip; a knee raised and stamped; palms thrust up for a pillar; forearms brought up edge-on for a wall; both palms
     * driven forward; arms straining overhead to hold a mountain up and fists brought down to drop it; a tiger claw raked
     * across; a gauntlet thrown out straight; a surfer's crouch; palms laid flat over the ground to listen; a raised fist
     * crushing; arms swept up and apart for a tent; and a braced side-on slide over a low palm.
     */
    private static void earthbend(ArmPose pose, ModelPart main, ModelPart off, ModelPart rear, ModelPart lead,
                                  float inward, float aimX, float aimY, float age, float ticks, boolean rightHanded) {
        // Low, wide legs under every earth pose, the lead knee a touch forward. Always fully set (a ramp from
        // legs-together made every change of move snap the legs shut and open again).
        float wide = 1;
        set(lead, -.12F * wide, 0, inward * .5F * wide);
        set(rear, .1F * wide, 0, -inward * .5F * wide);
        switch (pose) {
            case EARTH_STANCE -> {
                float breath = Mth.sin(ticks * .12F) * .03F;
                set(off, -1.15F * wide + breath, -inward * .25F, inward * .08F);
                set(main, .3F * wide - breath, 0, -inward * .14F);
            }
            case EARTH_LIFT -> {
                float rise = move(age, 0, GeoMotion.LIFTED, Ease.SMOOTH);
                float x = Mth.lerp(rise, .25F, -1.25F);
                set(main, x, inward * .18F * rise, -inward * .12F);
                set(off, x, -inward * .18F * rise, inward * .12F);
            }
            case EARTH_STRIKE -> {
                float punch = move(age, -.8F, GeoMotion.STRUCK, Ease.SNAP), recover = move(age, GeoMotion.SETTLING, GeoMotion.SETTLED, Ease.SMOOTH);
                set(main, Mth.lerp(recover, Mth.lerp(punch, .35F, aimX), -.3F), aimY * punch * (1 - recover), -inward * .1F * (1 - punch));
                set(off, Mth.lerp(punch, -1F, .35F), 0, inward * .14F);
                set(lead, -.35F * wide, 0, inward * .35F);
                set(rear, .3F * wide, 0, -inward * .35F);
            }
            case EARTH_STOMP -> {
                float raise = move(age, 0, GeoMotion.RAISED, Ease.SMOOTH), stamp = move(age, GeoMotion.RAISED, GeoMotion.STAMPED, Ease.SNAP),
                        recover = move(age, GeoMotion.STAMP_SETTLING, GeoMotion.STAMP_SETTLING + 5, Ease.SMOOTH);
                set(lead, Mth.lerp(stamp, -1.25F * raise, -.1F), 0, inward * Mth.lerp(stamp, .15F, .5F));
                float x = Mth.lerp(stamp, -1.5F * raise, -.35F);
                x = Mth.lerp(recover, x, -.5F);
                set(main, x, 0, -inward * (.2F + .35F * stamp));
                set(off, x, 0, inward * (.2F + .35F * stamp));
            }
            case EARTH_RAISE -> {
                float low = move(age, 0, GeoMotion.STRUCK, Ease.SMOOTH), up = move(age, GeoMotion.STRUCK, GeoMotion.RISEN, Ease.SNAP),
                        recover = move(age, 9, 14, Ease.SMOOTH);
                float x = Mth.lerp(up, Mth.lerp(low, -.3F, .35F), -2.55F);
                x = Mth.lerp(recover, x, -.6F);
                set(main, x, inward * .1F, -inward * .15F);
                set(off, x, -inward * .1F, inward * .15F);
            }
            case EARTH_WALL -> {
                float up = move(age, GeoMotion.WALL_RISING, GeoMotion.WALLED, Ease.SNAP), recover = move(age, 10, 15, Ease.SMOOTH);
                float x = Mth.lerp(recover, Mth.lerp(up, -.3F, -1.95F), -.7F);
                set(main, x, inward * .3F * up, 0);
                set(off, x, -inward * .3F * up, 0);
            }
            case EARTH_SHOVE -> {
                float draw = move(age, 0, GeoMotion.STRUCK, Ease.SMOOTH), thrust = move(age, GeoMotion.STRUCK, GeoMotion.SHOVED, Ease.SNAP),
                        recover = move(age, 7, 12, Ease.SMOOTH);
                float x = Mth.lerp(thrust, Mth.lerp(draw, -.6F, -.9F), aimX + .05F);
                x = Mth.lerp(recover, x, -.5F);
                set(main, x, inward * .12F * thrust + aimY * thrust, -inward * .15F * (1 - thrust));
                set(off, x, -inward * .12F * thrust + aimY * thrust, inward * .15F * (1 - thrust));
                set(lead, -.4F * wide, 0, inward * .3F);
                set(rear, .35F * wide, 0, -inward * .3F);
            }
            case EARTH_HEAVE -> {
                float up = move(age, 0, GeoMotion.LIFTED - 1, Ease.SMOOTH), strain = Mth.sin(ticks * 1.7F) * .035F * up;
                set(main, -2.45F * up + strain, inward * .12F, -inward * (.35F + strain));
                set(off, -2.45F * up - strain, -inward * .12F, inward * (.35F - strain));
            }
            case EARTH_SLAM -> {
                float over = move(age, 0, GeoMotion.OVER, Ease.SMOOTH), down = move(age, GeoMotion.OVER, GeoMotion.SLAMMED, Ease.SNAP),
                        recover = move(age, 8, 13, Ease.SMOOTH);
                float x = Mth.lerp(down, -2.95F * over, -.4F);
                x = Mth.lerp(recover, x, -.4F);
                set(main, x, inward * .15F, -inward * .1F);
                set(off, x, -inward * .15F, inward * .1F);
            }
            case EARTH_CLAW -> {
                float rake = smooth(age / 1.8F), recover = smooth((age - 5) / 4F);
                set(off, Mth.lerp(recover, Mth.lerp(rake, -2.0F, aimX + .35F), -1.1F),
                        Mth.lerp(rake, -inward * .45F, inward * .35F) + aimY * rake, inward * .12F);
                set(main, .35F, 0, -inward * .14F);
                set(lead, -.3F * wide, 0, inward * .4F);
            }
            case EARTH_GAUNTLET -> {
                float out = smooth(age / 1.4F), recover = smooth((age - 7) / 5F);
                set(main, Mth.lerp(recover, Mth.lerp(out, .3F, aimX), -.4F), aimY * out * (1 - recover), 0);
                set(off, .35F, 0, inward * .14F);
            }
            case EARTH_SURF -> {
                float settle = smooth(age / 4F), sway = Mth.sin(ticks * .25F);
                set(off, (-1.0F + .1F * sway) * settle, -inward * .2F, inward * (.6F + .1F * sway) * settle);
                set(main, (.3F - .1F * sway) * settle, inward * .2F, -inward * (.8F - .1F * sway) * settle);
                set(lead, -.45F * settle, inward * .15F, inward * .2F);
                set(rear, (.4F + .05F * sway) * settle, -inward * .15F, -inward * .2F);
            }
            case EARTH_LISTEN -> {
                float lay = smooth(age / 5F), breath = Mth.sin(ticks * .1F) * .02F;
                set(main, -.5F * lay + breath, 0, -inward * .45F * lay);
                set(off, -.5F * lay - breath, 0, inward * .45F * lay);
            }
            case EARTH_CRUSH -> {
                float up = move(age, 0, GeoMotion.STRUCK, Ease.SMOOTH), clench = move(age, GeoMotion.CLENCHING, GeoMotion.CLENCHED, Ease.SNAP),
                        shake = Mth.sin(ticks * 2.3F) * .04F * clench;
                set(main, -2.0F * up + .45F * clench + shake, inward * .1F, -inward * .1F);
                set(off, .35F, 0, inward * .14F);
            }
            case EARTH_TENT -> {
                float up = move(age, 0, GeoMotion.TENT_UP, Ease.SMOOTH), apart = move(age, GeoMotion.TENT_UP, GeoMotion.TENT_APART, Ease.SMOOTH);
                set(main, -2.6F * up + .4F * apart, 0, -inward * (.2F + .7F * apart));
                set(off, -2.6F * up + .4F * apart, 0, inward * (.2F + .7F * apart));
            }
            case EARTH_SLIDE_LEFT, EARTH_SLIDE_RIGHT -> {
                // The palm on the side the ground carries you hangs low over it; the other holds the guard.
                boolean towardOff = (pose == ArmPose.EARTH_SLIDE_LEFT) == rightHanded;
                ModelPart low = towardOff ? off : main, guard = towardOff ? main : off;
                float out = low == off ? inward : -inward, on = smooth(age / 1.5F);
                set(low, -.35F * on, 0, out * .95F * on);
                set(guard, -1.15F * on, (low == off ? -inward : inward) * .3F, 0);
                set(lead, -.1F, 0, inward * .65F * on);
                set(rear, .1F, 0, -inward * .65F * on);
            }
            case EARTH_AWAKEN -> {
                // Palms pressed down toward the ground, shaking harder; then thrust up with the earth as it rises and
                // held up under the rocks; swung down and out wide as they are thrown, palms driving outward; and
                // brought back to the bridge and the chambered fist.
                int thrown = GeoMotion.AWAKENED + com.jayptucker.heroesevolved.phasing.EarthGeometry.AWAKEN_THROW;
                float lay = move(age, -.8F, 5, Ease.SMOOTH);
                float up = move(age, GeoMotion.AWAKENED, GeoMotion.AWAKENED + 3, Ease.SNAP);
                float drive = move(age, thrown - 2, thrown + 1, Ease.SNAP);
                float settle = move(age, thrown + 6, thrown + 14, Ease.SMOOTH);
                float shake = Mth.sin(ticks * 2.4F) * .05F * Beats.between(age, 0, GeoMotion.AWAKENED) * (1 - up);
                float x = Mth.lerp(drive, Mth.lerp(up, -.55F * lay, -2.55F), -1.5F);
                float outward = Mth.lerp(drive, Mth.lerp(up, .4F, .15F), 1.05F);
                set(main, Mth.lerp(settle, x, .3F) + shake, inward * .1F * up * (1 - drive) * (1 - settle),
                        Mth.lerp(settle, -inward * outward, -inward * .14F));
                set(off, Mth.lerp(settle, x, -1.15F) - shake, -inward * Mth.lerp(settle, .1F * up * (1 - drive), .25F),
                        Mth.lerp(settle, inward * outward, inward * .08F));
            }
            default -> { }
        }
    }

    /**
     * Hydrokinesis and waterbending, with the conventions of {@link #firebend} ({@code main} the rear arm, {@code off}
     * the lead). Water moves in arcs, so every gesture swings from the shoulder through a curve and follows through,
     * never a straight jab: a whip drawn overhead and cracked down, a heave from the hips, arms circling with the
     * octopus's, a surfer's balance.
     */
    private static void waterbend(PlayerModel<?> model, LivingEntity entity, ArmPose pose, ModelPart main, ModelPart off,
                                  ModelPart rear, ModelPart lead, float inward, float aimX, float aimY, float age) {
        switch (pose) {
            case WATER_WHIP -> {
                // Drawn up and back over the shoulder, then cracked down along the aim and followed through low.
                float wind = move(age, 0, HydroMotion.WOUND, Ease.SMOOTH), crack = move(age, HydroMotion.WOUND, HydroMotion.CRACKED, Ease.SNAP),
                        follow = move(age, HydroMotion.CRACKED + .4F, HydroMotion.FOLLOWED, Ease.SMOOTH),
                        recover = move(age, HydroMotion.SETTLING, HydroMotion.SETTLED, Ease.SMOOTH);
                float x = Mth.lerp(crack, Mth.lerp(wind, -.4F, -2.85F), aimX + .1F) + .45F * follow;
                set(main, Mth.lerp(recover, x, -.3F), inward * Mth.lerp(crack, -.15F, .2F) + aimY * crack, -inward * .25F * (1 - crack));
                set(off, -.7F - .2F * wind, -inward * .35F, inward * (.15F + .25F * crack));
                set(lead, -.3F * (1 - recover), 0, inward * .06F);
                set(rear, .25F * (1 - recover), 0, -inward * .06F);
            }
            case WATER_SNARE -> {
                // Flung out to throw, then hauled back hand over fist to the chest.
                float throwOut = move(age, -.8F, HydroMotion.THROWN, Ease.SNAP), haul = move(age, HydroMotion.HAULING, HydroMotion.HAULED, Ease.SMOOTH);
                set(main, Mth.lerp(haul, Mth.lerp(throwOut, -1.2F, aimX), -1.25F), Mth.lerp(haul, aimY, inward * .7F), -inward * .1F);
                set(off, Mth.lerp(haul, -.9F, -1.4F), -inward * Mth.lerp(haul, .3F, .5F), inward * .12F);
                set(lead, -.35F * (1 - haul) + .1F * haul, 0, inward * .06F);
                set(rear, .2F + .25F * haul, 0, -inward * .06F);
            }
            case WATER_HEAVE -> {
                // Both arms swept low and back, then heaved up and forward together as the wave rises.
                float scoop = move(age, 0, HydroMotion.SCOOPED, Ease.SMOOTH), heave = move(age, HydroMotion.SCOOPED, HydroMotion.HEAVED, Ease.SNAP),
                        recover = move(age, 9, 14, Ease.SMOOTH);
                float x = Mth.lerp(heave, Mth.lerp(scoop, -.2F, .55F), aimX - .45F);
                x = Mth.lerp(recover, x, -.25F);
                set(main, x, inward * .1F * heave, -inward * (.25F - .15F * heave));
                set(off, x, -inward * .1F * heave, inward * (.25F - .15F * heave));
                set(lead, -.4F * heave * (1 - recover), 0, inward * .1F);
                set(rear, .35F * heave * (1 - recover), 0, -inward * .1F);
            }
            case WATER_OCTOPUS -> {
                // Arms held out from the sides, palms open, turning slow circles with the arms of water.
                float open = smooth(age / 4F);
                float circle = Mth.sin(age * .16F) * .18F, lift = Mth.cos(age * .16F) * .12F;
                set(main, -.45F * open + circle, inward * .1F, -inward * (1.15F * open + lift));
                set(off, -.45F * open - circle, -inward * .1F, inward * (1.15F * open - lift));
                set(lead, -.12F * open, 0, inward * .18F * open);
                set(rear, .12F * open, 0, -inward * .18F * open);
            }
            case WATER_BURST -> {
                // Every arm thrown out at once: both arms flung wide and up.
                float fling = move(age, -.8F, HydroMotion.FLUNG, Ease.SNAP)
                        * (1 - move(age, HydroMotion.BURST_SETTLING, HydroMotion.BURST_SETTLED, Ease.SMOOTH));
                set(main, -.9F * fling, 0, -inward * 1.6F * fling);
                set(off, -.9F * fling, 0, inward * 1.6F * fling);
                set(lead, -.2F * fling, 0, inward * .2F * fling);
                set(rear, .2F * fling, 0, -inward * .2F * fling);
            }
            case WATER_SURF -> {
                // A surfer's stance: lead arm out ahead, rear arm out behind, knees soft and swaying with the wave.
                float settle = smooth(age / 4F), sway = Mth.sin(age * .21F);
                set(off, (-.95F + .1F * sway) * settle, -inward * .25F, inward * (.85F + .1F * sway) * settle);
                set(main, (.45F - .1F * sway) * settle, inward * .2F, -inward * (.95F - .1F * sway) * settle);
                set(lead, -.45F * settle, inward * .15F, inward * .12F);
                set(rear, (.4F + .05F * sway) * settle, -inward * .15F, -inward * .12F);
            }
            case WATER_LEAP -> {
                // Thrown off the crest: arms up, knees drawn in, then reaching down to land.
                float up = smooth(age / 2F), land = smooth((age - 9) / 5F);
                set(main, Mth.lerp(land, -2.75F * up, -.6F), 0, -inward * .3F);
                set(off, Mth.lerp(land, -2.75F * up, -.6F), 0, inward * .3F);
                float tuck = Mth.sin(Mth.PI * Mth.clamp(age / 12F, 0, 1));
                set(lead, -1.1F * tuck, 0, inward * .08F);
                set(rear, -.9F * tuck, 0, -inward * .08F);
            }
            case WATER_CALL -> {
                // Both arms raised high and circling, calling the water up.
                float raise = move(age, 0, HydroMotion.SET + 1, Ease.SMOOTH), circle = Mth.sin(age * .2F) * .3F;
                set(main, -2.65F * raise, inward * circle * raise, -inward * (.4F + .1F * Mth.cos(age * .2F)) * raise);
                set(off, -2.65F * raise, inward * circle * raise, inward * (.4F - .1F * Mth.cos(age * .2F)) * raise);
                set(lead, -.15F * raise, 0, inward * .15F * raise);
                set(rear, .15F * raise, 0, -inward * .15F * raise);
            }
            case WATER_LASH -> {
                // The lead hand flicks a lash from down by the hip, up and out along the aim, and back.
                float flick = move(age, -.8F, HydroMotion.FLICKED, Ease.SNAP) * (1 - move(age, HydroMotion.RETURNING, HydroMotion.RETURNED, Ease.SMOOTH));
                set(off, Mth.lerp(flick, .25F, aimX + .1F), Mth.lerp(flick, -inward * .45F, aimY - inward * .15F), inward * .2F * (1 - flick));
                set(main, -1.0F, inward * .3F, -inward * .1F);
                set(lead, -.3F - .08F * flick, 0, inward * .05F);
                set(rear, .3F, 0, -inward * .05F);
            }
            case WATER_BACKHAND -> {
                // The rear hand starts across the chest and sweeps out to its own side along the aim.
                float sweep = move(age, -.8F, HydroMotion.FLICKED, Ease.SNAP)
                        * (1 - move(age, HydroMotion.RETURNING + .5F, HydroMotion.RETURNED + .5F, Ease.SMOOTH));
                set(main, Mth.lerp(sweep, -1.3F, aimX + .05F), Mth.lerp(sweep, inward * .95F, aimY - inward * .3F), -inward * .15F * sweep);
                set(off, -1.0F, -inward * .3F, inward * .1F);
                set(lead, -.28F, 0, inward * .05F);
                set(rear, .32F + .1F * sweep, 0, -inward * .05F);
            }
            case WATER_DAGGERS -> {
                // Both hands drawn back to the shoulders, then thrust out together, fingers spread, throwing the ice.
                float draw = move(age, 0, HydroMotion.DRAWN, Ease.SMOOTH), thrust = move(age, HydroMotion.DRAWN, HydroMotion.THROWN_OUT, Ease.SNAP),
                        recover = move(age, HydroMotion.SETTLING, 12, Ease.SMOOTH);
                float x = Mth.lerp(thrust, Mth.lerp(draw, -.6F, -1.9F), aimX);
                x = Mth.lerp(recover, x, -.4F);
                set(main, x, inward * Mth.lerp(thrust, .15F, -.08F) + aimY * thrust, -inward * .2F * (1 - thrust));
                set(off, x, -inward * Mth.lerp(thrust, .15F, -.08F) + aimY * thrust, inward * .2F * (1 - thrust));
                set(lead, -.35F * (1 - recover), 0, inward * .06F);
                set(rear, .3F * (1 - recover), 0, -inward * .06F);
            }
            case WATER_WHEEL -> {
                // Low, both arms swept out to the sides as the body turns, carrying the ring of water round.
                float out = smooth(age / 2F) * (1 - smooth((age - 10) / 4F));
                set(main, -.5F * out, inward * .1F, -inward * 1.35F * out);
                set(off, -.5F * out, -inward * .1F, inward * 1.35F * out);
                set(lead, -.75F * out, 0, inward * .2F * out);
                set(rear, .3F * out, 0, -inward * .25F * out);
            }
            case WATER_FLOW -> {
                // Skating on water: the trailing palm pushes down and back against the flow, the other arm forward.
                Vec3 travel = entity instanceof Player player
                        ? com.jayptucker.heroesevolved.flight.FlightVisualGeometry.travel(player) : entity.getDeltaMovement();
                float yaw = entity.yBodyRot * Mth.DEG_TO_RAD;
                double sideways = travel.x * -Math.cos(yaw) + travel.z * -Math.sin(yaw);
                float settle = 1 - smooth((age - 5) / 5F);
                boolean towardRight = sideways > 0;
                ModelPart push = towardRight ? model.leftArm : model.rightArm;
                ModelPart near = towardRight ? model.rightArm : model.leftArm;
                float out = towardRight ? -1 : 1;
                set(push, .5F * settle, 0, out * .9F * settle);
                set(near, -1.1F * settle, out * .4F * settle, out * .15F);
                set(model.rightLeg, -.3F * settle, 0, .18F * settle);
                set(model.leftLeg, .2F * settle, 0, -.18F * settle);
            }
            case WATER_VAULT -> {
                // The geyser throws the body over backward: arms up and back, knees in, then straight to land.
                float throwUp = smooth(age / 2.5F) * (1 - smooth((age - 10) / 4F));
                float tuck = Mth.sin(Mth.PI * Mth.clamp(age / 12F, 0, 1));
                set(main, -2.85F * throwUp, 0, -inward * .45F * throwUp);
                set(off, -2.85F * throwUp, 0, inward * .45F * throwUp);
                set(rear, -1.3F * tuck, 0, -inward * .1F);
                set(lead, -1.45F * tuck, 0, inward * .1F);
            }
            case WATER_PUSH -> {
                // Both palms pushed straight out together along the aim, braced, trembling with the pressure.
                float brace = move(age, 0, HydroMotion.SET - 1, Ease.SMOOTH), shake = Mth.sin(age * 2.3F) * .02F;
                set(main, Mth.lerp(brace, -.6F, aimX) + shake, aimY + inward * .16F * brace, 0);
                set(off, Mth.lerp(brace, -.6F, aimX) - shake, aimY - inward * .16F * brace, 0);
                set(lead, -.4F * brace, 0, inward * .1F);
                set(rear, .45F * brace, 0, -inward * .1F);
            }
            case WATER_RAISE -> {
                // Palms turned up and lifted, raising the water from the ground.
                float lift = move(age, 0, HydroMotion.RAISED, Ease.SMOOTH), recover = move(age, HydroMotion.LOWERING, HydroMotion.LOWERED, Ease.SMOOTH);
                float x = Mth.lerp(lift, -.45F, -1.95F) * (1 - recover) - .3F * recover;
                set(main, x, inward * .12F, -inward * .28F);
                set(off, x, -inward * .12F, inward * .28F);
                set(lead, -.12F * lift, 0, inward * .12F * lift);
                set(rear, .12F * lift, 0, -inward * .12F * lift);
            }
            case WATER_HEAL -> {
                // Hands cupped together at the chest, then pressed gently out toward the one being healed.
                float cup = move(age, 0, HydroMotion.CUPPED, Ease.SMOOTH), press = move(age, HydroMotion.PRESSING, HydroMotion.PRESSED, Ease.SMOOTH),
                        recover = move(age, HydroMotion.HEAL_SETTLING, HydroMotion.HEAL_SETTLED, Ease.SMOOTH);
                float x = Mth.lerp(press, -1.15F, aimX + .2F) * cup;
                set(main, Mth.lerp(recover, x, -.3F), inward * Mth.lerp(press, .6F, .22F) * cup, 0);
                set(off, Mth.lerp(recover, x, -.3F), -inward * Mth.lerp(press, .6F, .22F) * cup, 0);
            }
            case WATER_AWAKEN -> {
                // Both arms rising high and circling, calling the water up, shaking harder; then flung out wide and up as
                // it bursts out round them, and held there.
                float raise = move(age, 0, 8, Ease.SMOOTH), circle = Mth.sin(age * .45F) * .3F;
                float burst = move(age, HydroMotion.AWAKENED, HydroMotion.AWAKENED + 2, Ease.SNAP);
                float shake = Mth.sin(age * 2.6F) * .05F * Beats.between(age, 0, HydroMotion.AWAKENED) * (1 - burst);
                // Apart above the head, never in front of the face; the burst throws them out wide and up.
                set(main, Mth.lerp(burst, -2.9F * raise, -2.2F) + shake, inward * circle * raise * (1 - burst),
                        inward * Mth.lerp(burst, .3F * raise, 1.1F));
                set(off, Mth.lerp(burst, -2.9F * raise, -2.2F) - shake, inward * circle * raise * (1 - burst),
                        -inward * Mth.lerp(burst, .3F * raise, 1.1F));
                set(lead, -.15F * raise, 0, inward * .15F * raise);
                set(rear, .15F * raise, 0, -inward * .15F * raise);
            }
            default -> { }
        }
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }

    /**
     * The shared fighting-style poses (combat/ComboStyle), with the conventions of {@link #firebend}: {@code main} is
     * the rear arm, {@code off} the lead. For the main arm {@code y = inward * k} turns it across the body; for the off
     * arm {@code y = -inward * k} does. Every move has a wind-up, a strike and a recovery a few ticks long; the whole
     * body's turn is {@code FightingStylePoseRenderer}.
     */
    private static void fighting(PlayerModel<?> model, ArmPose pose, ModelPart main, ModelPart off, ModelPart rear,
                                 ModelPart lead, float inward, float aimX, float aimY, float age) {
        switch (pose) {
            case STYLE_JAB, STYLE_CROSS -> {
                float punch = smooth(age / 1.4F) * (1 - smooth((age - 4) / 4F));
                boolean cross = pose == ArmPose.STYLE_CROSS;
                ModelPart striking = cross ? main : off, guard = cross ? off : main;
                float side = cross ? inward : -inward;
                set(striking, Mth.lerp(punch, -1.4F, aimX + .03F), Mth.lerp(punch, side * .48F, aimY + side * .08F), 0);
                set(guard, -1.55F, -side * .5F, side * .1F);
                stance(lead, rear, inward, .25F, cross ? 0 : .06F * punch, cross ? .1F * punch : 0);
            }
            case SPEED_FLURRY -> {
                // Both fists pumping out and back, out of step, faster than the eye follows.
                float on = smooth(age / 1F);
                float a = .5F + .5F * Mth.sin(age * 3.1F), b = .5F + .5F * Mth.sin(age * 3.1F + Mth.PI);
                set(main, Mth.lerp(a * on, -1.5F, aimX), inward * Mth.lerp(a, .45F, .12F) + aimY * a * on, 0);
                set(off, Mth.lerp(b * on, -1.5F, aimX), -inward * Mth.lerp(b, .45F, .12F) + aimY * b * on, 0);
                stance(lead, rear, inward, .3F, 0, 0);
            }
            case STYLE_HOOK -> {
                // The lead fist swung round the side, elbow up, across into the target.
                float swing = smooth(age / 1.8F), recover = smooth((age - 6) / 4F);
                set(off, Mth.lerp(recover, -1.5F, -1.2F), Mth.lerp(swing, inward * .95F, -inward * .55F) * (1 - recover),
                        inward * .35F * (1 - recover));
                set(main, -1.5F, inward * .5F, -inward * .1F);
                stance(lead, rear, inward, .3F, .1F * swing, 0);
            }
            case CRYO_UPPERCUT -> {
                // Up through the spike on the press (the server grows it then), from low at the side.
                float rise = move(age, -.8F, 1.5F, Ease.SNAP), recover = smooth((age - 7) / 4F);
                set(main, Mth.lerp(recover, Mth.lerp(rise, .25F, -2.55F), -1.2F), inward * .3F, 0);
                set(off, -1.4F, -inward * .45F, inward * .1F);
                stance(lead, rear, inward, .3F, 0, 0);
            }
            case VIBE_GROUND -> {
                // Seam Sweep: a palm flat on the ground under the folded body (VibeMotion), the other forearm across
                // the chest. The legs are the body's stance.
                float on = move(age, -.8F, VibeMotion.ARRIVED, Ease.SNAP) * (1 - move(age, 10, 14, Ease.SMOOTH));
                set(main, -.12F * on, inward * .1F * on, -inward * .06F * on);
                set(off, -1.5F * on, -inward * .9F * on, inward * .1F * on);
            }
            case SPEED_SLIDE -> {
                // Down on one hip, lead leg out ahead, lead arm reaching forward and the other back for balance.
                float on = smooth(age / 1.5F) * (1 - smooth((age - 8) / 4F));
                set(off, -1.6F * on, -inward * .2F, inward * .2F * on);
                set(main, .7F * on, inward * .1F, -inward * .45F * on);
                set(lead, -1.45F * on, 0, inward * .12F * on);
                set(rear, .6F * on, 0, -inward * .2F * on);
            }
            case STYLE_SIDESTEP -> {
                float on = smooth(age / 1F) * (1 - smooth((age - 4) / 5F));
                set(main, -1.55F * on, inward * .5F * on, -inward * .1F);
                set(off, -1.55F * on, -inward * .5F * on, inward * .1F);
                set(lead, -.2F * on, 0, inward * .25F * on);
                set(rear, .15F * on, 0, -inward * .25F * on);
            }
            case KINETIC_BACKSTEP -> {
                float on = smooth(age / 1.2F) * (1 - smooth((age - 5) / 5F));
                set(main, -1.2F * on, inward * .1F, -inward * .3F * on);
                set(off, -1.2F * on, -inward * .1F, inward * .3F * on);
                set(lead, -.55F * on, 0, inward * .05F);
                set(rear, -.2F * on, 0, -inward * .05F);
            }
            case CRYO_SPIN -> {
                float out = smooth(age / 2F) * (1 - smooth((age - 9) / 4F));
                set(main, -.3F * out, 0, -inward * 1.45F * out);
                set(off, -.3F * out, 0, inward * 1.45F * out);
                stance(lead, rear, inward, .2F * out, 0, 0);
            }
            case KINETIC_SWAT, KINETIC_SWAT_OFF -> {
                // A hand flicked across the body: nothing is touched, the foe is batted all the same.
                boolean useMain = pose == ArmPose.KINETIC_SWAT;
                ModelPart arm = useMain ? main : off;
                float s = useMain ? inward : -inward;
                float flick = smooth(age / 1.2F), recover = smooth((age - 5) / 3F);
                set(arm, Mth.lerp(recover, aimX + .2F, -.8F), Mth.lerp(flick, -s * .7F, s * .75F) * (1 - recover), -s * .2F);
                set(useMain ? off : main, -.9F, s * .3F, s * .15F);
                stance(lead, rear, inward, .2F, 0, 0);
            }
            case KINETIC_LIFT -> {
                // A palm turned up and raised: something unseen goes up with it, and is held.
                float lift = smooth(age / 3F), slam = smooth((age - 9) / 2F);
                set(main, Mth.lerp(slam, Mth.lerp(lift, -.9F, -2.55F), -.6F), inward * .2F, -inward * .15F);
                set(off, -1.0F, -inward * .25F, inward * .1F);
                stance(lead, rear, inward, .25F, 0, 0);
            }
            default -> { }
        }
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }

    /**
     * Blur Boxing's skids (speed/SpeedStyle), with the conventions of {@link #fighting}. Back: thrown back with the arms
     * forward, then down on the rear knee with the lead hand dragging on the ground in front and the rear arm flung back,
     * held while the slide runs out, then up. Sideways: crouched low, the trailing hand flat on the ground and the
     * leading leg out straight, the other arm up and out for balance. The drop, lean and side-on turn of the whole body
     * are {@code FightingStylePoseRenderer}.
     */
    private static void speedSkid(PlayerModel<?> model, ArmPose pose, ModelPart main, ModelPart off, ModelPart rear,
                                  ModelPart lead, float inward, float age) {
        if (pose == ArmPose.SPEED_SKID_BACK) {
            float thrown = smooth(age) * (1 - smooth((age - 1.5F) / 2F));
            float kneel = smooth((age - 1) / 2.5F) * (1 - smooth((age - 12) / 5F));
            set(off, Mth.lerp(kneel, -1.25F * thrown, -.3F), -inward * .15F * kneel, inward * (.1F + .12F * kneel));
            set(main, Mth.lerp(kneel, -1.1F * thrown, .75F), inward * .1F, -inward * (.1F + .45F * kneel));
            set(lead, -1.3F * kneel - .2F * thrown, 0, inward * .1F * kneel);
            set(rear, .95F * kneel + .15F * thrown, 0, -inward * .12F * kneel);
        } else {
            // The trailing side (away from the slide) is the one that brakes. A stop turns the body side-on (rear
            // shoulder back), so the run carries on toward the lead side: a sideways skid toward the off hand.
            boolean right = pose == ArmPose.SPEED_SKID_RIGHT || pose == ArmPose.SPEED_SKID_STOP && inward > 0;
            ModelPart brakeArm = right ? model.leftArm : model.rightArm, freeArm = right ? model.rightArm : model.leftArm;
            ModelPart outLeg = right ? model.rightLeg : model.leftLeg, bentLeg = right ? model.leftLeg : model.rightLeg;
            // Outward (away from the body) is +z for the right limbs and -z for the left.
            float brakeOut = right ? -1 : 1, freeOut = -brakeOut;
            float on = smooth(age / 1.5F) * (1 - smooth((age - 9) / 5F));
            float down = smooth((age - .5F) / 2F) * (1 - smooth((age - 9) / 5F));
            set(brakeArm, -.25F * down, 0, brakeOut * (.1F + .55F * down));
            set(freeArm, -.35F * on, 0, freeOut * (.1F + 1.25F * on));
            set(outLeg, -.1F * on, 0, freeOut * (.05F + .6F * on));
            set(bentLeg, -.9F * on, 0, brakeOut * (.05F + .12F * on));
        }
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }

    /**
     * A wall run's limbs (speed/WallRun; the lean out from the wall is FightingStylePoseRenderer's). Up the wall: legs and
     * fists pumping a blur against each other, each foot driven high to strike the face and pushed long down it. Over the
     * top: the main hand slapped down on the lip, the other flung back, the legs tucked and swung through. Off the wall:
     * the arms thrown up by the kick, then hugging the shins round the flip, then out to land.
     * Outward is +z for the right limbs and -z for the left; {@code inward} is -1 for a right-handed player.
     */
    private static void speedWall(PlayerModel<?> model, ArmPose pose, ModelPart main, ModelPart off, ModelPart mainLeg,
                                  ModelPart offLeg, float inward, float age) {
        switch (pose) {
            case SPEED_WALL_RUN -> {
                float s = SpeedMotion.wallStride(age);
                set(mainLeg, -.4F - .85F * s, 0, -inward * .05F);
                set(offLeg, -.4F + .85F * s, 0, inward * .05F);
                set(main, -.35F + .95F * s, 0, -inward * .14F);
                set(off, -.35F - .95F * s, 0, inward * .14F);
            }
            case SPEED_WALL_VAULT -> {
                float plant = move(age, -.8F, SpeedMotion.PLANTED, Ease.SNAP);
                float lift = move(age, SpeedMotion.PLANTED + .5F, SpeedMotion.LANDED, Ease.SMOOTH);
                float tuck = move(age, -.8F, SpeedMotion.PLANTED + 1, Ease.SNAP) * (1 - move(age, SpeedMotion.THROUGH, SpeedMotion.LANDED, Ease.SMOOTH));
                set(main, Mth.lerp(lift, Mth.lerp(plant, -.35F, -1.25F), -.3F), 0, -inward * (.12F - .08F * plant));
                set(off, Mth.lerp(lift, Mth.lerp(plant, -.35F, .75F), 0), 0, inward * (.14F + .3F * plant * (1 - lift)));
                set(mainLeg, -1.5F * tuck, 0, -inward * .06F * tuck);
                set(offLeg, -1.2F * tuck + .15F * (1 - tuck) * plant, 0, inward * .06F * tuck);
            }
            case SPEED_WALL_FLIP -> {
                float kick = 1 - move(age, 0, SpeedMotion.TUCKED, Ease.SNAP);
                float tuck = move(age, .5F, SpeedMotion.TUCKED, Ease.SNAP) * (1 - move(age, SpeedMotion.FLIPPED - 1, SpeedMotion.FLIPPED + 3, Ease.SMOOTH));
                float arm = Mth.lerp(kick, -1.05F * tuck, -2.7F);
                set(main, arm, 0, -inward * (.2F + .15F * kick));
                set(off, arm, 0, inward * (.2F + .15F * kick));
                set(mainLeg, .35F * kick - 1.75F * tuck, 0, -inward * .08F);
                set(offLeg, .25F * kick - 1.6F * tuck, 0, inward * .08F);
            }
            default -> { }
        }
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }

    /** A fighting stance: lead foot forward, rear foot back, plus a little drive from either. */
    private static void stance(ModelPart lead, ModelPart rear, float inward, float spread, float leadDrive, float rearDrive) {
        set(lead, -spread - leadDrive, 0, inward * .05F);
        set(rear, spread + rearDrive, 0, -inward * .05F);
    }

    private static float move(float age, float from, float to, Ease ease) { return Beats.move(age, from, to, ease); }

    private static float smooth(float value) {
        float t = Mth.clamp(value, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private static void frostArm(ModelPart arm, Player player, float partial, Vec3 target, int side) {
        Vec3 aim = target.subtract(CryoBlastGeometry.shoulder(player, partial, side));
        float pitch = (float) -Math.atan2(aim.y, aim.horizontalDistance());
        float yaw = (float) Math.atan2(-aim.x, aim.z);
        float body = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
        set(arm, -Mth.HALF_PI + pitch, yaw - body, 0);
    }

    private static void set(ModelPart arm, float x, float y, float z) {
        arm.xRot = x;
        arm.yRot = y;
        arm.zRot = z;
    }
}

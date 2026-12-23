package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.redshift.RedshiftGeometry;
import com.jayptucker.heroesevolved.redshift.RedshiftMotion;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;

import static com.jayptucker.heroesevolved.redshift.RedshiftMotion.*;

/**
 * Redshift's arms on {@link RedshiftMotion}'s beats, in third person ({@link #third}) and first ({@link #first}), in
 * {@link AuroraPoses}' conventions. Made at a run ({@link RedshiftMotion#strides}), the legs are the run's own and an arm
 * that aims is lifted by as much as the whole body is tipped, so it still points where they look.
 */
public final class RedshiftPoses {
    private RedshiftPoses() {}

    public static boolean owns(ArmPose pose) { return pose.name().startsWith("RS_"); }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float time, float aimX, float aimY,
                             ModelPart main, ModelPart off, float in) {
        float age = ClientArmPoseState.ageTicks(id), breath = Mth.sin(time * .22F) * .02F, swing = 0;
        var level = Minecraft.getInstance().level;
        if (RedshiftMotion.strides(pose) && level != null && level.getEntity(id) instanceof LivingEntity body) {
            RedshiftRunPose.Stride s = RedshiftRunPose.of(body, Mth.clamp(time - body.tickCount, 0, 1));
            if (s != null) {
                RedshiftRunPose.limbs(model, s, false);
                aimX -= s.tumble();
                swing = Mth.sin(s.phase()) * .2F * s.k();
            }
        }
        switch (pose) {
            case RS_FLYBY, RS_PALM -> {
                // The palm goes out into them and stays where it was as the body goes on past it.
                boolean palm = pose == ArmPose.RS_PALM;
                float out = move(age, -.8F, palm ? 1.6F : OUT, Ease.SNAP), by = move(age, 2, palm ? 6 : PAST, Ease.SMOOTH), rest = move(age, palm ? 6 : PAST, palm ? 11 : BACK, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(out, .7F, aimX), .6F), -in * (palm ? .3F + .9F * by : .7F + .7F * by) * out * (1 - rest), -in * .3F * rest);
                set(off, .75F + swing, 0, in * .35F);
            }
            case RS_ELBOW -> {
                // Folded over the chest, and thrown out behind the turn of the shoulders.
                float out = move(age, -.8F, OUT, Ease.SNAP), rest = move(age, PAST - 1, BACK, Ease.SMOOTH);
                set(main, Mth.lerp(rest, -1.45F, .6F), Mth.lerp(rest, in * Mth.lerp(out, 1.05F, -.55F), 0), -in * .3F * rest);
                set(off, Mth.lerp(out, -.9F, .8F) + swing * rest, in * -.4F * (1 - out), in * .4F * out);
            }
            case RS_LINE, RS_AWAY -> {
                float back = pose == ArmPose.RS_AWAY ? move(age, 4, 8, Ease.SNAP) : move(age, -.8F, 3, Ease.SNAP);
                // Level with the ground behind them: folded this far, any higher and they are up behind the back.
                set(main, Mth.lerp(back, -.3F, .86F) + .06F * Mth.sin(time * 1.9F) * back, 0, -in * .16F);
                set(off, Mth.lerp(back, -.3F, .86F) - .06F * Mth.sin(time * 1.9F) * back, 0, in * .16F);
            }
            case RS_SWING_RIGHT, RS_SWING_LEFT, RS_RING -> {
                // Straight out from the shoulder to what they are going round; the other out behind for the balance.
                boolean mine = pose != ArmPose.RS_SWING_LEFT;
                ModelPart hold = mine ? main : off, free = mine ? off : main;
                float side = mine ? -in : in, out = move(age, -.8F, OUT, Ease.SNAP);
                set(hold, Mth.lerp(out, .5F, -1.4F), side * 1.25F * out, 0);
                set(free, (pose == ArmPose.RS_RING ? .3F : .55F) + swing, 0, -side * (.35F + .55F * out));
            }
            case RS_SWEEP, RS_LOW -> {
                // The off hand flat on the ground under the shoulder, the main arm thrown out wide for the balance.
                boolean low = pose == ArmPose.RS_LOW;
                float down = move(age, -.8F, low ? 2 : DOWN, Ease.SNAP), rest = move(age, low ? 8 : ROUND, low ? 13 : ROUND + 7, Ease.SMOOTH);
                set(off, -.98F * down * (1 - rest), 0, in * .12F);
                set(main, .4F * down * (1 - rest), 0, -in * (.2F + 1.15F * down * (1 - rest)));
            }
            case RS_UNDER -> {
                // Boots first, one hand skimming the ground behind and the other up, brushing what goes over.
                float slide = move(age, -.8F, OUT, Ease.SNAP) * (1 - move(age, PAST - 1, BACK, Ease.SNAP));
                set(main, Mth.lerp(slide, .6F, -2.05F), 0, -in * .12F);
                set(off, Mth.lerp(slide, .6F, 1), 0, in * (.3F + .35F * slide));
                legs(model, in, -1.2F * slide, -.72F * slide - .1F, .1F * slide);
            }
            case RS_OVER -> {
                float tuck = move(age, 0, 2, Ease.SNAP) * (1 - move(age, 6, 9, Ease.SNAP));
                set(main, Mth.lerp(tuck, .4F, -2.7F), -in * .15F * tuck, 0);
                set(off, Mth.lerp(tuck, .5F, -.6F), -in * .3F * tuck, in * .35F * (1 - tuck));
                legs(model, in, -1.35F * tuck + .35F * (1 - tuck), -1.1F * tuck - .3F * (1 - tuck), 0);
            }
            case RS_FLING_RIGHT, RS_FLING_LEFT -> {
                // Both hands on it at arm's length; then nothing is in them.
                float grip = move(age, -.8F, 3, Ease.SNAP), go = move(age, 12, 14, Ease.SNAP), rest = move(age, 16, 22, Ease.SMOOTH);
                float x = Mth.lerp(rest, Mth.lerp(go, -1.5F * grip, -1.75F), -.2F), y = .3F * grip * (1 - go) - .35F * go * (1 - rest);
                set(main, x, in * y, 0);
                set(off, x + .05F, -in * y, 0);
            }
            case RS_BRACE -> {
                // Fingertips down on the marks.
                float down = move(age, 0, 4, Ease.SNAP);
                set(main, -.95F * down, 0, -in * .16F * down);
                set(off, -.95F * down, 0, in * .16F * down);
            }
            case RS_STOP -> {
                // Nothing moves but the hands opening.
                float still = move(age, -.8F, STOPPED, Ease.SNAP), rest = move(age, 3, 9, Ease.SMOOTH);
                set(main, Mth.lerp(still, 1.1F, -.18F) + .08F * rest, 0, -in * (.2F + .24F * still * (1 - .6F * rest)));
                set(off, Mth.lerp(still, 1.1F, -.18F) + .08F * rest, 0, in * (.2F + .24F * still * (1 - .6F * rest)));
            }
            case RS_LEAN -> {
                float set = move(age, 0, 4, Ease.SNAP);
                set(main, .8F * set, 0, -in * .3F * set);
                set(off, -1.15F * set, -in * .25F * set, 0);
            }
            case RS_HANG -> {
                float sway = Mth.sin(time * .11F);
                set(main, -.35F + .1F * sway, 0, -in * (.95F + .08F * sway));
                set(off, .15F - .1F * sway, 0, in * (.8F - .08F * sway));
                legs(model, in, -.38F + .06F * sway, .22F - .06F * sway, .08F);
            }
            case RS_MEET -> {
                // Open wide; closed on the light as it goes in.
                float open = move(age, -.5F, 3, Ease.SNAP), shut = move(age, 8, 10, Ease.SNAP), rest = move(age, 13, 19, Ease.SMOOTH);
                set(main, -1.25F * open * (1 - rest), -in * Mth.lerp(shut, 1.15F, -.5F) * open * (1 - rest), 0);
                set(off, -1.15F * open * (1 - rest), in * Mth.lerp(shut, 1.15F, -.5F) * open * (1 - rest), 0);
            }
            case RS_HOLD -> {
                // Reached back along the road, the palm up to it.
                float back = move(age, -.5F, 3, Ease.SNAP), rest = move(age, 10, 16, Ease.SMOOTH), strain = Mth.sin(time * 2.4F) * .02F * back * (1 - rest);
                set(main, -1.5F * back * (1 - rest) + strain, -in * 1.45F * back * (1 - rest), 0);
                set(off, .25F, 0, in * .45F * back * (1 - .6F * rest));
            }
            case RS_RESUME -> {
                float go = move(age, -.5F, 4, Ease.DRIVE), rest = move(age, 7, 13, Ease.SMOOTH);
                set(main, -1.5F + 1.35F * rest, -in * Mth.lerp(go, 1.45F, -.35F) * (1 - rest), 0);
                set(off, Mth.lerp(go, -.2F, .7F) * (1 - rest), 0, in * .35F);
            }
            case RS_WAKE -> {
                // Trailed behind, fingers open to whatever will take hold of them.
                float back = move(age, -.5F, 3, Ease.SNAP), rest = move(age, 8, 13, Ease.SMOOTH);
                set(main, Mth.lerp(rest, 1.02F * back, .7F), 0, -in * (.2F + .35F * back * (1 - rest)));
                set(off, Mth.lerp(back, .6F, -.9F * (1 - rest)) + swing, 0, in * .2F);
            }
            case RS_OPEN -> {
                float lay = move(age, 0, 5, Ease.DRIVE), rest = move(age, 10, 17, Ease.SMOOTH);
                set(main, Mth.lerp(lay, -1.5F, .35F) * (1 - rest), in * .7F * (1 - lay), -in * .95F * lay * (1 - .8F * rest));
                set(off, Mth.lerp(lay, -1.35F, .35F) * (1 - rest), -in * .7F * (1 - lay), in * .95F * lay * (1 - .8F * rest));
            }
            case RS_CURL -> {
                // The road drawn round overhead like a rope.
                float up = move(age, -.5F, 3, Ease.SNAP), rest = move(age, 10, 17, Ease.SMOOTH);
                set(main, Mth.lerp(rest, -2.7F * up, -.2F), 0, -in * .3F * up * (1 - rest));
                set(off, -.3F, 0, in * (.3F + .5F * up * (1 - rest)));
            }
            case RS_LUNGE -> {
                float pull = move(age, 1, 4, Ease.DRIVE), rest = move(age, 7, 13, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(pull, aimX, 1.15F), .6F), in * .25F * (1 - pull), -in * .3F * pull);
                set(off, Mth.lerp(rest, Mth.lerp(pull, aimX + .05F, .75F), .6F), -in * .25F * (1 - pull), in * .35F * pull);
            }
            case RS_PUSH -> {
                float press = move(age, 0, 6, Ease.SMOOTH), shake = Mth.sin(time * 2.6F) * .03F * press;
                set(main, Mth.lerp(press, aimX + .7F, aimX) + shake, aimY + in * .14F, 0);
                set(off, Mth.lerp(press, aimX + .7F, aimX) - shake, aimY - in * .14F, 0);
            }
            case RS_LET_GO, RS_THROW -> {
                boolean run = pose == ArmPose.RS_THROW;
                float go = move(age, -.8F, run ? 2.5F : 1.2F, Ease.DRIVE), rest = move(age, 6, 12, Ease.SMOOTH);
                float x = Mth.lerp(rest, Mth.lerp(go, aimX + .75F, aimX - .1F), run ? .6F : -.15F), y = .14F - .34F * go;
                set(main, x, (aimY + in * y) * (1 - rest), -in * .2F * rest);
                set(off, x, (aimY - in * y) * (1 - rest), in * .2F * rest);
            }
            case RS_CARRY -> {
                float shake = Mth.sin(time * 2.1F) * .025F;
                set(main, aimX + .08F + shake, aimY - in * .1F, 0);
                set(off, aimX + .08F - shake, aimY + in * .1F, 0);
            }
            case RS_CRADLE -> {
                // Both arms go in low under somebody and come up level with them on top: apart, for the back and the knees.
                float up = move(age, 2, 10, Ease.SMOOTH), give = Mth.sin(time * .57F) * .02F;
                set(main, Mth.lerp(up, -.72F, -1.12F) + give, -in * .1F, 0);
                set(off, Mth.lerp(up, -.66F, -1.0F) + give, in * .1F, 0);
            }
            case RS_SLAM -> {
                // Both hands over the head with it; both on the ground.
                float up = move(age, 0, 5, Ease.SNAP), down = move(age, RedshiftGeometry.SLAM_WARNS - 1.5F, RedshiftGeometry.SLAM_WARNS + .5F, Ease.SNAP), rest = move(age, RedshiftGeometry.SLAM_WARNS + 10, RedshiftGeometry.SLAM_WARNS + 18, Ease.SMOOTH);
                float x = Mth.lerp(rest, Mth.lerp(down, -2.95F * up, -.95F), -.1F);
                set(main, x, in * .12F * up * (1 - down), -in * .2F * down);
                set(off, x, -in * .12F * up * (1 - down), in * .2F * down);
                if (down < 1) legs(model, in, -.75F * up * (1 - down), .5F * up * (1 - down), 0);
            }
            case RS_STAND -> {
                float place = move(age, -.5F, 4, Ease.DRIVE), rest = move(age, 8, 15, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(place, -.6F, aimX), -.1F), aimY * place * (1 - rest), -in * .12F * rest);
                set(off, -.2F, 0, in * .3F);
            }
            case RS_SHOULDER -> {
                // The main arm wrapped across the ribs behind its own shoulder.
                float in2 = move(age, -.8F, 1.6F, Ease.SNAP) * (1 - move(age, 7, 13, Ease.SMOOTH));
                set(main, -.85F * in2, in * .95F * in2, -in * .2F * (1 - in2));
                set(off, .9F * in2 + swing, 0, in * .35F);
            }
            case RS_LATE -> {
                // Hands up and open: they weren't there.
                float up = move(age, -.8F, 2, Ease.SNAP), rest = move(age, 6, 11, Ease.SMOOTH);
                set(main, -.95F * up * (1 - rest), -in * .35F * up, -in * .15F * rest);
                set(off, -1.2F * up * (1 - rest), in * .5F * up, in * .15F * rest);
            }
            case RS_COUNTER -> {
                float by = move(age, 0, 4, Ease.DRIVE), rest = move(age, 7, 12, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(by, aimX, -1.2F), .4F), -in * Mth.lerp(by, .1F, 1.7F) * (1 - rest), -in * .25F * rest);
                set(off, .75F + swing, 0, in * .35F);
            }
            case RS_DOPPLER -> {
                float up = move(age, -.5F, 3, Ease.SNAP) * (1 - move(age, 10, 15, Ease.SMOOTH));
                set(main, -2.25F * up, in * .62F * up, 0);
                set(off, -.15F, 0, in * (.15F + .35F * up));
            }
            case RS_VANISH -> {
                float shut = move(age, -.5F, 3, Ease.SNAP);
                set(main, -1.2F * shut, in * .85F * shut, 0);
                set(off, -1.05F * shut, -in * .85F * shut, 0);
            }
            case RS_CARRYING -> {
                // One hand back for them, the other driving.
                float take = move(age, -.5F, 3, Ease.SNAP);
                set(off, 1.05F * take, 0, in * .5F * take);
                set(main, -.55F - swing * 2, 0, -in * .15F);
            }
            case RS_TAKE -> {
                float shut = move(age, 3, 6, Ease.SNAP), rest = move(age, 9, 13, Ease.SMOOTH);
                set(main, Mth.lerp(shut, aimX, -1.15F) * (1 - rest), Mth.lerp(shut, aimY, in * .75F) * (1 - rest), 0);
                set(off, .35F * (1 - rest), 0, in * (.2F + .3F * (1 - rest)));
            }
            case RS_ESCAPE -> {
                float up = move(age, LAPS - 1.5F, LAPS + 1, Ease.SNAP), rest = move(age, LAPS + 10, LAPS + 18, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(up, -1.4F, -3.05F), -.4F), -in * 1.2F * (1 - up), -in * .4F * rest);
                set(off, Mth.lerp(rest, Mth.lerp(up, .6F, .25F), -.4F), 0, in * Mth.lerp(up, .8F, .1F + .4F * rest));
                if (age < LAPS) legs(model, in, -.9F * Mth.sin(age * 1.5F), .9F * Mth.sin(age * 1.5F), .05F);
                else legs(model, in, .08F - .3F * rest, .14F + .2F * rest, .02F);
            }
            case RS_PAST_RED -> {
                float open = move(age, -.5F, 3, Ease.SNAP), back = move(age, 4, 10, Ease.DRIVE);
                set(main, Mth.lerp(back, -.7F * open, .86F), 0, -in * Mth.lerp(back, 1.35F * open, .14F));
                set(off, Mth.lerp(back, -.7F * open, .86F), 0, in * Mth.lerp(back, 1.35F * open, .14F));
            }
            case RS_EXPOSE -> {
                float frame = move(age, 0, 4, Ease.SMOOTH), snap = move(age, 5.5F, 8, Ease.SNAP);
                set(main, aimX * frame - .1F, in * Mth.lerp(snap, .3F, -.7F) * frame, 0);
                set(off, aimX * frame + .12F, -in * Mth.lerp(snap, .3F, -.7F) * frame, 0);
            }
            case RS_CLAP -> {
                float wide = move(age, -.5F, 2.5F, Ease.SNAP), clap = move(age, 3, 5, Ease.SNAP), rest = move(age, 11, 19, Ease.SMOOTH);
                set(main, -1.5F * wide * (1 - rest), -in * Mth.lerp(clap, 1.2F * wide, -.46F) * (1 - rest), 0);
                set(off, -1.5F * wide * (1 - rest), in * Mth.lerp(clap, 1.2F * wide, -.46F) * (1 - rest), 0);
            }
            case RS_WAVE_ON -> {
                // Up from behind, over the shoulder, and forward: twice.
                float a = age < 13 ? age : age - 10, back = move(a, -.5F, 4, Ease.SMOOTH), over = move(a, 4, 8, Ease.DRIVE), rest = move(age, 20, 26, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(over, -2.75F * back, -1.25F), -.2F), 0, -in * .35F * back * (1 - over));
                set(off, .3F, 0, in * .3F);
            }
            case RS_AWAKEN -> {
                // Each hand held up to be looked at, shaking faster than it can be seen; then thrown back, already running.
                float look = move(age, 0, 9, Ease.SMOOTH), down = move(age, 16, AWAKENED - 2, Ease.SMOOTH), gone = move(age, AWAKENED - 1.5F, AWAKENED + 1, Ease.SNAP), rest = move(age, AWAKENED + 5, AWAKENED + 14, Ease.SMOOTH);
                float shake = age < AWAKENED ? Mth.sin(time * 3.1F) * .05F * Beats.between(age, 4, AWAKENED) : 0;
                float x = Mth.lerp(rest, Mth.lerp(gone, Mth.lerp(down, -1.2F * look, -.8F), .95F), 0);
                set(main, x + shake, in * .3F * look * (1 - down), -in * Mth.lerp(rest, Mth.lerp(gone, .12F * down, .55F), .06F));
                set(off, x - shake - .1F * look * (1 - down), -in * .3F * look * (1 - down), in * Mth.lerp(rest, Mth.lerp(gone, .12F * down, .55F), .06F));
            }
            case RS_LOOK_UP -> {
                // The arm nearest it over the brow, and the other hand out behind for whatever is there.
                float up = move(age, -.8F, 2.5F, Ease.SNAP), ease = move(age, 5, 14, Ease.SMOOTH);
                set(main, (-2.3F + .22F * ease) * up + breath, in * .5F * up, -in * .1F * up);
                set(off, .3F * up, 0, in * (.2F + .5F * up - .16F * ease));
            }
            case RS_NO -> {
                float out = move(age, 1, 3.5F, Ease.SNAP), shake = Mth.sin(time * 2.4F) * .025F * out;
                set(main, Mth.lerp(out, .8F, -1.62F) + shake, in * Mth.lerp(out, .2F, -.08F), 0);
                set(off, Mth.lerp(out, -.3F, .95F), 0, in * (.2F + .5F * out));
            }
            default -> { }
        }
        if (pose == ArmPose.RS_STOP || pose == ArmPose.RS_HANG) main.xRot += breath;
    }

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        // A runner's hands come up with the stride.
        double bob = RedshiftMotion.strides(pose) ? Math.sin(time * .9 + (main ? 0 : Math.PI)) * .014 : Math.sin(time * .22) * .005;
        hand(pose, main, time, age).by(0, bob, 0).apply(stack, side);
    }

    private static FirstHand hand(ArmPose pose, boolean main, float time, float age) {
        return switch (pose) {
            case RS_FLYBY, RS_PALM -> main ? FirstHand.HIP.to(FirstHand.OPEN.by(.02, .02, -.08), move(age, -.8F, OUT, Ease.SNAP)).to(FirstHand.WIDE.by(.1, -.05, .1), move(age, 3, PAST, Ease.SMOOTH)) : FirstHand.GONE;
            case RS_ELBOW -> main ? FirstHand.CHEST.by(-.06, .12, 0).to(FirstHand.WIDE.by(.12, 0, .1), move(age, -.8F, OUT + 1, Ease.SNAP)) : FirstHand.GONE;
            case RS_LINE, RS_AWAY, RS_UNDER, RS_OVER -> FirstHand.LOW.to(FirstHand.GONE, move(age, -.8F, 3, Ease.SMOOTH));
            case RS_SWING_RIGHT, RS_RING -> main ? FirstHand.HIP.to(FirstHand.WIDE.by(-.12, .14, -.04), move(age, -.8F, OUT, Ease.SNAP)) : FirstHand.GONE;
            case RS_SWING_LEFT -> main ? FirstHand.GONE : FirstHand.HIP.to(FirstHand.WIDE.by(-.12, .14, -.04), move(age, -.8F, OUT, Ease.SNAP));
            case RS_SWEEP, RS_LOW -> main ? FirstHand.GONE : FirstHand.LOW.to(FirstHand.AHEAD.by(.06, -.2, .04).turned(34, 0), move(age, -.8F, DOWN, Ease.SNAP)).to(FirstHand.GONE, move(age, ROUND, ROUND + 5, Ease.SMOOTH));
            case RS_FLING_RIGHT, RS_FLING_LEFT -> FirstHand.HIP.to(FirstHand.AHEAD.by(-.04, 0, 0), move(age, -.8F, 3, Ease.SNAP)).to(FirstHand.WIDE.by(-.22, .12, -.1), move(age, 12, 14, Ease.SNAP)).to(FirstHand.GONE, move(age, 16, 21, Ease.SMOOTH));
            case RS_BRACE -> FirstHand.LOW.to(FirstHand.AHEAD.by(.1, -.24, .06).turned(38, 0), move(age, 0, 4, Ease.SNAP));
            case RS_STOP -> FirstHand.HIP.to(FirstHand.WIDE.by(-.12, .1, .02), move(age, -.8F, STOPPED, Ease.SNAP)).to(FirstHand.GONE, move(age, 5, 11, Ease.SMOOTH));
            case RS_LEAN -> main ? FirstHand.GONE : FirstHand.LOW.to(FirstHand.OPEN, move(age, 0, 4, Ease.SNAP));
            case RS_HANG -> FirstHand.WIDE.by(-.06, .06 + .02 * Math.sin(time * .11), 0);
            case RS_MEET -> FirstHand.LOW.to(FirstHand.WIDE.by(-.1, .18, 0), move(age, -.5F, 3, Ease.SNAP)).to(FirstHand.CHEST.by(-.06, .08, -.06), move(age, 8, 10, Ease.SNAP));
            case RS_HOLD -> main ? FirstHand.OPEN.to(FirstHand.WIDE.by(.02, .16, .1).turned(-20, -20), move(age, -.5F, 3, Ease.SNAP)).to(FirstHand.GONE, move(age, 10, 16, Ease.SMOOTH)) : FirstHand.LOW;
            case RS_RESUME -> main ? FirstHand.WIDE.by(.02, .16, .1).to(FirstHand.OPEN.by(-.2, 0, -.06).turned(0, 24), move(age, -.5F, 4, Ease.DRIVE)).to(FirstHand.GONE, move(age, 7, 13, Ease.SMOOTH)) : FirstHand.GONE;
            case RS_WAKE -> main ? FirstHand.HIP.to(FirstHand.GONE, move(age, -.5F, 2.5F, Ease.SNAP)) : FirstHand.LOW.to(FirstHand.AHEAD.by(.04, -.08, .06), move(age, -.5F, 3, Ease.SNAP)).to(FirstHand.GONE, move(age, 8, 13, Ease.SMOOTH));
            case RS_OPEN -> FirstHand.CHEST.to(FirstHand.WIDE.by(0, -.04, 0), move(age, 0, 5, Ease.DRIVE)).to(FirstHand.GONE, move(age, 9, 16, Ease.SMOOTH));
            case RS_CURL -> main ? FirstHand.LOW.to(FirstHand.RAISED.by(.12 * Math.cos(age * .9), .06, 0), move(age, -.5F, 3, Ease.SNAP)).to(FirstHand.GONE, move(age, 10, 16, Ease.SMOOTH)) : FirstHand.GONE;
            case RS_LUNGE -> FirstHand.AHEAD.by(-.02, 0, -.06).to(FirstHand.GONE, move(age, 1, 4, Ease.DRIVE));
            case RS_PUSH -> FirstHand.AHEAD.by(0, -.02, .22).to(FirstHand.AHEAD.by(-.02 + .004 * Math.sin(time * 2.6), 0, .02).turned(14, 0), move(age, 0, 6, Ease.SMOOTH));
            case RS_CARRY -> FirstHand.AHEAD.by(-.02 + .004 * Math.sin(time * 2.1), -.02, .02).turned(14, 0);
            case RS_CRADLE -> FirstHand.LOW.to(FirstHand.AHEAD.by(.06, -.16, .02).turned(30, 0), move(age, 0, 6, Ease.SMOOTH));
            case RS_LET_GO, RS_THROW -> FirstHand.AHEAD.by(0, -.02, .2).turned(14, 0).to(FirstHand.AHEAD.by(-.04, .03, -.12).turned(8, 0), move(age, -.8F, 2, Ease.DRIVE)).to(FirstHand.GONE, move(age, 6, 12, Ease.SMOOTH));
            case RS_SLAM -> FirstHand.LOW.to(FirstHand.GONE, move(age, 0, 4, Ease.SNAP)).to(FirstHand.AHEAD.by(.04, -.16, -.04).turned(30, 0), move(age, RedshiftGeometry.SLAM_WARNS - 1.5F, RedshiftGeometry.SLAM_WARNS + .5F, Ease.SNAP))
                    .to(FirstHand.GONE, move(age, RedshiftGeometry.SLAM_WARNS + 9, RedshiftGeometry.SLAM_WARNS + 16, Ease.SMOOTH));
            case RS_STAND -> main ? FirstHand.HIP.to(FirstHand.OPEN.by(-.1, .02, -.06), move(age, -.5F, 4, Ease.DRIVE)).to(FirstHand.GONE, move(age, 8, 14, Ease.SMOOTH)) : FirstHand.GONE;
            case RS_SHOULDER -> main ? FirstHand.HIP.to(FirstHand.CHEST.by(-.04, .14, -.08).turned(0, 14), move(age, -.8F, 1.6F, Ease.SNAP)).to(FirstHand.GONE, move(age, 7, 12, Ease.SMOOTH)) : FirstHand.GONE;
            case RS_LATE -> FirstHand.HIP.to(FirstHand.OPEN.by(.06, .02, .06), move(age, -.8F, 2, Ease.SNAP)).to(FirstHand.GONE, move(age, 6, 11, Ease.SMOOTH));
            case RS_COUNTER -> main ? FirstHand.AHEAD.to(FirstHand.WIDE.by(.1, .08, .14), move(age, 0, 4, Ease.DRIVE)) : FirstHand.GONE;
            case RS_DOPPLER -> main ? FirstHand.LOW.to(FirstHand.RAISED.by(-.04, .06, .06), move(age, -.5F, 3, Ease.SNAP)).to(FirstHand.GONE, move(age, 10, 15, Ease.SMOOTH)) : FirstHand.GONE;
            case RS_VANISH -> FirstHand.OPEN.to(FirstHand.CHEST, move(age, -.5F, 3, Ease.SNAP)).to(FirstHand.GONE, move(age, 5, 9, Ease.SMOOTH));
            case RS_CARRYING -> main ? FirstHand.AHEAD.by(.04, -.1, .08 + .05 * Math.sin(time * .9)) : FirstHand.LOW.to(FirstHand.GONE, move(age, -.5F, 3, Ease.SNAP));
            case RS_TAKE -> main ? FirstHand.HIP.to(FirstHand.OPEN.by(-.1, .04, -.1), move(age, -.8F, 1.5F, Ease.SNAP)).to(FirstHand.CHEST.by(-.04, .1, 0), move(age, 3, 6, Ease.SNAP)).to(FirstHand.GONE, move(age, 9, 13, Ease.SMOOTH)) : FirstHand.GONE;
            case RS_ESCAPE -> main ? FirstHand.WIDE.by(-.12, .14, -.04).to(FirstHand.UP.by(-.3, .1, 0), move(age, LAPS - 1.5F, LAPS + 1, Ease.SNAP)).to(FirstHand.GONE, move(age, LAPS + 9, LAPS + 14, Ease.SMOOTH)) : FirstHand.GONE;
            case RS_PAST_RED -> FirstHand.HIP.to(FirstHand.WIDE.by(-.04, .16, 0), move(age, -.5F, 3, Ease.SNAP)).to(FirstHand.GONE, move(age, 4, 9, Ease.DRIVE));
            case RS_EXPOSE -> FirstHand.LOW.to(FirstHand.OPEN.by(-.1, .1, 0), move(age, 0, 4, Ease.SMOOTH)).to(FirstHand.WIDE, move(age, 5.5F, 8, Ease.SNAP)).to(FirstHand.GONE, move(age, 9, 13, Ease.SMOOTH));
            case RS_CLAP -> FirstHand.LOW.to(FirstHand.WIDE.by(0, .1, 0), move(age, -.5F, 2.5F, Ease.SNAP)).to(FirstHand.AHEAD.by(-.24, .02, .02), move(age, 3, 5, Ease.SNAP)).to(FirstHand.GONE, move(age, 11, 18, Ease.SMOOTH));
            case RS_WAVE_ON -> {
                float a = age < 13 ? age : age - 10;
                yield main ? FirstHand.LOW.to(FirstHand.UP.by(-.1, 0, .1), move(a, -.5F, 4, Ease.SMOOTH)).to(FirstHand.OPEN.by(.02, .04, -.08), move(a, 4, 8, Ease.DRIVE)).to(FirstHand.GONE, move(age, 20, 25, Ease.SMOOTH)) : FirstHand.GONE;
            }
            case RS_AWAKEN -> FirstHand.GONE.to(FirstHand.OPEN.by(-.12, -.06 + .014 * Math.sin(time * 3.1) * Beats.between(age, 4, AWAKENED), .02).turned(12, 20), move(age, 0, 9, Ease.SMOOTH))
                    .to(FirstHand.WIDE, move(age, AWAKENED - 1.5F, AWAKENED + 1, Ease.SNAP)).to(FirstHand.GONE, move(age, AWAKENED + 5, AWAKENED + 12, Ease.SMOOTH));
            case RS_LOOK_UP -> main ? FirstHand.LOW.to(FirstHand.UP.by(-.16, -.02, .04), move(age, -.8F, 2.5F, Ease.SNAP)) : FirstHand.GONE;
            case RS_NO -> main ? FirstHand.HIP.to(FirstHand.AHEAD.by(-.02 + .005 * Math.sin(time * 2.4), .02, -.1), move(age, 1, 3.5F, Ease.SNAP)) : FirstHand.GONE;
            default -> FirstHand.LOW;
        };
    }

    private static float move(float age, float from, float to, Ease ease) { return Beats.move(age, from, to, ease); }
    private static void set(ModelPart arm, float x, float y, float z) { arm.xRot = x; arm.yRot = y; arm.zRot = z; }
    /** The main side's leg, the off side's, and how far apart they are held. */
    private static void legs(PlayerModel<?> m, float in, float main, float off, float open) {
        boolean right = in < 0;
        m.rightLeg.xRot = right ? main : off; m.leftLeg.xRot = right ? off : main;
        m.rightLeg.yRot = m.leftLeg.yRot = 0;
        m.rightLeg.zRot = open; m.leftLeg.zRot = -open;
    }
}

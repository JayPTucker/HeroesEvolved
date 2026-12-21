package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.sunborn.SunbornGeometry;
import com.jayptucker.heroesevolved.sunborn.SunbornMotion;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Sunborn's arms on {@link SunbornMotion}'s beats: a gunslinger's hands, in third person ({@link #third}) and first
 * ({@link #first}), in {@link AuroraPoses}' conventions. The crescent kick throws the shared arms and legs; only its body
 * is Sunborn's.
 */
public final class SunbornPoses {
    private SunbornPoses() {}

    public static boolean owns(ArmPose pose) {
        return switch (pose) {
            case SUN_DRAW, SUN_DRAW_OFF, SUN_GATHER, SUN_AIM, SUN_BLAST, SUN_BLAST_HOLD, SUN_FAN, SUN_HOLSTER, SUN_BEAM, SUN_SWEEP, SUN_SLASH,
                    SUN_FLASH, SUN_FLASH_HOLD, SUN_COVER, SUN_THROW, SUN_CALL, SUN_STEER, SUN_PRISM, SUN_PRISM_HOLD, SUN_SHIELD, SUN_GIVE,
                    SUN_STEP, SUN_HOVER, SUN_DRINK, SUN_ARRAY, SUN_ZENITH, SUN_AWAKEN -> true;
            default -> false;
        };
    }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float time, float aimX, float aimY,
                             ModelPart main, ModelPart off, float in) {
        float age = ClientArmPoseState.ageTicks(id);
        float breath = Mth.sin(time * .22F) * .02F;
        switch (pose) {
            case SUN_DRAW, SUN_DRAW_OFF -> {
                // Up from the hip to the line and no further; the shot kicks it up, and it comes back to rest on the aim.
                boolean mine = pose == ArmPose.SUN_DRAW;
                ModelPart gun = mine ? main : off, rest = mine ? off : main;
                float side = mine ? in : -in;
                float up = move(age, -.8F, SunbornMotion.DRAWN, Ease.SNAP), kick = Beats.jolt(age, SunbornMotion.DRAWN, 5);
                set(gun, Mth.lerp(up, -.1F, aimX) - .42F * kick * up, aimY, 0);
                set(rest, -.25F, side * -.2F, side * .3F);
            }
            case SUN_FAN -> {
                // The off hand strikes over the main, again and again.
                float up = move(age, -.8F, SunbornMotion.DRAWN, Ease.SNAP), chop = age < 9 ? Mth.abs(Mth.sin(age * 1.96F)) : 0;
                set(main, Mth.lerp(up, -.2F, aimX + .1F) - .1F * chop, aimY + in * .12F, 0);
                set(off, aimX + .15F - .45F * chop, aimY - in * .62F, 0);
            }
            case SUN_HOLSTER -> {
                // Both hands flicked down and out, shaking off the heat, then back to the hips.
                float shake = Mth.sin(age * 1.7F) * .22F * (1 - Beats.between(age, 8, 16)), out = move(age, 0, 4, Ease.SNAP) * (1 - move(age, 15, 21, Ease.SMOOTH));
                set(main, -.2F + shake, 0, -in * .5F * out);
                set(off, -.2F - shake, 0, in * .5F * out);
            }
            case SUN_AIM -> {
                // One arm on the line, the other hand under its wrist.
                float set = move(age, 0, 6, Ease.SMOOTH);
                set(main, Mth.lerp(set, -.6F, aimX) + breath * .4F, aimY, 0);
                set(off, Mth.lerp(set, -.6F, aimX + .16F), aimY - in * .55F, 0);
            }
            case SUN_GATHER -> {
                // The palm behind the lens, drawn back as it fills; the off hand open beside it.
                float draw = move(age, 0, SunbornGeometry.HEAVY_FULL, Ease.SMOOTH);
                set(main, aimX + .45F * draw + breath, aimY - in * .12F * draw, 0);
                set(off, aimX + .1F, aimY - in * (.5F - .15F * draw), 0);
            }
            case SUN_BLAST, SUN_BLAST_HOLD -> {
                boolean held = pose == ArmPose.SUN_BLAST_HOLD;
                float drive = move(age, -.8F, SunbornMotion.DRAWN, Ease.SNAP), kick = held ? 0 : Beats.jolt(age, SunbornMotion.DRAWN, 7);
                float shake = held ? Mth.sin(time * 2.7F) * .03F : 0;
                set(main, Mth.lerp(drive, aimX + .8F, aimX) - .4F * kick + shake, aimY + in * .1F, 0);
                set(off, Mth.lerp(drive, aimX + .8F, aimX + .04F) - .34F * kick - shake, aimY - in * .22F, 0);
            }
            case SUN_BEAM -> {
                // Locked straight; the off hand low behind for balance.
                float lock = move(age, -.8F, 2, Ease.SNAP);
                set(main, Mth.lerp(lock, -.4F, aimX) + breath * .5F, aimY, 0);
                set(off, .3F * lock, 0, in * .45F * lock);
            }
            case SUN_SWEEP, SUN_SLASH -> {
                boolean back = pose == ArmPose.SUN_SLASH;
                float across = move(age, SunbornMotion.WOUND - 1, SunbornMotion.ACROSS, Ease.DRIVE), rest = move(age, 8, 13, Ease.SMOOTH), way = back ? -1 : 1;
                set(main, -1.45F + .7F * rest, in * way * Mth.lerp(across, -.95F, .85F), 0);
                set(off, -.3F, 0, in * (.35F + .4F * across));
            }
            case SUN_FLASH, SUN_FLASH_HOLD -> {
                // Shut over the light with both forearms; thrown open, palms out.
                boolean held = pose == ArmPose.SUN_FLASH_HOLD;
                float shut = move(age, -.8F, SunbornMotion.SHUT, Ease.SNAP), open = held ? 0 : move(age, SunbornMotion.SHUT, SunbornMotion.OPENED, Ease.SNAP), rest = held ? 0 : move(age, 7, 12, Ease.SMOOTH);
                float shake = held ? Mth.sin(time * 3) * .035F : 0;
                set(main, Mth.lerp(open, -1.65F * shut, -1.35F) + .6F * rest + shake, in * Mth.lerp(open, .8F * shut, -.95F * (1 - .6F * rest)), 0);
                set(off, Mth.lerp(open, -1.45F * shut, -1.2F) + .6F * rest - shake, -in * Mth.lerp(open, .8F * shut, -.95F * (1 - .6F * rest)), 0);
            }
            case SUN_COVER -> {
                float flick = move(age, -.4F, 2, Ease.SNAP), rest = move(age, 6, 11, Ease.SMOOTH);
                set(main, Mth.lerp(flick, -1.9F, .95F) * (1 - rest), 0, -in * .45F * (1 - rest));
                set(off, -.9F * (1 - rest), -in * .3F, in * .1F);
            }
            case SUN_THROW -> {
                float whip = move(age, -.4F, 2, Ease.DRIVE), rest = move(age, 6, 12, Ease.SMOOTH);
                set(main, Mth.lerp(whip, -2.7F, aimX - .1F) + .5F * rest, aimY - in * .2F * (1 - whip), -in * .12F);
                set(off, Mth.lerp(whip, -1, .35F), 0, in * .3F);
            }
            case SUN_CALL -> {
                // A finger raised to the sun; then it is pointed at the ground, and the light follows it down.
                float up = move(age, 0, SunbornMotion.RAISED, Ease.SMOOTH), down = move(age, SunbornMotion.CALLED - 2, SunbornMotion.CALLED + 1, Ease.DRIVE);
                set(main, Mth.lerp(down, Mth.lerp(up, -.4F, -3), aimX), aimY * down, in * .12F * up * (1 - down));
                set(off, -.25F, 0, in * (.25F + .25F * up * (1 - down)));
            }
            case SUN_STEER -> {
                float draw = Mth.sin(age * Mth.TWO_PI / 40F);
                set(main, aimX + breath * 2, aimY + in * .12F * draw, 0);
                set(off, -.3F, 0, in * .35F);
            }
            case SUN_PRISM, SUN_PRISM_HOLD -> {
                // The glass set in the air with a flat palm, two fingers of the other hand turning its face.
                float place = pose == ArmPose.SUN_PRISM_HOLD ? 1 : move(age, -.5F, SunbornGeometry.PRISM_FORMS, Ease.SNAP);
                set(main, Mth.lerp(place, -.9F, aimX + .05F), aimY + in * .35F * (1 - place), 0);
                set(off, Mth.lerp(place, -.5F, aimX + .45F) + breath * 2, aimY - in * .6F, 0);
            }
            case SUN_SHIELD -> {
                float raise = move(age, -.5F, 4, Ease.SNAP);
                set(main, Mth.lerp(raise, -.6F, -1.5F) + breath, in * .75F * raise, 0);
                set(off, -.6F * raise, 0, in * .4F);
            }
            case SUN_GIVE -> {
                float give = move(age, 0, 5, Ease.SMOOTH), rest = move(age, 13, 20, Ease.SMOOTH);
                set(main, Mth.lerp(give, -.8F, aimX + .15F) + .6F * rest, aimY + in * .2F * (1 - give), 0);
                set(off, Mth.lerp(give, -.8F, aimX + .25F) + .6F * rest, aimY - in * .2F, 0);
            }
            case SUN_STEP -> {
                float rest = move(age, 1, 8, Ease.SMOOTH);
                set(main, Mth.lerp(rest, .6F, -.2F), 0, -in * (.5F - .3F * rest));
                set(off, Mth.lerp(rest, -1.2F, -.2F), -in * .2F * (1 - rest), in * .2F);
            }
            case SUN_HOVER -> {
                set(main, -.35F + breath * 2, 0, -in * .35F);
                set(off, -.12F - breath * 2, 0, in * .5F);
            }
            case SUN_DRINK -> {
                // Low and open, palms up, rising as it fills.
                float open = move(age, 0, 8, Ease.SMOOTH), fill = Beats.between(age, 8, SunbornGeometry.DRINK_MOST);
                set(main, -.5F * open - .35F * fill + breath, 0, -in * (.95F + .25F * fill) * open);
                set(off, -.5F * open - .35F * fill - breath, 0, in * (.95F + .25F * fill) * open);
            }
            case SUN_ARRAY -> {
                float open = move(age, 0, 12, Ease.SMOOTH), draw = Beats.between(age, 12, SunbornGeometry.BURST_CLOSES);
                set(main, -1.3F * open - .3F * draw + breath, -in * 1.1F * open, 0);
                set(off, -1.3F * open - .3F * draw - breath, in * 1.1F * open, 0);
            }
            case SUN_ZENITH, SUN_AWAKEN -> {
                // The two hands looked at, then flung wide and low, the chest to the sky.
                boolean wake = pose == ArmPose.SUN_AWAKEN;
                float at = wake ? SunbornMotion.AWAKENED : 3, look = move(age, 0, wake ? 10 : 3, Ease.SMOOTH), open = move(age, at, at + 2.5F, Ease.SNAP);
                float shake = wake && age < at ? Mth.sin(time * 2.6F) * .03F * age / at : 0;
                set(main, Mth.lerp(open, -1.15F * look, -.35F) + shake, in * .28F * look * (1 - open), -in * 1.25F * open);
                set(off, Mth.lerp(open, -1.05F * look, -.35F) - shake, -in * .28F * look * (1 - open), in * 1.25F * open);
            }
            default -> { }
        }
    }

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        hand(pose, main, time, age).by(0, Math.sin(time * .22) * .005, 0).apply(stack, side);
    }

    private static FirstHand hand(ArmPose pose, boolean main, float time, float age) {
        return switch (pose) {
            case SUN_DRAW, SUN_DRAW_OFF -> main == (pose == ArmPose.SUN_DRAW)
                    ? FirstHand.HIP.to(FirstHand.AHEAD, move(age, -.8F, SunbornMotion.DRAWN, Ease.SNAP)).to(FirstHand.KICKED, Beats.jolt(age, SunbornMotion.DRAWN, 5))
                    : FirstHand.LOW;
            case SUN_FAN -> {
                float chop = age < 9 ? Mth.abs(Mth.sin(age * 1.96F)) : 0;
                yield main ? FirstHand.AHEAD.by(-.02, .02 * chop, 0).turned(5 * chop, 0) : FirstHand.AHEAD.by(-.1, -.02 + .1 * chop, .06).turned(-16 * chop, 22);
            }
            case SUN_HOLSTER -> FirstHand.HIP.by(.04, -.08 + .05 * Math.sin(age * 1.7) * (1 - Beats.between(age, 8, 16)), .02).turned(30 * (1 - Beats.between(age, 8, 18)), 0);
            case SUN_AIM -> main ? FirstHand.HIP.to(FirstHand.AHEAD.by(-.06, .03, .02), move(age, 0, 6, Ease.SMOOTH)) : FirstHand.AHEAD.by(-.1, -.1, .1).turned(10, 24);
            case SUN_GATHER -> main ? FirstHand.AHEAD.by(.02, -.02, .2 * Beats.between(age, 0, SunbornGeometry.HEAVY_FULL)) : FirstHand.AHEAD.by(.04, -.1, .06).turned(6, 14);
            case SUN_BLAST -> FirstHand.AHEAD.by(-.03, 0, .22).to(FirstHand.AHEAD.by(-.03, 0, -.06), move(age, -.8F, SunbornMotion.DRAWN, Ease.SNAP)).to(FirstHand.KICKED, Beats.jolt(age, SunbornMotion.DRAWN, 7));
            case SUN_BLAST_HOLD -> FirstHand.AHEAD.by(-.03 + .004 * Math.sin(time * 2.7), 0, 0);
            case SUN_BEAM -> main ? FirstHand.HIP.to(FirstHand.AHEAD, move(age, -.8F, 2, Ease.SNAP)) : FirstHand.GONE;
            case SUN_SWEEP, SUN_SLASH -> {
                float across = move(age, 0, SunbornMotion.ACROSS, Ease.DRIVE), way = pose == ArmPose.SUN_SLASH ? 1 - across : across;
                yield main ? FirstHand.AHEAD.by(.14 - .24 * way, 0, 0).turned(0, -26 + 50 * way) : FirstHand.GONE;
            }
            case SUN_FLASH -> FirstHand.OPEN.by(-.16, -.02, .1).turned(0, 34).to(FirstHand.WIDE, move(age, SunbornMotion.SHUT, SunbornMotion.OPENED + 1, Ease.SNAP));
            case SUN_FLASH_HOLD -> FirstHand.OPEN.by(-.14, -.06 + .006 * Math.sin(time * 3), .08).turned(0, 32);
            case SUN_COVER -> main ? FirstHand.HIP.to(FirstHand.GONE, move(age, -.4F, 2, Ease.SNAP)) : FirstHand.LOW;
            case SUN_THROW -> main ? FirstHand.UP.to(FirstHand.AHEAD.by(.03, 0, -.06), move(age, -.4F, 2, Ease.DRIVE)) : FirstHand.LOW;
            case SUN_CALL -> main ? FirstHand.LOW.to(FirstHand.RAISED, move(age, 0, SunbornMotion.RAISED, Ease.SMOOTH))
                    .to(FirstHand.AHEAD.by(0, -.02, -.04), move(age, SunbornMotion.CALLED - 2, SunbornMotion.CALLED + 1, Ease.DRIVE)) : FirstHand.GONE;
            case SUN_STEER -> main ? FirstHand.AHEAD.turned(0, 5 * Mth.sin(age * Mth.TWO_PI / 40F)) : FirstHand.GONE;
            case SUN_PRISM, SUN_PRISM_HOLD -> {
                float place = pose == ArmPose.SUN_PRISM_HOLD ? 1 : move(age, -.5F, SunbornGeometry.PRISM_FORMS, Ease.SNAP);
                yield main ? FirstHand.CHEST.to(FirstHand.AHEAD.by(.06, 0, 0), place) : FirstHand.LOW.to(FirstHand.AHEAD.by(.02, -.12, .08).turned(8, 16), place);
            }
            case SUN_SHIELD -> main ? FirstHand.LOW.to(FirstHand.CHEST.by(.06, .1, -.1).turned(0, 16), move(age, -.5F, 4, Ease.SNAP)) : FirstHand.LOW;
            case SUN_GIVE -> FirstHand.CHEST.to(FirstHand.OPEN.by(-.1, -.06, -.04).turned(16, 14), move(age, 0, 5, Ease.SMOOTH));
            case SUN_DRINK -> FirstHand.LOW.to(FirstHand.OPEN.by(.14, -.16, 0).turned(24, -14), move(age, 0, 8, Ease.SMOOTH));
            case SUN_ARRAY -> FirstHand.CHEST.to(FirstHand.OPEN.by(.12, .02, 0).turned(0, -12), move(age, 0, 12, Ease.SMOOTH));
            case SUN_ZENITH -> FirstHand.CHEST.to(FirstHand.WIDE, move(age, 3, 6, Ease.SNAP));
            case SUN_AWAKEN -> FirstHand.GONE.to(FirstHand.OPEN.by(-.1, -.1, .04).turned(14, 20), move(age, 0, 10, Ease.SMOOTH))
                    .to(FirstHand.WIDE, move(age, SunbornMotion.AWAKENED, SunbornMotion.AWAKENED + 3, Ease.SNAP));
            default -> FirstHand.LOW;
        };
    }

    private static float move(float age, float from, float to, Ease ease) { return Beats.move(age, from, to, ease); }

    private static void set(ModelPart arm, float x, float y, float z) {
        arm.xRot = x;
        arm.yRot = y;
        arm.zRot = z;
    }
}

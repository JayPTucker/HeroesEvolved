package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.reborn.RebornMotion;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

import static com.jayptucker.heroesevolved.reborn.RebornMotion.*;

/** The arms of Volume Two, Chapter One's own gestures on {@link RebornMotion}'s beats, in {@link AuroraPoses}' conventions. */
public final class RebornPoses {
    private RebornPoses() {}

    public static boolean owns(ArmPose pose) { return pose.name().startsWith("RB_"); }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float time, float aimX, float aimY, ModelPart main, ModelPart off, float in) {
        float age = ClientArmPoseState.ageTicks(id), breath = Mth.sin(time * .22F) * .02F;
        RedshiftRunPose.under(model, pose, id, time);
        if (!pose.name().startsWith("RB_TOUCH")) { door(model, pose, age, time, breath, main, off, in); return; }
        boolean both = pose == ArmPose.RB_TOUCH_BOTH, other = pose == ArmPose.RB_TOUCH_OFF;
        ModelPart reaches = other ? off : main, free = other ? main : off;
        float side = other ? -in : in;
        reach(reaches, age, time, side, both);
        if (both) { reach(free, age, time, -side, true); return; }
        // The other hand: out for the balance, up against the light, and hanging.
        float pull = move(age, PULL, PULL + 6, Ease.SNAP), fires = move(age, FIRES - 1, FIRES + 3, Ease.SNAP), done = move(age, FREE + 2, FREE + 18, Ease.SMOOTH);
        float x = Mth.lerp(fires, Mth.lerp(pull, .15F, .7F), -2.05F), y = Mth.lerp(fires, 0, -side * .55F), z = side * Mth.lerp(fires, Mth.lerp(pull, .12F, .55F), .1F);
        set(free, Mth.lerp(done, x, breath), Mth.lerp(done, y, 0), Mth.lerp(done, z, side * .06F));
    }

    /** At the iron door ({@code reborn/IronDoor}), and after. (An arm's roll is away from the body as {@code -in} for the main one and {@code in} for the other.) */
    private static void door(PlayerModel<?> model, ArmPose pose, float age, float time, float breath, ModelPart main, ModelPart off, float in) {
        switch (pose) {
            case RB_GLASS -> {
                // Both palms on it, rubbing, one and then the other.
                float on = move(age, 0, 6, Ease.SMOOTH), a = Mth.sin(age * .52F), b = Mth.sin(age * .52F + 2);
                set(main, -1.28F * on + .15F * a * on, in * (.06F + .2F * b) * on, 0);
                set(off, -1.36F * on - .15F * a * on, -in * (.06F + .2F * a) * on, 0);
            }
            case RB_CATCH -> {
                // Flat out still, and one hand out ahead of all of it; and it shuts on the only thing there.
                float shut = move(age, CAUGHT - 1, CAUGHT + 2, Ease.SNAP);
                set(main, -1.38F * move(age, 0, CAUGHT - 2, Ease.SMOOTH) - .12F * shut, in * .05F, 0);
            }
            case RB_SLOW -> {
                // A whole stride takes two seconds: the hand on its side is already out for the door, and stays out.
                float on = move(age, 0, 10, Ease.SMOOTH), step = Mth.sin(age * Mth.TWO_PI / 40);
                set(main, Mth.lerp(on, 0, -1.42F + .12F * step), in * .05F * on, 0);
                set(off, on * (-.42F + .5F * step), 0, -in * .1F * on);
                stride(model, step * on);
            }
            case RB_TOO_LATE -> {
                float reach = move(age, 0, 10, Ease.SMOOTH), hit = move(age, STRIKES - 3, STRIKES, Ease.DRIVE), lay = move(age, LAYS - 6, LAYS + 4, Ease.SMOOTH), torn = move(age, TORN - 1, TORN + 4, Ease.SNAP),
                        back = age > STRIKES ? 1 - hammers(age) : 0, gone = move(age, TORN + 14, TORN + 34, Ease.SMOOTH);
                // The near hand: out for the edge of it, both fists on it, a palm on her window, and out for it still as they are hauled away.
                float x = Mth.lerp(hit, Mth.lerp(reach, -1.4F, -1.66F), -1.62F - .95F * back), y = in * Mth.lerp(hit, .02F, .16F + .1F * back);
                // Off it, and an arm across their eyes, while the sun is on it.
                float off_ = move(age, SHIED, SHIED + 7, Ease.SMOOTH), cover = move(age, SHIED + 6, BURSTS + 2, Ease.SMOOTH) * (1 - move(age, EASED + 6, EASED + 20, Ease.SMOOTH));
                x = Mth.lerp(cover, Mth.lerp(off_, x, -.1F), -2.05F); y = Mth.lerp(cover, Mth.lerp(off_, y, 0), in * .62F);
                x = Mth.lerp(lay, x, -1.5F); y = Mth.lerp(lay, y, in * .1F);
                set(main, Mth.lerp(gone, Mth.lerp(torn, x, -1.6F), -.35F), Mth.lerp(gone, Mth.lerp(torn, y, -in * .06F), 0), 0);
                x = Mth.lerp(hit, Mth.lerp(reach, .08F, -.35F), -1.56F - .9F * back); y = -in * hit * (.16F + .1F * back);
                x = Mth.lerp(cover, Mth.lerp(off_, x, -.05F), -.55F); y = Mth.lerp(cover, Mth.lerp(off_, y, 0), -in * .25F);
                x = Mth.lerp(lay, x, -1.2F); y = Mth.lerp(lay, y, -in * .34F);
                set(off, Mth.lerp(torn, x, -.7F + .16F * Mth.sin(time * .7F) * (1 - gone)), Mth.lerp(torn, y, -in * .1F), in * .5F * torn * (1 - gone));
                if (hit < 1) stride(model, Mth.sin(age * .5F) * (1 - hit));
            }
            case RB_DRAG -> {
                // Both arms round them from behind; and all of their weight back.
                float grab = move(age, 0, 4, Ease.DRIVE), haul = move(age, 5, 9, Ease.SNAP), free = move(age, 26, 38, Ease.SMOOTH);
                set(main, Mth.lerp(free, Mth.lerp(haul, -1.5F * grab, -1.22F), breath), in * Mth.lerp(free, .1F + .5F * haul, 0), 0);
                set(off, Mth.lerp(free, Mth.lerp(haul, -1.42F * grab, -1.12F), breath), -in * Mth.lerp(free, .1F + .5F * haul, 0), 0);
            }
            case RB_SHIELD -> {
                float up = move(age, 0, 5, Ease.SNAP), blow = move(age, BLOWS - 1, BLOWS + 3, Ease.SNAP) * (1 - move(age, BLOWS + 4, BLOWS + 16, Ease.SMOOTH)), down = move(age, DROPS, DROPS + 14, Ease.SMOOTH),
                        near = move(age, NEAR - 26, NEAR - 2, Ease.SMOOTH) * (1 - move(age, NEAR + 4, NEAR + 11, Ease.SNAP)), shake = Mth.sin(time * 2.6F) * (.035F + .05F * near) * strains(age - BLOWS);
                // (The nearer it comes to them, the more it has their arms bent back over them.)
                set(main, Mth.lerp(down, -1.72F * up + .42F * blow - .5F * near + shake, -.3F), in * Mth.lerp(down, -.2F + .3F * blow + .34F * near, .1F), in * .12F * up * (1 - down));
                set(off, Mth.lerp(down, -1.78F * up + .42F * blow - .42F * near - shake, -.24F), -in * Mth.lerp(down, -.2F + .3F * blow + .28F * near, .1F), -in * .12F * up * (1 - down));
            }
            case RB_LEND -> {
                // One hand flat between somebody's shoulders; the other up against the light.
                float on = move(age, 0, LENT, Ease.SMOOTH), blow = move(age, LENT_BLOWS - 1, LENT_BLOWS + 3, Ease.SNAP), shake = Mth.sin(time * 2.9F) * .03F * strains(age - LENT_BLOWS);
                set(main, -1.44F * on + shake, in * .06F * on, 0);
                set(off, Mth.lerp(blow, .25F * on, -2.0F) + shake, -in * .62F * blow, in * .3F * on * (1 - blow));
            }
            case RB_COVER -> {
                float up = move(age, 0, 10, Ease.SMOOTH), down = move(age, 16, 26, Ease.SNAP), shake = Mth.sin(time * 2.2F) * .03F * strains(age - 24);
                set(main, Mth.lerp(down, -1.95F * up, -2.72F) + shake, in * Mth.lerp(down, .35F * up, .75F), 0);
                set(off, Mth.lerp(down, .3F * up, -2.5F) - shake, -in * .78F * down, in * .3F * up * (1 - down));
            }
            case RB_SCARF -> {
                float on = move(age, 0, 14, Ease.SMOOTH), up = move(age, 36, 48, Ease.SMOOTH) * (1 - move(age, 92, 112, Ease.SMOOTH));
                set(main, -on * (.92F + .16F * up) + breath, in * .5F * on, 0);
                set(off, -on * (.84F + .16F * up) + breath, -in * .54F * on, 0);
            }
            case RB_HOLDS, RB_GIVES -> {
                // Straight out to either side, palms up under it. It pushes them back; it tears, and they are flung; at the end they are too heavy, and still a little way out.
                float t = pose == ArmPose.RB_HOLDS ? Math.min(age, 40) : age, up = move(t, 0, 14, Ease.SMOOTH), on = move(t, ON_IT - 1, ON_IT + 3, Ease.SNAP) * (1 - .6F * move(t, ON_IT + 6, ON_IT + 24, Ease.SMOOTH)),
                        torn = move(t, TEARS - 1, TEARS + 4, Ease.SNAP) * (1 - .55F * move(t, TEARS + 8, TEARS + 32, Ease.SMOOTH)), push = move(t, PUSHED, PUSHED + 26, Ease.SMOOTH), burst = move(t, BURST, BURST + 4, Ease.SNAP),
                        done = move(t, BURST + 14, BURST + 44, Ease.SMOOTH), down = move(t, DOWN - 4, DOWN + 6, Ease.DRIVE), shake = Mth.sin(time * 2.6F) * .05F * (pose == ArmPose.RB_HOLDS ? .3F : carries(t));
                float x = Mth.lerp(burst, -.12F * up + .3F * on + .42F * torn - .5F * push, .5F), out = Mth.lerp(burst, up * (1.5F - .16F * on - .12F * torn + .22F * push), 1.05F);
                x = Mth.lerp(down, Mth.lerp(done, x, .05F), -.34F); out = Mth.lerp(down, Mth.lerp(done, out, .5F), .56F);
                // Both hands up over their heads as it leaves them; and back out under it before it is hit.
                float sends = pose == ArmPose.RB_HOLDS ? 0 : move(t, SENDS - 5, SENDS + 1, Ease.DRIVE) * (1 - move(t, ON_IT - 40, ON_IT - 12, Ease.SMOOTH));
                x = Mth.lerp(sends, x, -2.86F); out = Mth.lerp(sends, out, .2F);
                set(main, x + shake, 0, -in * (out + shake + breath));
                set(off, x - shake, 0, in * (out - shake + breath));
            }
            case RB_TAKE -> {
                // One hand on the arm to hold it still, and the other into it, and back with everything they have; and it is lying in their hand.
                float reach = move(age, HAND_IN - 10, HAND_IN, Ease.DRIVE), out = move(age, IT_IS_OUT - 6, IT_IS_OUT + 1, Ease.SNAP), look = move(age, IT_IS_OUT + 8, IN_THEIR_HAND + 10, Ease.SMOOTH), shake = Mth.sin(time * 2.7F) * .04F * reach * (1 - out);
                set(main, Mth.lerp(look, Mth.lerp(out, -1.5F * reach + shake, -1.15F), -1.12F + breath), in * Mth.lerp(look, Mth.lerp(out, -.08F * reach, .55F), -.36F), 0);
                set(off, Mth.lerp(look, Mth.lerp(out, -1.25F * reach, -.5F), breath), -in * Mth.lerp(out, .34F * reach, 0), in * .7F * out * (1 - look));
            }
            case RB_BESIDE -> {
                float on = move(age, 1, 8, Ease.SMOOTH);
                set(main, -1.12F * on + breath, -in * .1F * on, 0);
                set(off, -.5F * on, 0, in * .1F * on);
            }
            case RB_FLOOR, RB_PASSES, RB_TO_RIGHT, RB_TO_LEFT -> {
                boolean right = in < 0;
                ModelPart r = right ? main : off, l = right ? off : main;
                set(model.rightLeg, -1.45F, .16F, 0);
                set(model.leftLeg, -1.45F, -.16F, 0);
                float reach = move(age, 0, 9, Ease.SMOOTH), still = Mth.sin(time * .1F) * .02F;
                switch (pose) {
                    // (By this pose's own clock the plate comes at 4, is looked at, and goes at 20.)
                    case RB_PASSES -> {
                        float takes = move(age, 0, 5, Ease.SMOOTH) * (1 - move(age, 6, 13, Ease.SMOOTH)), has = move(age, 5, 12, Ease.SMOOTH) * (1 - move(age, 24, 32, Ease.SMOOTH)), gives = move(age, 15, 21, Ease.SMOOTH) * (1 - move(age, 24, 32, Ease.SMOOTH));
                        set(l, -.68F - .45F * has - .3F * takes, .26F + .1F * has * (1 - gives), -.95F * takes);
                        set(r, -.68F - .45F * has - .25F * gives, -.26F - .1F * has * (1 - gives), 1.05F * gives);
                    }
                    case RB_TO_RIGHT -> { set(r, Mth.lerp(reach, -.68F, -.95F) + still, -.26F * (1 - reach), .95F * reach); set(l, -.68F, .26F, 0); }
                    case RB_TO_LEFT -> { set(l, Mth.lerp(reach, -.68F, -.95F) + still, .26F * (1 - reach), -.95F * reach); set(r, -.68F, -.26F, 0); }
                    default -> { set(r, -.68F + still, -.26F, 0); set(l, -.68F + still, .26F, 0); }
                }
            }
            case RB_QUAKE -> {
                // Out to both sides for something that isn't there, one going up as the other comes down.
                float out = move(age, 0, 3, Ease.SNAP), rock = Mth.cos((age - 3) * Mth.PI / 8) * (1 - .6F * move(age, 14, 24, Ease.SMOOTH)), shake = Mth.sin(time * 1.5F) * .06F;
                set(main, (-.55F - .15F * rock) * out, 0, -in * (.95F + .28F * rock + shake) * out);
                set(off, (-.55F + .15F * rock) * out, 0, in * (.95F - .28F * rock + shake) * out);
            }
            default -> { }
        }
    }
    /** The legs in a stride of their own: the main side's back as {@code step} is 1. */
    private static void stride(PlayerModel<?> m, float step) {
        m.rightLeg.xRot = .85F * step; m.leftLeg.xRot = -.85F * step;
        m.rightLeg.yRot = m.leftLeg.yRot = 0; m.rightLeg.zRot = .02F; m.leftLeg.zRot = -.02F;
    }

    /** The arm on the tracker: out to it, straight as it won't come away, thrown up as it lets go; then the palm turned up, and looked at. */
    private static void reach(ModelPart arm, float age, float time, float side, boolean both) {
        float on = move(age, 0, ON, Ease.SMOOTH), pull = move(age, PULL, PULL + 6, Ease.SNAP), shake = shakes(age), free = move(age, FREE, FREE + 4, Ease.SNAP), look = move(age, FREE + 8, FREE + 22, Ease.SMOOTH),
                down = move(age, STILL + 4, STILL + 22, Ease.SMOOTH);
        float x = Mth.lerp(on, -.1F, Mth.lerp(pull, -1.32F, -1.44F)) + Mth.sin(time * 2.7F) * .03F * shake, y = side * on * (both ? .34F : .3F) + Mth.sin(time * 3.3F) * .02F * shake;
        x = Mth.lerp(free, x, -1.95F); y = Mth.lerp(free, y, -side * .5F);
        x = Mth.lerp(look, x, -.95F); y = Mth.lerp(look, y, side * .28F);
        set(arm, Mth.lerp(down, x, -.12F), Mth.lerp(down, y, 0), Mth.lerp(down, 0, -side * .06F));
    }

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm(), reaches = pose == ArmPose.RB_TOUCH_BOTH || main == (pose == ArmPose.RB_TOUCH);
        if (!pose.name().startsWith("RB_TOUCH")) {
            double shake = Math.sin(time * 2.6) * .006;
            (switch (pose) {
                case RB_GLASS -> FirstHand.LOW.to(FirstHand.AHEAD.by(.05 * Math.sin(age * .52 + (main ? 0 : 2)), .03 * Math.cos(age * .52), -.06), move(age, 0, 6, Ease.SMOOTH));
                case RB_CATCH -> main ? FirstHand.LOW.to(FirstHand.AHEAD.by(0, 0, -.12), move(age, 0, CAUGHT - 2, Ease.SMOOTH)) : FirstHand.LOW;
                case RB_SLOW -> main ? FirstHand.LOW.to(FirstHand.AHEAD.by(0, 0, -.12), move(age, 0, 10, Ease.SMOOTH)) : FirstHand.GONE;
                case RB_TOO_LATE -> FirstHand.AHEAD.by(0, .06 * (age > STRIKES ? 1 - hammers(age) : 0), age > STRIKES ? .16 * (1 - hammers(age)) - .06 : -.1).to(FirstHand.UP.by(-.12, 0, .04), move(age, SHIED, SHIED + 9, Ease.SMOOTH)).to(FirstHand.AHEAD.by(0, 0, -.06), move(age, LAYS - 8, LAYS + 4, Ease.SMOOTH)).to(FirstHand.OPEN, move(age, TORN - 1, TORN + 4, Ease.SNAP));
                case RB_DRAG -> FirstHand.LOW.to(FirstHand.AHEAD, move(age, 0, 4, Ease.DRIVE)).to(FirstHand.CHEST, move(age, 5, 9, Ease.SNAP));
                case RB_SHIELD -> FirstHand.LOW.to(FirstHand.AHEAD.by(shake, .06, -.04), move(age, 0, 5, Ease.SNAP)).to(FirstHand.GONE, move(age, DROPS, DROPS + 14, Ease.SMOOTH));
                case RB_LEND -> main ? FirstHand.LOW.to(FirstHand.AHEAD.by(shake, 0, -.06), move(age, 0, LENT, Ease.SMOOTH)) : FirstHand.GONE;
                case RB_COVER -> FirstHand.LOW.to(FirstHand.UP.by(-.12, 0, .04), move(age, 0, 10, Ease.SMOOTH));
                case RB_HOLDS, RB_GIVES -> FirstHand.LOW.to(FirstHand.OPEN.by(shake, .1, 0), move(age, 0, 14, Ease.SMOOTH));
                case RB_QUAKE -> FirstHand.LOW.to(FirstHand.OPEN.by(shake, .05 * Math.cos((age - 3) * Math.PI / 8) * (main ? 1 : -1), 0), move(age, 0, 3, Ease.SNAP));
                default -> FirstHand.LOW.to(FirstHand.CHEST, move(age, 0, 14, Ease.SMOOTH));
            }).apply(stack, side);
            return;
        }
        FirstHand hand = !reaches ? FirstHand.GONE
                : FirstHand.LOW.to(FirstHand.AHEAD.by(-.04, .02 + .006 * Math.sin(time * 2.7) * shakes(age), -.1), move(age, 0, ON, Ease.SMOOTH))
                        .to(FirstHand.OPEN.by(0, .08, .06), move(age, FREE, FREE + 4, Ease.SNAP)).to(FirstHand.OPEN.by(-.12, -.04, .04).turned(12, 20), move(age, FREE + 8, FREE + 22, Ease.SMOOTH))
                        .to(FirstHand.LOW, move(age, STILL + 4, STILL + 22, Ease.SMOOTH));
        hand.apply(stack, side);
    }

    private static float move(float age, float from, float to, Ease ease) { return Beats.move(age, from, to, ease); }
    private static void set(ModelPart arm, float x, float y, float z) { arm.xRot = x; arm.yRot = y; arm.zRot = z; }
}

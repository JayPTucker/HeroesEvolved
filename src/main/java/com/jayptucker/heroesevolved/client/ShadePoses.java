package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.shade.ShadeMotion;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

import static com.jayptucker.heroesevolved.shade.ShadeGeometry.*;

/**
 * Shade's arms on {@link ShadeMotion}'s beats, in third person ({@link #third}) and first ({@link #first}), in {@link
 * AuroraPoses}' conventions. The hand goes out along the ground, stops, and stays; what happens next is the shadow's. The
 * Hand Shadows are the ones anybody makes on a wall: two arms for a jaw, fingers for antlers, one bent arm for a heron.
 */
public final class ShadePoses {
    private ShadePoses() {}

    public static boolean owns(ArmPose pose) { return pose.name().startsWith("SHADE_"); }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float time, float aimX, float aimY,
                             ModelPart main, ModelPart off, float in) {
        float age = ClientArmPoseState.ageTicks(id);
        float breath = Mth.sin(time * .18F) * .02F, strain = Mth.sin(time * 2.1F) * .02F;
        // What the other hand does unless a gesture gives it something: hangs a little behind, open.
        set(off, .32F, 0, in * .22F);
        switch (pose) {
            case SHADE_REACH, SHADE_WAIT, SHADE_TAP -> {
                // Along the ground, flat, fingers first. A tap hardly leaves the hip.
                boolean tap = pose == ArmPose.SHADE_TAP;
                float out = pose == ArmPose.SHADE_WAIT ? 1 : move(age, 0, tap ? 5 : ShadeMotion.OUT, tap ? Ease.SMOOTH : Ease.SNAP), rest = tap ? move(age, 9, 12, Ease.SMOOTH) : 0;
                float knock = tap ? .16F * Beats.jolt(age, 6, 1.4F) + .16F * Beats.jolt(age, 7.6F, 1.4F) : 0;
                set(main, Mth.lerp(out, .5F, tap ? -1.15F : -1.62F) + .9F * rest + knock + (pose == ArmPose.SHADE_WAIT ? breath : 0), in * -.1F, 0);
                set(off, Mth.lerp(out, .1F, .85F), 0, in * .28F);
            }
            case SHADE_SNAP -> {
                // The open hand shuts and comes back to the hip in one jerk.
                float back = move(age, 0, 1.8F, Ease.SNAP), rest = move(age, 5, 9.5F, Ease.SMOOTH);
                set(main, Mth.lerp(back, -1.62F, -.55F) + .4F * rest, in * .2F * back * (1 - rest), 0);
                set(off, .85F - .5F * back, 0, in * .28F);
            }
            case SHADE_TRIP, SHADE_TREAD, SHADE_CLOSE_RUN -> {
                // Trailing beside them over the ground on the run; a light shut in the hand held out ahead.
                float out = move(age, 0, 3, Ease.SNAP), rest = pose == ArmPose.SHADE_TRIP ? move(age, 6, 12, Ease.SMOOTH) : 0;
                if (pose == ArmPose.SHADE_CLOSE_RUN) set(main, Mth.lerp(out, -.4F, aimX) + breath, aimY, 0);
                else set(main, Mth.lerp(out, -.3F, -1.1F) * (1 - rest) + strain, 0, in * -.5F * out * (1 - rest));
                set(off, .7F, 0, in * .3F);
            }
            case SHADE_BOTH, SHADE_JAB -> {
                // Stopped short of the face, and left there a moment.
                float back = move(age, 1.4F, 4, Ease.SNAP), rest = move(age, 5, 9.5F, Ease.SMOOTH);
                set(main, Mth.lerp(back, aimX, aimX + .35F) + .5F * rest, aimY * (1 - rest), 0);
                set(off, -1.15F + .9F * rest, -in * .5F * (1 - rest), 0);
            }
            case SHADE_CROSS -> {
                float back = move(age, 1.6F, 4.4F, Ease.SNAP), rest = move(age, 5, 9.5F, Ease.SMOOTH);
                set(off, Mth.lerp(back, -.5F, -.85F) + .6F * rest, 0, 0);
                set(main, -1.5F + 1.2F * rest, in * .55F * (1 - rest), 0);
            }
            case SHADE_LIFT -> {
                // Open, palm up, from the hip to the shoulder. That is all.
                float lift = move(age, .6F, 3.5F, Ease.SNAP), rest = move(age, 8, 14, Ease.SMOOTH);
                set(main, Mth.lerp(lift, -.25F, -1.95F) + 1.5F * rest, in * .1F, 0);
            }
            case SHADE_SCYTHE -> {
                float across = move(age, 0, 3, Ease.DRIVE), rest = move(age, 6, 10, Ease.SMOOTH);
                set(main, -.95F + .6F * rest, in * Mth.lerp(across, -.95F, .8F) * (1 - rest), 0);
                set(off, .6F, 0, in * .4F);
            }
            case SHADE_UPPERCUT -> {
                float up = move(age, .8F, 3.2F, Ease.SNAP), rest = move(age, 6, 12, Ease.SMOOTH);
                set(main, Mth.lerp(up, .3F, -2.5F) + 2 * rest, in * .2F * up * (1 - rest), 0);
                set(off, -.9F * (1 - rest), -in * .5F * (1 - rest), 0);
            }
            case SHADE_DUCK -> {
                float rise = move(age, 1.5F, 6, Ease.SNAP), rest = move(age, 6, 11, Ease.SMOOTH);
                set(main, Mth.lerp(rise, -.2F, -.7F) + .4F * rest, 0, -in * .5F * (1 - rise));
                set(off, Mth.lerp(rise, -.2F, .5F), 0, in * .5F * (1 - rise));
            }
            case SHADE_DROP, SHADE_DIVE -> {
                // Arms along the body, going down with it; a dive goes in hands first.
                float down = move(age, 0, DROP, Ease.DRIVE);
                boolean dive = pose == ArmPose.SHADE_DIVE;
                set(main, dive ? Mth.lerp(down, -1, -2.95F) : .35F * down, 0, dive ? 0 : -in * .15F);
                set(off, dive ? Mth.lerp(down, -1, -2.95F) : .35F * down, 0, dive ? 0 : in * .15F);
            }
            case SHADE_COME_UP, SHADE_COME_UP_RUN -> {
                // Out of the ground as out of a hatch: both hands on its edge, then low at the sides.
                float up = move(age, 0, COME_UP, Ease.SNAP);
                set(main, Mth.lerp(up, -1.1F, -.35F), 0, -in * .45F * (1 - up) - in * .1F);
                set(off, Mth.lerp(up, -1.1F, .3F), 0, in * .45F * (1 - up) + in * .15F);
            }
            case SHADE_UNDER -> {
                // Nobody sees the body, only what it throws: both arms reaching out ahead, hand over hand.
                float swim = Mth.sin(age * .24F) * .35F;
                set(main, -2.7F + swim, 0, -in * .1F); set(off, -2.7F - swim, 0, in * .1F);
            }
            case SHADE_POUNCE -> { set(main, -.9F + breath, 0, -in * .25F); set(off, -.4F, 0, in * .9F); }
            case SHADE_LAND -> {
                float rest = move(age, 6, 13, Ease.SMOOTH);
                set(main, -.1F - .3F * rest, 0, 0);
                set(off, .95F * (1 - rest) + .2F, 0, in * .55F * (1 - rest));
            }
            case SHADE_GRAB, SHADE_PULL, SHADE_SET -> {
                // Both hands at the ground, fingers down into it; then hand over hand.
                boolean pull = pose == ArmPose.SHADE_PULL, setting = pose == ArmPose.SHADE_SET;
                float out = pull ? 1 : move(age, 0, setting ? 6 : ShadeMotion.OUT, setting ? Ease.SMOOTH : Ease.SNAP), rest = setting ? move(age, 11, 17, Ease.SMOOTH) : 0;
                float haul = pull ? Mth.sin(age * Mth.TWO_PI / 20) * Beats.settled(age, 3) : 0;
                float x = Mth.lerp(out, .2F, pull ? -.75F : setting ? -.35F : -1.05F) * (1 - rest);
                set(main, x + .22F * haul + strain * out, in * -.18F, 0);
                set(off, x - .22F * haul - strain * out, in * .18F, 0);
            }
            case SHADE_CATCH -> { set(main, -2.4F + breath, 0, in * .4F); set(off, -2.4F - breath, 0, -in * .4F); }
            case SHADE_CATCH_ARM, SHADE_COVER_EYES -> {
                float out = move(age, 0, 2, Ease.SNAP), rest = move(age, 8, 13, Ease.SMOOTH);
                set(main, Mth.lerp(out, -.3F, aimX) + .9F * rest, aimY + in * .1F, 0);
            }
            case SHADE_CLOSE -> {
                // Out to the light, shut on it, and drawn back an inch.
                float out = move(age, 0, ShadeMotion.OUT, Ease.SNAP), shut = move(age, HAND_SHUTS, HAND_SHUTS + 1.6F, Ease.SNAP), rest = move(age, 11, 15, Ease.SMOOTH);
                set(main, Mth.lerp(out, -.3F, aimX) + .22F * shut + .7F * rest, aimY * (1 - rest), 0);
            }
            case SHADE_TAKE, SHADE_SET_DOWN -> {
                boolean take = pose == ArmPose.SHADE_TAKE;
                float in2 = take ? move(age, 3, 8, Ease.SMOOTH) : 1 - move(age, 0, 5, Ease.SMOOTH), rest = take ? 0 : move(age, 9, 15, Ease.SMOOTH);
                set(main, Mth.lerp(in2, aimX, -1.05F) + .7F * rest, Mth.lerp(in2, aimY, in * .7F) * (1 - rest), 0);
                set(off, Mth.lerp(in2, -.2F, -.95F) + .6F * rest, -in * .75F * in2 * (1 - rest), 0);
            }
            case SHADE_THROW -> {
                float whip = move(age, -.4F, 2, Ease.DRIVE), rest = move(age, 6, 12, Ease.SMOOTH);
                set(main, Mth.lerp(whip, -2.8F, aimX - .1F) + .7F * rest, aimY * (1 - rest), 0);
                set(off, Mth.lerp(whip, -1, .4F), 0, in * .3F);
            }
            case SHADE_DUSK -> {
                // Drawn down out of the sky by both hands, and held there like a blind.
                float down = move(age, 0, 12, Ease.SMOOTH);
                float x = Mth.lerp(down, -2.75F, -.4F) + breath;
                set(main, x, 0, Mth.lerp(down, in * .3F, -in * .75F)); set(off, x, 0, Mth.lerp(down, -in * .3F, in * .75F));
            }
            case SHADE_LET_GO -> {
                float open = move(age, 0, 3, Ease.SNAP), rest = move(age, 4, 10, Ease.SMOOTH);
                set(main, -.4F * (1 - rest), 0, -in * (.4F + .8F * open) * (1 - rest)); set(off, -.4F * (1 - rest), 0, in * (.4F + .8F * open) * (1 - rest));
            }
            case SHADE_JAWS, SHADE_JAWS_SHUT -> {
                // The upper arm straight and high, the lower straight and low, wrists together at the shoulder; then shut flat.
                boolean biting = pose == ArmPose.SHADE_JAWS_SHUT;
                float open = biting ? 1 - move(age, 0, 2, Ease.SNAP) : move(age, 0, CROC_UP, Ease.SMOOTH), more = biting ? 0 : Beats.between(age, CROC_UP, CROC_GROWS), rest = biting ? move(age, 7, 13, Ease.SMOOTH) : 0;
                set(main, -1.57F - (.72F + .2F * more) * open + 1.2F * rest + strain * more, aimY - in * .1F, 0);
                set(off, -1.57F + (.62F + .15F * more) * open + 1.2F * rest - strain * more, aimY + in * .25F * (1 - rest), 0);
            }
            case SHADE_ANTLERS -> {
                // Both hands up at the brow, elbows out, fingers wide.
                float up = move(age, -.5F, 3, Ease.SNAP), rest = move(age, 15, 21, Ease.SMOOTH);
                set(main, -2.75F * up + 2.5F * rest, 0, in * .38F * up * (1 - rest)); set(off, -2.75F * up + 2.5F * rest, 0, -in * .38F * up * (1 - rest));
            }
            case SHADE_OWL -> {
                // Straight out to the sides; the wings are the shadow's.
                float open = move(age, 0, 6, Ease.SMOOTH), beat = Mth.sin(time * .16F) * .06F;
                set(main, -.1F, 0, -in * (1.55F * open + beat)); set(off, -.1F, 0, in * (1.55F * open + beat));
            }
            case SHADE_CURL -> {
                float up = move(age, 0, SHELL_SHUTS - 2, Ease.SNAP);
                set(main, -2.45F * up + strain * .5F, 0, in * .3F * up); set(off, -2.45F * up - strain * .5F, 0, -in * .3F * up);
            }
            case SHADE_HERON -> {
                // The bent arm: the elbow up and the hand hanging from it, like a bird's neck; then it goes in straight.
                float cock = move(age, 0, HERON_BACK - 1, Ease.SMOOTH), strike = move(age, HERON_BACK, HERON_IN, Ease.SNAP), rest = move(age, 12, 17, Ease.SMOOTH);
                set(main, Mth.lerp(strike, -.4F - 2.1F * cock, aimX) + .8F * rest, Mth.lerp(strike, in * .5F * cock, aimY) * (1 - rest), 0);
                set(off, .5F, 0, in * .3F);
            }
            case SHADE_TURNABOUT -> {
                float up = move(age, STANDS_UP - 5, STANDS_UP, Ease.SNAP), rest = move(age, STANDS_UP + 2, STANDS_UP + 7, Ease.SMOOTH);
                set(main, -.3F + .1F * up, 0, -in * (.2F + .9F * up) * (1 - rest)); set(off, -.3F + .1F * up, 0, in * (.2F + .9F * up) * (1 - rest));
            }
            case SHADE_SHADOWLESS -> {
                // Feeling about for it on the ground, one side and then the other.
                float look = move(age, 0, 6, Ease.SMOOTH) * (1 - move(age, 18, 24, Ease.SMOOTH)), side = Mth.sin(age * .32F);
                set(main, -.55F * look - .25F * side * look, 0, -in * .25F * look); set(off, -.55F * look + .25F * side * look, 0, in * .25F * look);
            }
            case SHADE_SIT_UP -> {
                float up = move(age, 0, 8, Ease.SNAP);
                set(main, .8F * (1 - up) - .5F * up, 0, -in * .3F); set(off, .8F * (1 - up) - .5F * up, 0, in * .3F);
            }
            case SHADE_STAMP -> {
                float down = move(age, 1, 3, Ease.SNAP);
                set(main, -.6F * (1 - down) + .2F, 0, -in * .5F); set(off, -.6F * (1 - down) + .2F, 0, in * .5F);
            }
            case SHADE_BLINK -> {
                // A forearm thrown over the eyes.
                float up = move(age, 0, 3, Ease.SNAP), rest = move(age, 12, 19, Ease.SMOOTH);
                set(main, -2.05F * up * (1 - rest), in * .8F * up * (1 - rest), 0);
                set(off, -.5F * (1 - rest), 0, in * .5F * (1 - rest));
            }
            case SHADE_PICK -> {
                // Two fingers, very carefully; then away.
                float out = move(age, 0, 5, Ease.SMOOTH), away = move(age, 11, 13, Ease.SNAP);
                set(main, Mth.lerp(away, Mth.lerp(out, -.3F, -1.35F), -1.05F), in * Mth.lerp(away, .1F, .75F), 0);
            }
            case SHADE_AHEAD -> { set(main, .06F + breath, 0, -in * .06F); set(off, .06F - breath, 0, in * .06F); }
            case SHADE_BECKON -> {
                float out = move(age, 0, 6, Ease.SMOOTH), curl = move(age, 10, 14, Ease.SNAP), rest = move(age, 15, 18, Ease.SMOOTH);
                set(main, Mth.lerp(curl, Mth.lerp(out, -.3F, aimX), -1.9F) + 1.5F * rest, aimY * (1 - curl), 0);
            }
            case SHADE_COVER_FRIEND -> {
                float out = move(age, 0, 6, Ease.SMOOTH), rest = move(age, 12, 17, Ease.SMOOTH);
                set(main, Mth.lerp(out, -2.2F, aimX + .2F) + .9F * rest, aimY - in * .2F, 0); set(off, Mth.lerp(out, -2.2F, aimX + .2F) + .9F * rest, aimY + in * .2F, 0);
            }
            case SHADE_LOW_SUN, SHADE_LOW_SUN_SHUT -> {
                // One hand flat on the ground; the other hangs. It shuts, and drags.
                boolean shut = pose == ArmPose.SHADE_LOW_SUN_SHUT;
                float down = shut ? 1 : move(age, 0, 7, Ease.SMOOTH), drag = shut ? move(age, LOW_SUN_HEAP - LOW_SUN_CLOSES - 4, LOW_SUN_HEAP - LOW_SUN_CLOSES, Ease.DRIVE) : 0, rest = shut ? move(age, 15, 23, Ease.SMOOTH) : 0;
                set(main, Mth.lerp(drag, -.1F * down, -.9F) + .6F * rest + (shut ? strain * 2 * (1 - drag) : strain * Beats.between(age, 20, LOW_SUN_TICKS)), in * .3F * drag * (1 - rest), 0);
                set(off, .6F * down * (1 - rest), 0, in * .3F);
            }
            case SHADE_CUT -> {
                float across = move(age, CUT_LOOSE_AT - 2, CUT_LOOSE_AT, Ease.SNAP), rest = move(age, 13, 21, Ease.SMOOTH);
                set(main, -.35F - .1F * across + .3F * rest, in * Mth.lerp(across, .9F, -.9F) * (1 - rest), 0);
                set(off, -.9F * (1 - rest), -in * .3F, 0);
            }
            case SHADE_FALLS -> {
                // A hand lifted, thumb to finger; snapped, and it's dark.
                float up = move(age, 0, 5, Ease.SMOOTH), snap = move(age, FALLS_DARK - 1, FALLS_DARK, Ease.SNAP);
                set(main, -2.2F * up + .8F * snap, in * .3F * up, 0);
            }
            case SHADE_WALKS_AWAY -> { set(main, .05F + breath, 0, -in * .04F); set(off, .05F - breath, 0, in * .04F); }
            case SHADE_CUP -> {
                // From wide and low, up and round, until the two hands make a roof.
                float lift = move(age, 0, HANDS_UP_AT, Ease.SMOOTH), shut = move(age, HANDS_UP_AT, HANDS_UP_AT + 6, Ease.SNAP);
                float x = Mth.lerp(shut, Mth.lerp(lift, -.3F, -1.5F), -2.2F) + breath, y = Mth.lerp(shut, -1.1F * lift, .42F);
                set(main, x, in * y, -in * .9F * (1 - lift)); set(off, x, -in * y, in * .9F * (1 - lift));
            }
            case SHADE_OPEN_HANDS -> {
                float open = move(age, 1, 4, Ease.SNAP), rest = move(age, 9, 18, Ease.SMOOTH);
                float x = Mth.lerp(open, -2.2F, -1.35F) + 1.2F * rest, y = Mth.lerp(open, .42F, -1.15F) * (1 - rest);
                set(main, x, in * y, 0); set(off, x, -in * y, 0);
            }
            case SHADE_GOOD_NIGHT -> {
                // The blanket up, over, and down; then one finger to the lips.
                float up = move(age, 0, NIGHT_FALLS - 6, Ease.SMOOTH), down = move(age, NIGHT_FALLS - 6, NIGHT_FALLS, Ease.DRIVE), hush = move(age, 28, 36, Ease.SMOOTH);
                float x = Mth.lerp(down, Mth.lerp(up, -.2F, -2.85F), -.7F);
                set(main, Mth.lerp(hush, x, -2.05F), in * .62F * hush, -in * .3F * down * (1 - hush)); set(off, Mth.lerp(hush, x, .1F), 0, in * .3F * down);
            }
            case SHADE_AWAKEN -> {
                // One arm up against what is coming, and gone with the rest of them; back out of the ground with both hanging, and then they look at the hands.
                int from = ShadeMotion.AWAKENED + com.jayptucker.heroesevolved.shade.ShadeWakes.UP;
                float up = move(age, 1, 6, Ease.SNAP) * (1 - move(age, com.jayptucker.heroesevolved.shade.ShadeWakes.DROPS, com.jayptucker.heroesevolved.shade.ShadeWakes.DROPS + 3, Ease.DRIVE));
                float out = move(age, from, from + 8, Ease.SMOOTH), look = move(age, from + 18, from + 26, Ease.SMOOTH);
                set(main, Mth.lerp(look, -1.75F * up - .75F * out, -.95F) + strain * up, in * (.55F * up + .24F * look), 0); set(off, Mth.lerp(look, -.5F * up - .6F * out, -.9F), -in * (.2F * up + .24F * look), 0);
            }
            default -> { }
        }
    }

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        hand(pose, main, time, age).by(0, Math.sin(time * .18) * .004, 0).apply(stack, side);
    }

    /** A palm turned down over the ground ahead: the reach. */
    private static final FirstHand DOWN = new FirstHand(.3F, -.5F, -.62F, -76, 6, 0);

    private static FirstHand hand(ArmPose pose, boolean main, float time, float age) {
        return switch (pose) {
            case SHADE_REACH -> main ? FirstHand.HIP.to(DOWN, move(age, 0, ShadeMotion.OUT, Ease.SNAP)) : FirstHand.GONE;
            case SHADE_WAIT -> main ? DOWN.by(0, .008 * Math.sin(time * .18), 0) : FirstHand.GONE;
            case SHADE_TAP -> main ? FirstHand.LOW.to(DOWN.by(.04, -.03, .1), move(age, 0, 5, Ease.SMOOTH)).turned(-12 * Beats.jolt(age, 6, 1.4F) - 12 * Beats.jolt(age, 7.6F, 1.4F), 0).to(FirstHand.LOW, move(age, 9, 12, Ease.SMOOTH)) : FirstHand.GONE;
            case SHADE_SNAP -> main ? DOWN.to(FirstHand.HIP, move(age, 0, 1.8F, Ease.SNAP)) : FirstHand.GONE;
            case SHADE_TRIP, SHADE_TREAD -> main ? FirstHand.LOW.to(DOWN.by(.2, -.08, .1), move(age, 0, 3, Ease.SNAP)) : FirstHand.LOW;
            case SHADE_CLOSE_RUN, SHADE_COVER_EYES, SHADE_CATCH_ARM -> main ? FirstHand.HIP.to(FirstHand.AHEAD, move(age, 0, 2, Ease.SNAP)).to(FirstHand.LOW, move(age, 8, 13, Ease.SMOOTH)) : FirstHand.LOW;
            case SHADE_JAB, SHADE_BOTH -> main ? FirstHand.AHEAD.by(-.04, 0, -.06).to(FirstHand.KICKED, move(age, 1.4F, 4, Ease.SNAP)).to(FirstHand.HIP, move(age, 5, 9, Ease.SMOOTH)) : FirstHand.CHEST;
            case SHADE_CROSS -> main ? FirstHand.CHEST : DOWN.by(-.06, -.04, -.04).to(FirstHand.HIP, move(age, 1.6F, 5, Ease.SNAP));
            case SHADE_LIFT -> main ? FirstHand.LOW.to(FirstHand.OPEN.by(-.04, .02, 0), move(age, .6F, 3.5F, Ease.SNAP)).to(FirstHand.LOW, move(age, 8, 14, Ease.SMOOTH)) : FirstHand.GONE;
            case SHADE_SCYTHE -> main ? DOWN.by(.3 - .5 * move(age, 0, 3, Ease.DRIVE), -.02, 0).turned(0, -30 + 60 * move(age, 0, 3, Ease.DRIVE)).to(FirstHand.LOW, move(age, 5, 9, Ease.SMOOTH)) : FirstHand.GONE;
            case SHADE_UPPERCUT -> main ? FirstHand.LOW.to(FirstHand.RAISED, move(age, .8F, 3.2F, Ease.SNAP)).to(FirstHand.LOW, move(age, 6, 12, Ease.SMOOTH)) : FirstHand.CHEST;
            case SHADE_DUCK, SHADE_COME_UP, SHADE_COME_UP_RUN -> FirstHand.GONE.to(FirstHand.LOW, move(age, pose == ArmPose.SHADE_DUCK ? 2 : 0, pose == ArmPose.SHADE_DUCK ? 7 : COME_UP, Ease.SNAP));
            case SHADE_DROP, SHADE_DIVE, SHADE_CURL -> FirstHand.LOW.to(FirstHand.GONE, move(age, 0, DROP, Ease.DRIVE));
            case SHADE_UNDER, SHADE_AHEAD, SHADE_WALKS_AWAY -> FirstHand.GONE;
            case SHADE_POUNCE -> main ? DOWN.by(.02, -.06, .08) : FirstHand.WIDE;
            case SHADE_LAND -> main ? DOWN.by(0, -.14, .1).to(FirstHand.LOW, move(age, 6, 13, Ease.SMOOTH)) : FirstHand.GONE;
            case SHADE_GRAB, SHADE_SET -> FirstHand.LOW.to(DOWN.by(.04, -.02, 0), move(age, 0, pose == ArmPose.SHADE_SET ? 6 : ShadeMotion.OUT, Ease.SNAP)).to(FirstHand.LOW, pose == ArmPose.SHADE_SET ? move(age, 11, 17, Ease.SMOOTH) : 0);
            case SHADE_PULL -> DOWN.by(.04, -.06 + (main ? .06 : -.06) * Math.sin(age * Mth.TWO_PI / 20), .1 + (main ? .08 : -.08) * Math.sin(age * Mth.TWO_PI / 20));
            case SHADE_CATCH -> FirstHand.LOW.to(FirstHand.OPEN.by(.04, .04, .02), move(age, 0, 3, Ease.SNAP));
            case SHADE_CLOSE -> main ? FirstHand.HIP.to(FirstHand.AHEAD.by(0, .04, -.04), move(age, 0, ShadeMotion.OUT, Ease.SNAP)).by(0, -.03 * move(age, HAND_SHUTS, HAND_SHUTS + 1.6F, Ease.SNAP), .12 * move(age, HAND_SHUTS, HAND_SHUTS + 1.6F, Ease.SNAP)).to(FirstHand.LOW, move(age, 11, 15, Ease.SMOOTH)) : FirstHand.GONE;
            case SHADE_TAKE -> main ? FirstHand.AHEAD.to(FirstHand.CHEST, move(age, 3, 8, Ease.SMOOTH)) : FirstHand.GONE.to(FirstHand.CHEST, move(age, 3, 8, Ease.SMOOTH));
            case SHADE_SET_DOWN -> main ? FirstHand.CHEST.to(FirstHand.AHEAD.by(0, -.06, 0), move(age, 0, 5, Ease.SMOOTH)).to(FirstHand.LOW, move(age, 9, 15, Ease.SMOOTH)) : FirstHand.CHEST.to(FirstHand.GONE, move(age, 0, 5, Ease.SMOOTH));
            case SHADE_THROW -> main ? FirstHand.UP.to(FirstHand.AHEAD.by(.03, 0, -.06), move(age, -.4F, 2, Ease.DRIVE)).to(FirstHand.LOW, move(age, 6, 12, Ease.SMOOTH)) : FirstHand.LOW;
            case SHADE_DUSK -> FirstHand.UP.to(FirstHand.OPEN.by(.12, -.12, .02).turned(26, -14), move(age, 0, 12, Ease.SMOOTH));
            case SHADE_LET_GO -> FirstHand.OPEN.by(.1, -.12, .02).to(FirstHand.WIDE, move(age, 0, 4, Ease.SNAP));
            case SHADE_JAWS, SHADE_JAWS_SHUT -> {
                // One hand over the other, palms facing: the jaw as its maker sees it.
                float open = pose == ArmPose.SHADE_JAWS_SHUT ? 1 - move(age, 0, 2, Ease.SNAP) : move(age, 0, CROC_UP, Ease.SMOOTH);
                FirstHand jaw = main ? FirstHand.AHEAD.by(-.06, .06 + .22 * open, 0).turned(16 * open, 0) : FirstHand.AHEAD.by(-.1, -.06 - .1 * open, .02).turned(-10 * open, 4);
                yield pose == ArmPose.SHADE_JAWS_SHUT ? jaw.to(FirstHand.LOW, move(age, 7, 13, Ease.SMOOTH)) : jaw;
            }
            case SHADE_ANTLERS -> FirstHand.LOW.to(FirstHand.RAISED, move(age, -.5F, 3, Ease.SNAP));
            case SHADE_OWL -> FirstHand.LOW.to(FirstHand.WIDE, move(age, 0, 5, Ease.SMOOTH));
            case SHADE_HERON -> main ? FirstHand.HIP.to(FirstHand.RAISED.by(-.04, -.06, 0), move(age, 0, HERON_BACK - 1, Ease.SMOOTH)).to(FirstHand.AHEAD.by(-.06, 0, -.12), move(age, HERON_BACK, HERON_IN, Ease.SNAP)).to(FirstHand.LOW, move(age, 12, 17, Ease.SMOOTH)) : FirstHand.GONE;
            case SHADE_TURNABOUT -> FirstHand.GONE.to(FirstHand.OPEN.by(.1, -.06, 0), move(age, STANDS_UP - 5, STANDS_UP, Ease.SNAP));
            case SHADE_SHADOWLESS -> FirstHand.LOW.to(DOWN.by(.08, -.02, .06), move(age, 0, 6, Ease.SMOOTH) * (1 - move(age, 18, 24, Ease.SMOOTH)));
            case SHADE_SIT_UP -> FirstHand.GONE.to(FirstHand.LOW, move(age, 2, 9, Ease.SMOOTH));
            case SHADE_BLINK -> main ? FirstHand.LOW.to(new FirstHand(.1F, -.16F, -.34F, -96, 60, 0), move(age, 0, 3, Ease.SNAP) * (1 - move(age, 10, 18, Ease.SMOOTH))) : FirstHand.LOW;
            case SHADE_PICK -> main ? FirstHand.LOW.to(DOWN.by(0, .06, 0), move(age, 0, 5, Ease.SMOOTH)).to(FirstHand.CHEST, move(age, 11, 13, Ease.SNAP)) : FirstHand.GONE;
            case SHADE_BECKON -> main ? FirstHand.LOW.to(FirstHand.AHEAD, move(age, 0, 6, Ease.SMOOTH)).to(FirstHand.RAISED.by(0, -.06, 0), move(age, 10, 14, Ease.SNAP)).to(FirstHand.LOW, move(age, 15, 18, Ease.SMOOTH)) : FirstHand.GONE;
            case SHADE_COVER_FRIEND -> FirstHand.UP.to(FirstHand.OPEN.by(-.04, -.04, -.04).turned(14, 8), move(age, 0, 6, Ease.SMOOTH));
            case SHADE_LOW_SUN -> main ? FirstHand.LOW.to(DOWN.by(-.04, -.06, .06).turned(16, 0), move(age, 0, 7, Ease.SMOOTH)) : FirstHand.GONE;
            case SHADE_LOW_SUN_SHUT -> main ? DOWN.by(-.04, -.06, .06).turned(16, 0).to(FirstHand.HIP, move(age, LOW_SUN_HEAP - LOW_SUN_CLOSES - 4, LOW_SUN_HEAP - LOW_SUN_CLOSES, Ease.DRIVE)) : FirstHand.GONE;
            case SHADE_CUT -> main ? DOWN.by(-.3 + .6 * move(age, CUT_LOOSE_AT - 2, CUT_LOOSE_AT, Ease.SNAP), -.04, .04).turned(0, 34 - 64 * move(age, CUT_LOOSE_AT - 2, CUT_LOOSE_AT, Ease.SNAP)).to(FirstHand.LOW, move(age, 13, 20, Ease.SMOOTH)) : FirstHand.GONE;
            case SHADE_FALLS -> main ? FirstHand.LOW.to(FirstHand.RAISED.by(-.06, -.04, 0), move(age, 0, 5, Ease.SMOOTH)).to(FirstHand.GONE, move(age, FALLS_DARK, FALLS_DARK + 3, Ease.SMOOTH)) : FirstHand.GONE;
            case SHADE_CUP -> FirstHand.GONE.to(FirstHand.RAISED.by(-.06, .04, 0), move(age, 7, HANDS_UP_AT, Ease.DRIVE));
            case SHADE_OPEN_HANDS -> FirstHand.CHEST.to(FirstHand.WIDE, move(age, 1, 4, Ease.SNAP));
            case SHADE_GOOD_NIGHT -> FirstHand.GONE.to(FirstHand.RAISED, move(age, 0, 5, Ease.DRIVE)).to(FirstHand.OPEN.by(.08, -.14, 0).turned(26, 0), move(age, NIGHT_FALLS - 6, NIGHT_FALLS, Ease.DRIVE)).to(main ? FirstHand.CHEST.by(-.14, .16, 0) : FirstHand.GONE, move(age, 28, 36, Ease.SMOOTH));
            case SHADE_AWAKEN -> FirstHand.LOW.to(main ? FirstHand.OPEN.by(-.1, .06, 0) : FirstHand.LOW, move(age, 1, 6, Ease.SNAP)).to(FirstHand.GONE, move(age, com.jayptucker.heroesevolved.shade.ShadeWakes.DROPS, com.jayptucker.heroesevolved.shade.ShadeWakes.DROPS + 3, Ease.DRIVE)).to(FirstHand.OPEN.by(-.06, -.1, .04).turned(16, 16), move(age, ShadeMotion.AWAKENED + 23, ShadeMotion.AWAKENED + 32, Ease.SMOOTH));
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

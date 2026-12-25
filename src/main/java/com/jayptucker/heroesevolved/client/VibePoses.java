package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

import static com.jayptucker.heroesevolved.vibe.VibeMotion.*;

/**
 * The hands of Vibe's presses on {@link com.jayptucker.heroesevolved.vibe.VibeMotion}'s beats, in third person ({@link #third}) and
 * first ({@link #first}), in {@link AuroraPoses}' conventions. A strike's arms stop dead where the body does, and shiver there; a door
 * is always both hands in one gap, drawn apart; and whatever is only being felt for has one open hand on it and nothing else.
 * Vibe's older casts are still {@link PowerArmPoses}'.
 */
public final class VibePoses {
    private VibePoses() {}

    public static boolean owns(ArmPose pose) {
        return switch (pose) {
            case VIBE_SLAM, VIBE_SHOULDER, VIBE_WIDE, VIBE_POINT, VIBE_LEAP, VIBE_FIST, VIBE_PLANT, VIBE_SCOOP, VIBE_STRIDE, VIBE_KNOCK, VIBE_REACH,
                    VIBE_DIVE, VIBE_LISTEN, VIBE_WIND, VIBE_BRUSH, VIBE_HANG, VIBE_UPTURN, VIBE_SCATTER, VIBE_FEEDBACK, VIBE_DEAF, VIBE_LAND -> true;
            default -> false;
        };
    }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float time, float aimX, float aimY,
                             ModelPart main, ModelPart off, float in) {
        float age = ClientArmPoseState.ageTicks(id);
        boolean right = main == model.rightArm;
        ModelPart leg = right ? model.rightLeg : model.leftLeg, stand = right ? model.leftLeg : model.rightLeg;
        switch (pose) {
            // ---- The strike
            case VIBE_SLAM -> {
                // Both palms at the floor at once, dead straight, shivering; then flung up and out as it throws them, knees coming up.
                float down = move(age, -.8F, DRIVEN, Ease.SNAP), up = move(age, 4, 8, Ease.SNAP), rest = move(age, 11, 16, Ease.SMOOTH), ring = .07F * shiver(age, DRIVEN);
                float x = Mth.lerp(up, Mth.lerp(down, -2.7F, -.18F), -1.9F), wide = Mth.lerp(up, .14F, 1.15F);
                set(main, Mth.lerp(rest, x, -.35F) + ring, 0, -in * wide * (1 - .8F * rest));
                set(off, Mth.lerp(rest, x + .1F * up, -.25F) - ring, 0, in * (wide + .12F * up) * (1 - .8F * rest));
                float tuck = up * (1 - rest);
                set(leg, Mth.lerp(tuck, .35F * down * (1 - rest), -.75F), 0, 0);
                set(stand, Mth.lerp(tuck, .5F * down * (1 - rest), .3F), 0, 0);
            }
            case VIBE_SHOULDER -> {
                // The arm folded across the ribs behind the point of the shoulder; the other flung out behind. The legs run on.
                float drive = move(age, -.8F, ARRIVED, Ease.SNAP), rest = move(age, 5, 12, Ease.SMOOTH);
                set(main, Mth.lerp(rest, -.95F * drive, -.5F) + .05F * shiver(age, ARRIVED), in * 1.05F * drive * (1 - rest), 0);
                set(off, Mth.lerp(rest, .95F * drive, -.2F), 0, in * .42F * drive * (1 - rest));
            }
            case VIBE_WIDE -> {
                // Backs of the hands together low between the knees; then swept out flat over the floor, as wide as they go.
                float out = move(age, GATHER_LOW, SWEPT, Ease.SNAP), rest = move(age, 10, 17, Ease.SMOOTH), ring = .06F * shiver(age, SWEPT);
                set(main, Mth.lerp(rest, Mth.lerp(out, -.75F, -1.05F), -.4F) + ring, Mth.lerp(out, in * .5F, -in * .95F) * (1 - rest), -in * .35F * out * (1 - rest));
                set(off, Mth.lerp(rest, Mth.lerp(out, -.75F, -1.05F), -.8F) - ring, -Mth.lerp(out, in * .5F, -in * .95F) * (1 - rest), in * .35F * out * (1 - rest));
            }
            case VIBE_POINT -> {
                // The palm laid flat on them from close, elbow bent low; an inch of it; and it stays exactly there.
                float laid = move(age, -.8F, 1, Ease.SNAP), go = move(age, LAID - .6F, LAID + .5F, Ease.DRIVE), rest = move(age, 7, 13, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(go, Mth.lerp(laid, -.5F, aimX + .38F), aimX) + .07F * shiver(age, LAID + .5F), -.6F), Mth.lerp(go, aimY + in * .28F, aimY) * (1 - rest), -in * .14F * laid * (1 - go));
                set(off, Mth.lerp(go, -.35F, .75F) * (1 - .8F * rest), -in * .3F * (1 - go), in * (.1F + .35F * go * (1 - rest)));
            }
            case VIBE_FEEDBACK -> {
                // Hugging both forearms, hard, and shaking; then thrown wide and low with the palms out, and left hanging.
                float open = move(age, CLUTCHED, LOOSED, Ease.SNAP), rest = move(age, 15, 26, Ease.SMOOTH);
                float shake = Mth.sin(age * 2.9F) * (.05F * (1 - open) + .035F * open * (1 - rest));
                set(main, Mth.lerp(rest, Mth.lerp(open, -1.15F, -.55F), -.15F) + shake, in * .88F * (1 - open), -in * Mth.lerp(rest, 1.35F * open, .22F));
                set(off, Mth.lerp(rest, Mth.lerp(open, -.95F, -.55F), -.1F) - shake, -in * .88F * (1 - open), in * Mth.lerp(rest, 1.35F * open, .22F));
            }

            // ---- The door
            case VIBE_LEAP -> {
                // Fingers in a crack between their feet, ripped apart; then straight up over the head as they drop through it.
                float rip = move(age, 0, RIPPED, Ease.SNAP), up = move(age, RIPPED, 4.5F, Ease.DRIVE), rest = move(age, THROUGH, 16, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(up, -.72F, -3.05F), -.45F), Mth.lerp(rip, in * .32F, 0) * (1 - up), -in * Mth.lerp(up, Mth.lerp(rip, 0, .75F), .1F) * (1 - rest));
                set(off, Mth.lerp(rest, Mth.lerp(up, -.72F, -3.05F), -.75F), Mth.lerp(rip, -in * .32F, 0) * (1 - up), in * Mth.lerp(up, Mth.lerp(rip, 0, .75F), .1F) * (1 - rest));
                float thin = up * (1 - rest);
                if (thin > .01F) { set(leg, .06F * thin, 0, 0); set(stand, -.04F * thin, 0, 0); }
            }
            case VIBE_FIST -> {
                // Both hands into one gap at face height and hauled apart like lift doors, one a little over the other.
                float apart = move(age, -.6F, HAULED, Ease.SNAP), rest = move(age, 8, 15, Ease.SMOOTH), ring = .05F * shiver(age, HAULED);
                set(main, Mth.lerp(rest, Mth.lerp(apart, -1.6F, -1.72F), -.4F) + ring, Mth.lerp(apart, in * .42F, -in * .78F) * (1 - rest), 0);
                set(off, Mth.lerp(rest, Mth.lerp(apart, -1.6F, -1.32F), -.9F) - ring, Mth.lerp(apart, -in * .42F, in * .78F) * (1 - rest), 0);
            }
            case VIBE_PLANT -> {
                // Two palms flat on nothing, leaned on; the off one peels away first, then the main, turning over as it comes.
                float set = move(age, -.6F, 2, Ease.SNAP), one = move(age, 4.5F, 8, Ease.SMOOTH), two = move(age, 6.5F, 11, Ease.SMOOTH);
                set(main, Mth.lerp(two, Mth.lerp(set, -.8F, aimX), -.45F), (aimY - in * .16F * set) * (1 - two), -in * .2F * two);
                set(off, Mth.lerp(one, Mth.lerp(set, -.8F, aimX), .1F), (aimY + in * .16F * set) * (1 - one), in * .3F * one);
            }
            case VIBE_SCOOP -> {
                // Down ahead of them, cupped, forever drawing the next one under; legs trailing up behind.
                float on = move(age, 0, 4, Ease.SMOOTH), dip = wave(age, 14, .16F);
                set(main, -1.15F * on + dip, in * (.18F + .1F * on), -in * .16F * on);
                set(off, -1.15F * on - .5F * dip, -in * (.18F + .1F * on), in * .16F * on);
                set(leg, (.42F + .12F * dip) * on, 0, -in * .06F * on);
                set(stand, (.2F - .1F * dip) * on, 0, in * .1F * on);
            }
            case VIBE_UPTURN -> {
                // Fingers hooked under the edge of it, arms dead straight; then the whole floor thrown up over the head.
                float grip = move(age, 0, GRIPPED, Ease.SMOOTH), heave = move(age, HEAVE - 1, HEAVED, Ease.DRIVE), rest = move(age, HEAVED + 4, HEAVED + 9, Ease.SMOOTH);
                float strain = Mth.sin(age * 3.3F) * .03F * grip * (1 - heave) * Beats.between(age, GRIPPED, HEAVE);
                set(main, Mth.lerp(rest, Mth.lerp(heave, -.62F * grip, -2.85F), -.3F) + strain, 0, -in * Mth.lerp(heave, .16F, .34F) * (1 - rest));
                set(off, Mth.lerp(rest, Mth.lerp(heave, -.62F * grip, -2.7F), -.3F) - strain, 0, in * Mth.lerp(heave, .16F, .34F) * (1 - rest));
            }
            case VIBE_SCATTER -> {
                // One hand slapped down and out, then the other; whichever isn't down is already up for the next.
                float one = move(age, -.6F, 2.5F, Ease.SNAP), two = move(age, 4.5F, 7, Ease.SNAP), rest = move(age, 9, 14, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(two, Mth.lerp(one, -2.2F, -.25F), -.9F), -.3F), 0, -in * Mth.lerp(two, .8F * one, .3F) * (1 - rest));
                set(off, Mth.lerp(rest, Mth.lerp(two, Mth.lerp(one, -.6F, -2.2F), -.25F), -.3F), 0, in * Mth.lerp(two, .25F, .8F) * (1 - rest));
            }

            // ---- The step
            case VIBE_STRIDE -> {
                // The off palm straight out ahead at the door, the other flung out behind, over a leg out ahead and one behind.
                float go = move(age, -.6F, 2.5F, Ease.SNAP), rest = move(age, 6, 12, Ease.SMOOTH), held = go * (1 - rest);
                set(off, Mth.lerp(rest, Mth.lerp(go, -.9F, -2.15F), -.4F), in * .12F * held, 0);
                set(main, .95F * held, 0, -in * .28F * held);
                set(leg, 1.02F * held, 0, 0);
                set(stand, -1.12F * held, 0, 0);
            }
            case VIBE_LAND -> {
                // The off hand down to the ground beside the knee that took it, the other flung wide for balance; then both swing it on into a step.
                float down = move(age, -.6F, CAME_DOWN, Ease.SNAP), up = move(age, 3.5F, STEPPED, Ease.DRIVE), rest = move(age, STEPPED, 14, Ease.SMOOTH);
                set(off, Mth.lerp(rest, Mth.lerp(up, Mth.lerp(down, -1.5F, -.86F), .55F), 0), 0, in * Mth.lerp(up, .3F * down, .1F) * (1 - rest));
                set(main, Mth.lerp(rest, Mth.lerp(up, Mth.lerp(down, -1.5F, -.3F), -.7F), 0), 0, -in * Mth.lerp(up, 1.15F * down, .12F) * (1 - rest));
            }
            case VIBE_KNOCK -> {
                // A loose fist by the ear of it, three short raps from the elbow; the other hand flat on the frame.
                float on = move(age, -.6F, 1, Ease.SNAP), rest = move(age, 7.5F, 12, Ease.SMOOTH), rap = rap(age);
                set(main, Mth.lerp(rest, Mth.lerp(on, -.7F, -1.72F) - .22F * rap, -.35F), in * (.2F - .16F * rap) * (1 - rest), -in * .1F * on);
                set(off, Mth.lerp(rest, -1.35F * on, -.2F), in * .5F * on * (1 - rest), 0);
            }
            case VIBE_REACH -> {
                // Through it to the shoulder and feeling about, the other hand braced on the rim; then all of it hauled back out.
                float out = move(age, -.6F, 2, Ease.DRIVE), back = move(age, 7, 9, Ease.SNAP), rest = move(age, 10, 14, Ease.SMOOTH), grope = Mth.sin(age * 1.9F) * .1F * out * (1 - back);
                set(main, Mth.lerp(rest, Mth.lerp(back, Mth.lerp(out, -.6F, aimX), -.75F), -.35F) + .6F * grope, (Mth.lerp(back, aimY, in * .5F) + grope) * (1 - rest), 0);
                set(off, Mth.lerp(rest, Mth.lerp(back, -1.25F * out, -.5F), -.2F), in * .72F * out * (1 - back), 0);
            }
            case VIBE_DIVE -> {
                // One palm straight down at them, the other arm straight up behind; one knee to the chest, the other leg trailing.
                float on = move(age, 0, 4, Ease.DRIVE), shake = Mth.sin(time * 2.6F) * .025F * on;
                set(main, -.62F * on + shake, in * .1F * on, -in * .08F * on);
                set(off, -2.75F * on - shake, 0, in * .5F * on);
                set(leg, .5F * on, 0, -in * .08F * on);
                set(stand, -1.15F * on, 0, 0);
            }

            // ---- The feel
            case VIBE_LISTEN -> {
                // A cupped hand up behind the ear; the other low, palm to the ground, fingers spread.
                float on = move(age, 0, 5, Ease.SMOOTH), nod = Math.max(0, wave(age, 20, .05F));
                set(main, -2.72F * on - nod, in * .3F * on, 0);
                set(off, -.32F * on + nod, 0, in * .52F * on);
            }
            case VIBE_WIND -> {
                // Up at arm's length, open, carried across from the off side to the main and back a little: the draught moves it.
                float up = move(age, -.4F, 4, Ease.SMOOTH), across = move(age, 2, 16, Ease.SMOOTH), rest = move(age, 16, 22, Ease.SMOOTH), stir = wave(age, 4.5F, .06F);
                set(main, Mth.lerp(rest, -1.95F * up + stir, -.35F), Mth.lerp(across, in * .75F, -in * .55F) * up * (1 - rest), in * stir);
                set(off, .28F * up * (1 - rest), 0, in * .2F * up * (1 - rest));
            }
            case VIBE_BRUSH -> {
                // Let out low to the side and behind, fingers trailing; the other tucked in as they run.
                float out = move(age, 0, 3, Ease.SMOOTH), stir = wave(age, 5, .07F);
                set(main, .42F * out + stir, 0, -in * (.92F + stir) * out);
                set(off, -.85F * out, -in * .35F * out, 0);
            }
            case VIBE_HANG -> {
                // Two fingers up at the end of a straight arm. The other hand is behind their back.
                float up = move(age, -.8F, ARRIVED, Ease.SNAP), rest = move(age, 9, 16, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(up, -.4F, aimX - .12F) + .06F * shiver(age, ARRIVED), -.3F), aimY * (1 - rest), 0);
                set(off, .62F * up * (1 - rest), 0, -in * .32F * up * (1 - rest));
            }
            case VIBE_DEAF -> {
                // Heels of both hands jammed over the ears; dropped one at a time when it doesn't help.
                float on = move(age, -.6F, 3, Ease.SNAP), one = move(age, 11, 16, Ease.SMOOTH), two = move(age, 14, 20, Ease.SMOOTH);
                set(main, Mth.lerp(two, -2.74F * on, -.2F), in * .34F * on * (1 - two), 0);
                set(off, Mth.lerp(one, -2.74F * on, -.1F), -in * .34F * on * (1 - one), 0);
            }
            default -> { }
        }
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }

    // ---- First person

    /** Flat on the floor at the bottom of the view, and down between the feet. */
    private static final FirstHand FLOOR = new FirstHand(.34F, -.72F, -.5F, -52, 14, 0), CRACK = new FirstHand(.13F, -.7F, -.46F, -58, 18, 0);
    /** Backs of both hands together in one gap, and drawn apart to the edges of the view. */
    private static final FirstHand GAP = new FirstHand(.13F, -.34F, -.5F, -84, 20, 30), APART = new FirstHand(.62F, -.34F, -.46F, -80, -22, 30);
    /** By the ear: only the forearm is in the corner of the view. */
    private static final FirstHand EAR = new FirstHand(.62F, -.3F, -.2F, -22, 18, 0);

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        hand(pose, main, time, age).apply(stack, side);
    }

    private static FirstHand hand(ArmPose pose, boolean main, float time, float age) {
        double hum = .004 * Math.sin(time * 2.9);
        return switch (pose) {
            case VIBE_SLAM -> FirstHand.OPEN.to(FLOOR.by(0, .012 * shiver(age, DRIVEN), 0), move(age, -.8F, DRIVEN, Ease.SNAP)).to(FirstHand.WIDE.by(-.12, .22, 0), move(age, 4, 8, Ease.SNAP)).to(FirstHand.LOW, move(age, 11, 16, Ease.SMOOTH));
            case VIBE_SHOULDER -> main ? FirstHand.LOW.to(new FirstHand(.3F, -.5F, -.36F, -78, 62, -20).by(0, .014 * shiver(age, ARRIVED), 0), move(age, -.8F, ARRIVED, Ease.SNAP)).to(FirstHand.LOW, move(age, 5, 12, Ease.SMOOTH))
                    : FirstHand.LOW.to(FirstHand.GONE, move(age, -.8F, ARRIVED, Ease.SNAP)).to(FirstHand.LOW, move(age, 6, 12, Ease.SMOOTH));
            case VIBE_WIDE -> CRACK.to(new FirstHand(.72F, -.56F, -.5F, -66, -34, 0).by(0, .012 * shiver(age, SWEPT), 0), move(age, GATHER_LOW, SWEPT, Ease.SNAP)).to(FirstHand.LOW, move(age, 10, 17, Ease.SMOOTH));
            case VIBE_POINT -> main ? FirstHand.HIP.to(FirstHand.AHEAD.by(.04, -.02, .16), move(age, -.8F, 1, Ease.SNAP)).to(FirstHand.AHEAD.by(-.03, .02 + .014 * shiver(age, LAID + .5F), -.08), move(age, LAID - .6F, LAID + .5F, Ease.DRIVE)).to(FirstHand.LOW, move(age, 7, 13, Ease.SMOOTH))
                    : FirstHand.LOW.to(FirstHand.GONE, move(age, LAID - .6F, LAID + .5F, Ease.DRIVE)).to(FirstHand.LOW, move(age, 8, 13, Ease.SMOOTH));
            case VIBE_FEEDBACK -> {
                double shake = Math.sin(age * 2.9) * .01 * (1 - move(age, 14, 24, Ease.SMOOTH));
                yield FirstHand.CHEST.by(shake, .06 + shake, -.02).to(new FirstHand(.64F, -.36F, -.46F, -70, -26, 0).by(shake, shake, 0), move(age, CLUTCHED, LOOSED, Ease.SNAP)).to(FirstHand.LOW, move(age, 15, 26, Ease.SMOOTH));
            }

            case VIBE_LEAP -> CRACK.to(FLOOR.by(.28, .06, 0).turned(0, -30), move(age, 0, RIPPED, Ease.SNAP)).to(FirstHand.UP.by(-.1, 0, 0), move(age, RIPPED, 4.5F, Ease.DRIVE)).to(FirstHand.LOW, move(age, THROUGH, 16, Ease.SMOOTH));
            case VIBE_FIST -> GAP.to(APART.by(0, (main ? .05 : -.05) + .012 * shiver(age, HAULED), 0), move(age, -.6F, HAULED, Ease.SNAP)).to(FirstHand.LOW, move(age, 8, 15, Ease.SMOOTH));
            case VIBE_PLANT -> FirstHand.HIP.to(FirstHand.OPEN.by(-.08 + hum, .01, -.08), move(age, -.6F, 2, Ease.SNAP)).to(FirstHand.LOW, main ? move(age, 6.5F, 11, Ease.SMOOTH) : move(age, 4.5F, 8, Ease.SMOOTH));
            case VIBE_SCOOP -> FirstHand.LOW.to(FLOOR.by(.04, .06 + .03 * Beats.wave(age, 14, main ? 1 : -.5), -.04), move(age, 0, 4, Ease.SMOOTH));
            case VIBE_UPTURN -> {
                double strain = Math.sin(age * 3.3) * .008 * Beats.between(age, GRIPPED, HEAVE) * (1 - move(age, HEAVE - 1, HEAVED, Ease.DRIVE));
                yield FirstHand.LOW.to(FLOOR.by(strain, strain, 0), move(age, 0, GRIPPED, Ease.SMOOTH)).to(FirstHand.RAISED.by(.04, .04, 0), move(age, HEAVE - 1, HEAVED, Ease.DRIVE)).to(FirstHand.LOW, move(age, HEAVED + 4, HEAVED + 9, Ease.SMOOTH));
            }
            case VIBE_SCATTER -> main ? FirstHand.RAISED.to(FLOOR.by(.26, 0, 0).turned(0, -26), move(age, -.6F, 2.5F, Ease.SNAP)).to(FirstHand.LOW, move(age, 4.5F, 8, Ease.SMOOTH))
                    : FirstHand.LOW.to(FirstHand.RAISED, move(age, 0, 3, Ease.SMOOTH)).to(FLOOR.by(.26, 0, 0).turned(0, -26), move(age, 4.5F, 7, Ease.SNAP)).to(FirstHand.LOW, move(age, 9, 14, Ease.SMOOTH));

            case VIBE_STRIDE -> main ? FirstHand.LOW.to(FirstHand.GONE, move(age, -.6F, 2, Ease.SNAP)).to(FirstHand.LOW, move(age, 6, 12, Ease.SMOOTH))
                    : FirstHand.LOW.to(FirstHand.AHEAD.by(.06, .03, -.06), move(age, -.6F, 2.5F, Ease.SNAP) * (1 - move(age, 6, 12, Ease.SMOOTH)));
            case VIBE_LAND -> main ? FirstHand.LOW.to(FirstHand.GONE, move(age, -.6F, 1, Ease.SNAP)).to(FirstHand.LOW, move(age, 5, 11, Ease.SMOOTH))
                    : FirstHand.LOW.to(FLOOR.by(.1, .04, .04), move(age, -.6F, CAME_DOWN, Ease.SNAP) * (1 - move(age, 3.5F, 10, Ease.SMOOTH)));
            case VIBE_KNOCK -> main ? FirstHand.HIP.to(new FirstHand(.24F, -.3F, -.4F, -72, 14, -30).by(-.02 * rap(age), .02 * rap(age), -.12 * rap(age)), move(age, -.6F, 1, Ease.SNAP)).to(FirstHand.LOW, move(age, 7.5F, 12, Ease.SMOOTH))
                    : FirstHand.LOW.to(FirstHand.OPEN.by(.12, -.08, 0), move(age, -.6F, 1.4F, Ease.SNAP) * (1 - move(age, 7.5F, 12, Ease.SMOOTH)));
            case VIBE_REACH -> main ? FirstHand.HIP.to(FirstHand.AHEAD.by(-.04 + .02 * Math.sin(age * 1.9), .02 + .012 * Math.cos(age * 2.3), -.2), move(age, -.6F, 2, Ease.DRIVE)).to(FirstHand.HIP.by(0, .06, .06), move(age, 7, 9, Ease.SNAP)).to(FirstHand.LOW, move(age, 10, 14, Ease.SMOOTH))
                    : FirstHand.LOW.to(FirstHand.OPEN.by(.14, .02, -.02), move(age, -.6F, 1.6F, Ease.SNAP) * (1 - move(age, 7, 9, Ease.SNAP)));
            case VIBE_DIVE -> main ? FirstHand.LOW.to(FirstHand.AHEAD.by(-.04 + hum, -.06, -.06), move(age, 0, 4, Ease.DRIVE)) : FirstHand.LOW.to(FirstHand.GONE, move(age, 0, 4, Ease.DRIVE));

            case VIBE_LISTEN -> main ? FirstHand.LOW.to(EAR, move(age, 0, 5, Ease.SMOOTH)) : FirstHand.LOW.to(FLOOR.by(.22, -.02 + .012 * Math.max(0, Beats.wave(age, 20, 1)), 0), move(age, 0, 5, Ease.SMOOTH));
            case VIBE_WIND -> main ? FirstHand.LOW.to(new FirstHand(Mth.lerp(move(age, 2, 16, Ease.SMOOTH), .02F, .5F), -.3F, -.56F, -88, 4, 24).by(0, .014 * Beats.wave(age, 4.5F, 1), 0), move(age, -.4F, 4, Ease.SMOOTH)).to(FirstHand.LOW, move(age, 16, 22, Ease.SMOOTH)) : FirstHand.LOW;
            case VIBE_BRUSH -> main ? FirstHand.LOW.to(new FirstHand(.78F, -.5F, -.46F, -64, -34, 20).by(0, .012 * Beats.wave(age, 5, 1), 0), move(age, 0, 3, Ease.SMOOTH)) : FirstHand.LOW;
            case VIBE_HANG -> main ? FirstHand.HIP.to(FirstHand.AHEAD.by(-.02, .06 + .012 * shiver(age, ARRIVED), -.02).turned(6, 0), move(age, -.8F, ARRIVED, Ease.SNAP)).to(FirstHand.LOW, move(age, 9, 16, Ease.SMOOTH)) : FirstHand.LOW.to(FirstHand.GONE, move(age, -.8F, 2, Ease.SNAP)).to(FirstHand.LOW, move(age, 9, 16, Ease.SMOOTH));
            case VIBE_DEAF -> FirstHand.OPEN.to(EAR.by(0, .04, 0), move(age, -.6F, 3, Ease.SNAP)).to(FirstHand.LOW, main ? move(age, 14, 20, Ease.SMOOTH) : move(age, 11, 16, Ease.SMOOTH));
            default -> FirstHand.LOW;
        };
    }

    private static float move(float age, float from, float to, Ease ease) { return Beats.move(age, from, to, ease); }
    private static float wave(float age, float period, float size) { return (float) Beats.wave(age, period, size); }

    private static void set(ModelPart arm, float x, float y, float z) {
        arm.xRot = x;
        arm.yRot = y;
        arm.zRot = z;
    }
}

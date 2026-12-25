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
import net.minecraft.world.entity.LivingEntity;

import static com.jayptucker.heroesevolved.motion.Beats.move;
import static com.jayptucker.heroesevolved.time.TimeMotion.*;

/**
 * The arms of Space-Time's gestures, in both views, on {@code time/TimeMotion}'s beats (whose class comment says who this is). One
 * arm does one thing; the other is behind the back, out of it. Hands that work together work on something small, right in front of
 * the chest. The way back's hold and the last blow over Sylar are the story's, and are still in {@link PowerArmPoses}.
 */
public final class TimePoses {
    private TimePoses() {}

    public static boolean owns(ArmPose pose) {
        return switch (pose) {
            case TIME_KNEEL, TIME_KNELT, TIME_SLIP, TIME_EXECUTE -> false;
            default -> pose.name().startsWith("TIME_");
        };
    }

    // ------------------------------------------------------------------ Third person

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float aimX, float aimY, ModelPart main, ModelPart off, float in) {
        float age = ClientArmPoseState.ageTicks(id);
        boolean right = main == model.rightArm;
        ModelPart leg = right ? model.rightLeg : model.leftLeg, stand = right ? model.leftLeg : model.rightLeg;
        switch (pose) {
            // ---- The take
            case TIME_TAKE, TIME_THOUGHT -> touch(main, off, aimX, aimY, in, age);
            case TIME_HALT -> {
                // A palm with everything behind it, the other arm straight out at the back to hold it there.
                float out = move(age, 0, ARRIVED, Ease.SNAP), home = move(age, HELD, HOME, Ease.SMOOTH);
                set(main, Mth.lerp(home, Mth.lerp(out, -.4F, aimX), 0), aimY * out * (1 - home), 0);
                set(off, 1.15F * out * (1 - home), 0, in * .3F * out * (1 - home));
            }
            case TIME_THROW -> {
                // Underhand, from behind the hip, and left open where it let go.
                float go = move(age, 0, SWEPT, Ease.SNAP), home = move(age, HELD, HOME, Ease.SMOOTH);
                set(main, Mth.lerp(go, .8F, aimX + .38F) * (1 - home), aimY * go * (1 - home), -in * .12F * go * (1 - home));
                set(off, Mth.lerp(go, -.55F, .62F) * (1 - home), 0, in * .34F * go * (1 - home));
            }
            case TIME_PALM -> touch(off, main, aimX, aimY, -in, age);
            case TIME_LOW -> {
                float out = move(age, 0, SWEPT, Ease.SNAP), home = move(age, 8, 13, Ease.SMOOTH);
                set(main, Mth.lerp(home, Mth.lerp(out, -.4F, -.95F), 0), Mth.lerp(out, in * .5F, 0) * (1 - home), 0);
                behind(off, in, out * (1 - .4F * home));
            }
            case TIME_GIVE -> {
                // The hand comes down on a shoulder: in from above, and it stays a moment.
                float out = move(age, 0, 4, Ease.SMOOTH), home = move(age, 9, 14, Ease.SMOOTH), over = Mth.sin(out * Mth.PI) * .35F;
                set(main, (Mth.lerp(out, -.3F, aimX + .12F) - over) * (1 - home), aimY * out * (1 - home), 0);
                behind(off, in, 1);
            }
            case TIME_COUNTER -> {
                // The fist that missed, led round by the wrist from the far side to the front.
                float out = move(age, 0, ARRIVED, Ease.SNAP), home = move(age, 7, 12, Ease.SMOOTH);
                set(main, Mth.lerp(home, Mth.lerp(out, -1.5F, aimX), -.1F), Mth.lerp(out, in * 1.0F, aimY - in * .25F) * (1 - home), 0);
                set(off, Mth.lerp(home, -.75F, .3F), -in * .55F * (1 - home), 0);
            }
            case TIME_GRIP -> {
                float lean = move(age, 0, 8, Ease.SMOOTH), pull = Mth.sin(age * .37F) * .03F * lean;
                set(main, aimX + pull, aimY, 0);
                // The other arm out behind for balance: whatever this is, it is pulling.
                set(off, Mth.lerp(lean, .4F, .75F) - pull, 0, in * (.15F + .6F * lean));
            }
            case TIME_REACH -> {
                // One of them picked: that arm stays on it, and the other is ready for whoever is next.
                set(main, aimX, aimY, 0);
                set(off, Mth.lerp(move(age, 0, 4, Ease.SMOOTH), -.3F, -1.05F), -in * .35F, 0);
            }
            // ---- The turn
            case TIME_WIND, TIME_FEED -> crown(main, off, in, age, move(age, 0, LIFTED, Ease.SMOOTH));
            case TIME_TURN -> {
                float up = move(age, 0, LIFTED, Ease.SMOOTH), flick = move(age, FLICKING, FLICKED, Ease.SNAP), home = move(age, 11, 15, Ease.SMOOTH);
                crown(main, off, in, age, up);
                if (flick <= 0) return;
                set(main, Mth.lerp(home, Mth.lerp(flick, main.xRot, aimX), 0), Mth.lerp(flick, main.yRot, aimY) * (1 - home), main.zRot * (1 - flick));
                set(off, Mth.lerp(flick, off.xRot, .5F), Mth.lerp(flick, off.yRot, 0), -in * .22F * flick);
            }
            case TIME_RECALL -> {
                // The lid held shut in the palm; then sprung, and the hand turned out to be read.
                float up = move(age, 0, LIFTED, Ease.SMOOTH), open = move(age, OPENING, OPENED, Ease.SNAP), home = move(age, 12, 16, Ease.SMOOTH);
                set(main, Mth.lerp(open, -1.15F * up, -1.35F) * (1 - home), Mth.lerp(open, in * .6F * up, -in * .55F) * (1 - home), 0);
                behind(off, in, up);
            }
            case TIME_PLANT -> {
                float press = move(age, PRESSING, PRESSED, Ease.SNAP), home = move(age, 11, 16, Ease.SMOOTH);
                set(main, Mth.lerp(home, Mth.lerp(press, -1.45F, -.5F), 0), in * .25F * (1 - home), 0);
                behind(off, in, press);
            }
            case TIME_SNAP -> {
                // Up beside the ear, two fingers and a thumb; the wrist flicks out and the hand is let sink.
                float up = move(age, 0, RAISED, Ease.SMOOTH), snap = move(age, RAISED, SNAPPED, Ease.SNAP), home = move(age, 10, 14, Ease.SMOOTH);
                set(main, Mth.lerp(home, Mth.lerp(snap, -2.5F * up, -2.0F), 0), Mth.lerp(snap, 0, -in * .25F) * (1 - home), -in * Mth.lerp(snap, .42F, .78F) * up * (1 - home));
                behind(off, in, up * (1 - .4F * home));
            }
            case TIME_SWAP -> {
                // A place in each hand; crossed over, and let go.
                float over = move(age, 0, CROSSED, Ease.SNAP), home = move(age, UNCROSSED, 13, Ease.SMOOTH);
                set(main, -1.42F * (1 - home), Mth.lerp(over, -in * .55F, in * .62F) * (1 - home), 0);
                set(off, -1.3F * (1 - home), Mth.lerp(over, in * .55F, -in * .62F) * (1 - home), 0);
            }
            // ---- The hold
            case TIME_STILL, TIME_FAINT -> {
                float drawn = move(age, 0, pose == ArmPose.TIME_FAINT ? 4 : CLENCHED, Ease.SMOOTH), lock = pose == ArmPose.TIME_FAINT ? 0 : move(age, CLENCHED, LOCKED, Ease.SNAP);
                fists(main, off, in, drawn, Mth.sin(age * 2.9F) * (pose == ArmPose.TIME_FAINT ? .014F : .05F) * drawn * (1 - lock), pose == ArmPose.TIME_FAINT ? -.15F : 0);
            }
            case TIME_THIRTEENTH -> {
                float drawn = move(age, 0, STRUCK - 1, Ease.SMOOTH), open = move(age, STRUCK, OPENED_OUT, Ease.SNAP), home = move(age, 18, 24, Ease.SMOOTH);
                fists(main, off, in, drawn, Mth.sin(age * 2.9F) * .06F * drawn * (1 - open), 0);
                if (open <= 0) return;
                // Let go of: the arms down and a little out, the palms turned to the front.
                set(main, Mth.lerp(open, main.xRot, .3F) * (1 - home), main.yRot * (1 - open), Mth.lerp(open, main.zRot, -in * 1.12F) * (1 - home));
                set(off, Mth.lerp(open, off.xRot, .3F) * (1 - home), off.yRot * (1 - open), Mth.lerp(open, off.zRot, in * 1.12F) * (1 - home));
            }
            case TIME_FRAME -> {
                float up = move(age, 0, FRAMED, Ease.SNAP);
                set(main, Mth.lerp(up, -.3F, aimX), aimY - in * .22F * up, 0);
                set(off, Mth.lerp(up, -.3F, aimX), aimY + in * .22F * up, 0);
            }
            case TIME_CRUSH -> {
                float out = move(age, 0, REACHED, Ease.SMOOTH), shut = move(age, CLOSING_IN, CRUSHED, Ease.SNAP), home = move(age, 14, 20, Ease.SMOOTH);
                set(main, Mth.lerp(home, Mth.lerp(out, -.3F, aimX) + .45F * shut, 0), (aimY + in * .3F * shut) * (1 - home), 0);
                behind(off, in, out);
            }
            case TIME_SPLIT -> {
                // Flat on the breastbone; then out to the side, a hand held for somebody stepping down.
                float press = move(age, 0, PRESSED_IN, Ease.SMOOTH), torn = move(age, SHUDDERED, TORN, Ease.SNAP), home = move(age, TORN_HELD, SPLIT_DONE, Ease.SMOOTH);
                float shake = Mth.sin(age * 3.1F) * .06F * press * (1 - torn), out = torn * (1 - home);
                set(main, Mth.lerp(out, -1.05F * press * (1 - torn), -.35F) + shake, Mth.lerp(out, in * .72F * press * (1 - torn), 0), -in * 1.15F * out);
                behind(off, in, press);
            }
            // ---- The blade
            case TIME_DRAW -> {
                float out = move(age, 0, ARRIVED + .8F, Ease.SNAP), home = move(age, 5, 9, Ease.SMOOTH);
                set(main, Mth.lerp(home, Mth.lerp(out, -.9F, -1.35F), -.2F), Mth.lerp(out, in * 1.05F, -in * .5F) * (1 - home), 0);
                set(off, .55F * (1 - home), 0, in * .3F);
            }
            case TIME_ROUND_CUT -> {
                float out = move(age, 0, 3, Ease.SNAP), home = move(age, 9, 16, Ease.SMOOTH);
                set(main, Mth.lerp(home, -1.4F, -.25F), Mth.lerp(out, in * 1.1F, -in * .85F) * (1 - home), 0);
                set(off, Mth.lerp(home, -.5F, 0), Mth.lerp(out, -in * .2F, 0), in * (.35F + .75F * out) * (1 - home));
            }
            case TIME_FACE_OFF -> {
                // By the shoulder, open, a hand's breadth from the grip.
                float up = move(age, 0, 8, Ease.SMOOTH);
                set(main, -2.5F * up, in * .12F, -in * .32F * up);
                set(off, -.45F * up, -in * .45F * up, 0);
            }
            // ---- Off their feet
            case TIME_SLIPPED -> {
                float home = move(age, 2, 7, Ease.SMOOTH);
                set(main, .08F * (1 - home), 0, in * .04F);
                set(off, .08F * (1 - home), 0, -in * .04F);
            }
            case TIME_BLINK -> {
                float home = move(age, 0, ARRIVED + 1, Ease.SNAP);
                set(main, Mth.lerp(home, -.9F, -.62F), in * .5F, 0);
                set(off, Mth.lerp(home, .5F, -.72F), -in * .62F * home, 0);
            }
            case TIME_HANG -> {
                // The arms out on it and the legs let trail, one after the other.
                float slow = Mth.sin(age * .137F) * .09F, slower = Mth.sin(age * .103F + 1) * .09F;
                set(main, -.35F + slow, 0, -in * (1.05F + slower));
                set(off, -.2F - slower, 0, in * (1.2F - slow));
                set(leg, -.42F + slow, 0, -in * .06F);
                set(stand, .36F + slower, 0, in * .06F);
            }
            case TIME_BACKFALL -> {
                float land = move(age, CARRIED - 2, CARRIED + 2, Ease.SMOOTH), trail = 1 - land;
                set(main, -1.25F * trail, 0, -in * .35F * trail);
                set(off, -1.05F * trail, 0, in * .45F * trail);
                set(leg, -.95F * trail, 0, -in * .05F * trail);
                set(stand, -.7F * trail, 0, in * .08F * trail);
            }
            case TIME_BACKPEDAL -> {
                // Both hands out at whoever goes by, the legs turning over the wrong way.
                float step = Mth.sin(age * Mth.PI / STRIDE);
                set(main, -.25F + .1F * step, 0, -in * 1.3F);
                set(off, -.25F - .1F * step, 0, in * 1.3F);
                set(leg, .85F * step, 0, 0);
                set(stand, -.85F * step, 0, 0);
            }
            case TIME_RIDE -> {
                float slow = Mth.sin(age * .146F) * .08F;
                set(main, -3.0F, 0, in * .12F);
                set(off, .15F + slow, 0, in * .5F);
                set(leg, .3F + slow, 0, 0);
                set(stand, .62F - slow, 0, in * .05F);
            }
            default -> { }
        }
    }

    /** Straight out and stopped, the other hand behind the back; then down at the side again. */
    private static void touch(ModelPart arm, ModelPart other, float aimX, float aimY, float in, float age) {
        float out = move(age, 0, ARRIVED, Ease.SNAP), home = move(age, HELD, HOME, Ease.SMOOTH);
        set(arm, Mth.lerp(home, Mth.lerp(out, -.7F, aimX), 0), aimY * out * (1 - home), 0);
        behind(other, in, 1 - .4F * home);
    }
    /** {@code off} in the small of the back. */
    private static void behind(ModelPart off, float in, float k) { set(off, .5F * k, 0, -in * .26F * k); }
    /** One hand over the other in front of the chest, turning a crown a tooth at a time. */
    private static void crown(ModelPart main, ModelPart off, float in, float age, float up) {
        float turn = tooth(age) * .13F * up;
        set(main, (-1.32F + .05F * tooth(age)) * up, in * (.5F * up) + turn, 0);
        set(off, -.98F * up, -in * .52F * up, 0);
    }
    /** Both fists drawn in to the breastbone. */
    private static void fists(ModelPart main, ModelPart off, float in, float k, float shake, float higher) {
        set(main, (-1.1F + higher) * k + shake, in * .56F * k, 0);
        set(off, (-.95F + higher) * k - shake, -in * .56F * k, 0);
    }
    private static void set(ModelPart part, float x, float y, float z) { part.xRot = x; part.yRot = y; part.zRot = z; }

    /**
     * Between the moves of a fight: somebody with a second on their dial, standing still with nothing in their hand, stands with a
     * thumb on the back of the other wrist. Walking, or with a clean dial, they stand as anybody does.
     */
    static boolean resting(LivingEntity body) {
        ClientReserves.Held held = body instanceof net.minecraft.client.player.AbstractClientPlayer ? ClientReserves.get(body.getId(), "time_manipulation") : null;
        return held != null && held.shown >= .5F && ClientArmPoseState.get(body.getId()) == null && body.getMainHandItem().isEmpty() && body.getOffhandItem().isEmpty()
                && body.onGround() && !body.isCrouching() && !body.isPassenger() && body.walkAnimation.speed() < .1F && body.attackAnim == 0;
    }
    static void rest(PlayerModel<?> model, boolean right) {
        float in = right ? -1 : 1;
        set(right ? model.rightArm : model.leftArm, -.66F, in * .62F, 0);
        set(right ? model.leftArm : model.rightArm, -.54F, -in * .74F, 0);
    }

    // ------------------------------------------------------------------ First person

    /** Two hands at a crown right under the crosshair: the one that winds, and the one that holds the watch. */
    private static final FirstHand WINDS = new FirstHand(.17F, -.42F, -.44F, -86, 20, -50), HOLDS = new FirstHand(.3F, -.44F, -.46F, -92, 24, 20);
    /** A fist at the breastbone, seen from above it. */
    private static final FirstHand FIST = new FirstHand(.22F, -.47F, -.36F, -78, 24, -20);
    /** Down at the ground in front. */
    private static final FirstHand GROUND = new FirstHand(.26F, -.5F, -.58F, -112, 10, -30);
    /** Far round on its own side, about to come across. */
    private static final FirstHand ROUND = new FirstHand(.72F, -.44F, -.46F, -84, -30, 0);

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float age) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        hand(pose, main, age).apply(stack, side);
    }

    private static FirstHand hand(ArmPose pose, boolean main, float age) {
        return switch (pose) {
            case TIME_TAKE, TIME_THOUGHT, TIME_HALT -> main ? touching(age) : FirstHand.GONE;
            case TIME_THROW -> main ? FirstHand.LOW.to(FirstHand.OPEN.by(-.06, .1, -.2), move(age, 0, SWEPT, Ease.SNAP)).to(FirstHand.LOW, move(age, HELD, HOME, Ease.SMOOTH)) : FirstHand.GONE;
            case TIME_PALM -> main ? FirstHand.GONE : touching(age);
            case TIME_LOW -> main ? FirstHand.HIP.to(GROUND, move(age, 0, SWEPT, Ease.SNAP)).to(FirstHand.LOW, move(age, 8, 13, Ease.SMOOTH)) : FirstHand.GONE;
            case TIME_GIVE -> main ? FirstHand.LOW.to(FirstHand.OPEN.by(-.12, .06, -.08), move(age, 0, 3, Ease.SMOOTH)).to(FirstHand.AHEAD.by(.02, -.02, -.04), move(age, 2, 5, Ease.SMOOTH))
                    .to(FirstHand.LOW, move(age, 9, 14, Ease.SMOOTH)) : FirstHand.GONE;
            case TIME_COUNTER -> main ? new FirstHand(.1F, -.4F, -.44F, -84, 44, -40).to(FirstHand.AHEAD.by(.1, .02, -.02), move(age, 0, ARRIVED, Ease.SNAP)).to(FirstHand.LOW, move(age, 7, 12, Ease.SMOOTH))
                    : FirstHand.CHEST.to(FirstHand.LOW, move(age, 7, 12, Ease.SMOOTH));
            case TIME_GRIP -> {
                double pull = Mth.sin(age * .37F) * .012 * move(age, 0, 8, Ease.SMOOTH);
                yield main ? FirstHand.AHEAD.by(pull, .02 + pull * .6, .02 + pull) : FirstHand.LOW.by(.04, 0, 0);
            }
            case TIME_REACH -> main ? FirstHand.AHEAD : FirstHand.LOW.to(FirstHand.OPEN.by(0, -.1, .04), move(age, 0, 4, Ease.SMOOTH));
            case TIME_WIND, TIME_FEED -> winding(main, age);
            case TIME_TURN -> {
                float flick = move(age, FLICKING, FLICKED, Ease.SNAP), home = move(age, 11, 15, Ease.SMOOTH);
                yield winding(main, age).to(main ? FirstHand.AHEAD : FirstHand.GONE, flick).to(FirstHand.LOW, home);
            }
            case TIME_RECALL -> main ? FirstHand.LOW.to(HOLDS, move(age, 0, LIFTED, Ease.SMOOTH)).to(FirstHand.OPEN.by(.02, .02, 0), move(age, OPENING, OPENED, Ease.SNAP)).to(FirstHand.LOW, move(age, 12, 16, Ease.SMOOTH)) : FirstHand.GONE;
            case TIME_PLANT -> main ? FirstHand.AHEAD.by(-.06, .02, .08).to(GROUND, move(age, PRESSING, PRESSED, Ease.SNAP)).to(FirstHand.LOW, move(age, 11, 16, Ease.SMOOTH)) : FirstHand.GONE;
            case TIME_SNAP -> main ? FirstHand.LOW.to(FirstHand.RAISED.by(-.12, -.02, -.06), move(age, 0, RAISED, Ease.SMOOTH)).to(FirstHand.RAISED.by(-.06, -.06, -.12).turned(-30, -10), move(age, RAISED, SNAPPED, Ease.SNAP))
                    .to(FirstHand.LOW, move(age, 10, 14, Ease.SMOOTH)) : FirstHand.GONE;
            case TIME_SWAP -> {
                // Each hand from its own side of the view to the other's.
                float over = move(age, 0, CROSSED, Ease.SNAP), home = move(age, UNCROSSED, 13, Ease.SMOOTH);
                FirstHand from = new FirstHand(.52F, -.4F, -.5F, -90, -6, -40), to = new FirstHand(-.06F, main ? -.36F : -.44F, -.5F, -90, 40, -40);
                yield from.to(to, over).to(FirstHand.LOW, home);
            }
            case TIME_STILL -> fist(main, age, CLENCHED, Mth.sin(age * 2.9F) * .012F * (1 - move(age, CLENCHED, LOCKED, Ease.SNAP)));
            case TIME_FAINT -> fist(main, age, 4, Mth.sin(age * 2.9F) * .003F);
            case TIME_THIRTEENTH -> fist(main, age, STRUCK - 1, Mth.sin(age * 2.9F) * .014F * (1 - move(age, STRUCK, OPENED_OUT, Ease.SNAP)))
                    .to(FirstHand.OPEN.by(.08, .06, 0), move(age, STRUCK, OPENED_OUT, Ease.SNAP)).to(FirstHand.LOW, move(age, 18, 24, Ease.SMOOTH));
            case TIME_FRAME -> FirstHand.LOW.to(new FirstHand(.36F, -.3F, -.5F, -92, 4, main ? -80 : 80), move(age, 0, FRAMED, Ease.SNAP));
            case TIME_CRUSH -> main ? FirstHand.HIP.to(FirstHand.AHEAD, move(age, 0, REACHED, Ease.SMOOTH)).to(FirstHand.AHEAD.by(-.06, -.06, .16), move(age, CLOSING_IN, CRUSHED, Ease.SNAP)).to(FirstHand.LOW, move(age, 14, 20, Ease.SMOOTH)) : FirstHand.GONE;
            case TIME_SPLIT -> main ? FirstHand.LOW.to(FirstHand.CHEST.by(-.08 + Mth.sin(age * 3.1F) * .01 * (1 - move(age, SHUDDERED, TORN, Ease.SNAP)), .02, 0), move(age, 0, PRESSED_IN, Ease.SMOOTH))
                    .to(FirstHand.WIDE.by(-.12, .22, -.04), move(age, SHUDDERED, TORN, Ease.SNAP)).to(FirstHand.LOW, move(age, TORN_HELD, SPLIT_DONE, Ease.SMOOTH)) : FirstHand.GONE;
            case TIME_DRAW -> main ? new FirstHand(.02F, -.42F, -.42F, -78, 50, -20).to(FirstHand.AHEAD.by(.26, .06, 0), move(age, 0, ARRIVED + .8F, Ease.SNAP)).to(FirstHand.LOW, move(age, 5, 9, Ease.SMOOTH)) : FirstHand.GONE;
            case TIME_ROUND_CUT -> main ? new FirstHand(-.1F, -.46F, -.42F, -84, 56, -20).to(ROUND, move(age, 0, 3, Ease.SNAP)).to(FirstHand.LOW, move(age, 9, 16, Ease.SMOOTH)) : FirstHand.LOW.to(FirstHand.WIDE, move(age, 0, 3, Ease.SNAP));
            case TIME_FACE_OFF -> main ? FirstHand.LOW.to(FirstHand.RAISED.by(.06, .06, .04), move(age, 0, 8, Ease.SMOOTH)) : FirstHand.LOW;
            case TIME_SLIPPED -> FirstHand.GONE.to(FirstHand.LOW, move(age, 2, 7, Ease.SMOOTH));
            // What stops at the other end already has its thumb on its wrist.
            case TIME_BLINK -> main ? FirstHand.HIP.to(WINDS.by(.04, -.14, 0), move(age, 0, ARRIVED + 1, Ease.SNAP)) : FirstHand.GONE.to(HOLDS.by(.02, -.03, 0), move(age, 0, ARRIVED + 1, Ease.SNAP));
            case TIME_HANG -> FirstHand.OPEN.by(.03 + Mth.sin(age * .137F + (main ? 0 : 1)) * .02, -.1 + Mth.sin(age * .103F) * .02, 0);
            case TIME_BACKFALL -> FirstHand.RAISED.by(.08, .06, -.08).to(FirstHand.LOW, move(age, CARRIED - 2, CARRIED + 2, Ease.SMOOTH));
            case TIME_BACKPEDAL -> FirstHand.AHEAD.by(.12, -.06 + Mth.sin(age * Mth.PI / STRIDE) * (main ? .05 : -.05), .04);
            case TIME_RIDE -> main ? FirstHand.RAISED.by(-.14, .1, -.04) : FirstHand.LOW;
            default -> FirstHand.LOW;
        };
    }

    private static FirstHand touching(float age) {
        return FirstHand.HIP.to(FirstHand.AHEAD, move(age, -.6F, ARRIVED, Ease.SNAP)).to(FirstHand.LOW, move(age, HELD, HOME, Ease.SMOOTH));
    }
    private static FirstHand winding(boolean main, float age) {
        return FirstHand.LOW.to(main ? WINDS.by(0, tooth(age) * .012, 0).turned(0, tooth(age) * 9) : HOLDS, move(age, 0, LIFTED, Ease.SMOOTH));
    }
    private static FirstHand fist(boolean main, float age, float in, float shake) {
        return FirstHand.LOW.to(FIST.by(shake, (main ? .02 : -.03) - shake, 0), move(age, 0, in, Ease.SMOOTH));
    }
}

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

import static com.jayptucker.heroesevolved.hydro.HydroMotion.*;

/**
 * Waterbending in the arms: {@link com.jayptucker.heroesevolved.hydro.HydroMotion}'s beats, in third person ({@link #third}) and first
 * ({@link #first}), in {@link AuroraPoses}' conventions. The hands follow the body and go on after it has stopped; nothing is a straight
 * line, and whatever is held keeps turning. In every call both hands end shut at the same hip, because that is where it is coming.
 */
public final class HydroPoses {
    private HydroPoses() {}

    public static boolean owns(ArmPose pose) { return pose.name().startsWith("WATER_"); }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float time, float aimX, float aimY, ModelPart main, ModelPart off, float in) {
        float age = ClientArmPoseState.ageTicks(id);
        boolean right = main == model.rightArm;
        ModelPart leg = right ? model.rightLeg : model.leftLeg, stand = right ? model.leftLeg : model.rightLeg;
        switch (pose) {
            case WATER_WHIP -> {
                // Low and behind, round through the hip, and up off the fingers. The other hand goes the other way.
                float wind = move(age, 0, WOUND, Ease.SMOOTH), out = move(age, WOUND, CRACKED, Ease.SNAP), trail = move(age, CRACKED, FOLLOWED, Ease.SMOOTH), rest = move(age, FOLLOWED, SETTLED, Ease.SMOOTH);
                arm(main, in, l(rest, l(out, .95F * wind, aimX - .15F - .3F * trail), -.15F), l(out, .1F, aimY + .25F * trail) * (1 - rest), l(out, .5F * wind, -.05F) * (1 - rest));
                arm(off, -in, l(rest, l(out, -.75F * wind, .5F), -.2F), .5F * wind * (1 - out), (.35F * out + .1F) * (1 - rest));
            }
            case WATER_LASH -> {
                float out = move(age, -.5F, FLICKED, Ease.SNAP), trail = move(age, FLICKED, RETURNING, Ease.SMOOTH), rest = move(age, RETURNING, RETURNED, Ease.SMOOTH);
                arm(off, -in, l(rest, l(out, -.5F, aimX - .1F - .2F * trail), -.35F), l(out, .8F, -.15F - .35F * trail) * (1 - rest) + .1F * rest, .15F * trail * (1 - rest));
                arm(main, in, l(rest, -.35F + .75F * out, -.2F), .4F * (1 - out), .3F * out * (1 - rest));
            }
            case WATER_BACKHAND -> {
                // From across the chest, out and right round past the shoulder: it is still going when the feet have stopped.
                float out = move(age, -.5F, FLICKED + .5F, Ease.SNAP), trail = move(age, FLICKED + .5F, RETURNING + 1, Ease.SMOOTH), rest = move(age, RETURNING + 1, RETURNED + .5F, Ease.SMOOTH);
                arm(main, in, l(rest, l(out, -1.1F, -1.5F + .25F * trail), -.2F), l(out, 1.0F, -.25F) * (1 - rest), l(out, 0, .35F + .7F * trail) * (1 - rest));
                arm(off, -in, l(rest, l(out, -1.3F, -.65F), -.35F), .7F * (1 - rest), 0);
            }
            case WATER_DAGGERS -> {
                float out = move(age, -.5F, OUT, Ease.SNAP), home = move(age, OUT, HAULED, Ease.DRIVE), rest = move(age, HAULED + 3, DAGGERS_DONE, Ease.SMOOTH);
                hips(main, off, in, l(home, l(out, -.8F, aimX), .35F), aimY * (1 - home) + .1F, home, rest);
            }
            case WATER_GATHER -> {
                // Both out low, as if to take hold of the edge of something heavy; shut; and drawn in to the one hip.
                float out = move(age, 0, REACHED, Ease.SMOOTH), home = move(age, SHUT, DRAWN, Ease.DRIVE), rest = move(age, DRAWN + 3, GATHER_DONE, Ease.SMOOTH), pull = Mth.sin(time * 1.7F) * .02F * out * (1 - home);
                hips(main, off, in, l(home, -1.15F * out + pull, .35F), .16F * out * (1 - home) + .1F * home, home, rest);
            }
            case WATER_SEND -> {
                // Both hands from the back hip; the far one gets there first and the near one comes through after it.
                float coil = move(age, 0, COILED, Ease.SMOOTH), out = move(age, COILED, SENT, Ease.SNAP), after = move(age, COILED + 1, SENT + 1.5F, Ease.SNAP), trail = move(age, SENT, TRAILED, Ease.SMOOTH), rest = move(age, TRAILED, SEND_DONE, Ease.SMOOTH);
                arm(main, in, l(rest, l(out, .6F * coil, aimX - .35F * trail), -.15F), l(out, .1F, aimY) * (1 - rest), l(out, .3F * coil, .1F + .15F * trail) * (1 - rest));
                arm(off, -in, l(rest, l(after, -.55F * coil, aimX + .35F - .3F * trail), -.2F), l(after, .75F * coil, .1F) * (1 - rest), .3F * trail * (1 - rest));
            }
            case WATER_HEAVE -> {
                float back = move(age, 0, 1.5F, Ease.SMOOTH), out = move(age, 1.5F, 4, Ease.DRIVE), rest = move(age, 8, 14, Ease.SMOOTH);
                float x = l(rest, l(out, -2.5F + 1.6F * back, aimX - .05F), -.15F);
                both(main, off, in, x, l(out, -.1F, .12F) * (1 - rest), l(out, .3F * back, .06F) * (1 - rest));
            }
            case WATER_PUSH -> {
                float out = move(age, 0, SET, Ease.DRIVE), strain = Mth.sin(time * 2.1F) * .025F;
                both(main, off, in, l(out, -.4F, aimX) + strain, .14F * out, .08F * out);
            }
            case WATER_LIFT -> {
                // Knees first: the hands hang to the floor, then come up level with whatever is on them.
                float down = move(age, 0, SUNK, Ease.SMOOTH), up = move(age, SUNK, UP + 1, Ease.DRIVE), rest = move(age, UP + 3, LIFT_DONE, Ease.SMOOTH);
                both(main, off, in, l(rest, l(up, -.55F * down, -2.05F), -.15F), .1F * down * (1 - up), l(up, .12F * down, .42F) * (1 - rest));
            }
            case WATER_RAISE -> {
                float down = move(age, 0, SUNK, Ease.SMOOTH), up = move(age, SUNK, UP + 1, Ease.DRIVE), rest = move(age, UP + 6, LIFT_DONE + 3, Ease.SMOOTH), sway = Mth.sin(time * .35F) * .08F * up;
                arm(main, in, l(rest, l(up, -.45F * down, -2.75F), -.15F), (l(up, .5F * down, .05F) + sway) * (1 - rest), l(up, 0, .2F) * (1 - rest));
                arm(off, -in, l(rest, l(up, -.3F * down, .1F), -.1F), 0, l(up, .1F, .75F) * (1 - rest));
            }
            case WATER_TIDE -> {
                // From the floor to the sky, both of them, open.
                float down = move(age, 0, 5, Ease.SMOOTH), up = move(age, 5, RISEN, Ease.DRIVE), heavy = Mth.sin(time * 1.5F) * .03F * down * (1 - up * .6F);
                both(main, off, in, l(up, -.5F * down, -2.35F) + heavy, 0, l(up, .1F * down, .75F));
            }
            case WATER_CATCH -> {
                // One hand meets it and is carried back; the other sweeps it round the waist.
                float turn = move(age, -.5F, TURNED, Ease.SNAP), round = move(age, TURNED, ROUND, Ease.SMOOTH), rest = move(age, ROUND, CATCH_DONE, Ease.SMOOTH);
                arm(main, in, l(rest, l(round, l(turn, -1.45F, -.35F), -.75F), -.1F), l(round, l(turn, 0, -.2F), .95F) * (1 - rest), l(round, 1.05F * turn, .1F) * (1 - rest));
                arm(off, -in, l(rest, l(round, l(turn, -1.35F, -1.05F), .45F), -.1F), l(round, l(turn, 0, .95F), 0) * (1 - rest), .35F * round * (1 - rest));
            }
            case WATER_LAY -> {
                float up = move(age, 0, OVER, Ease.SNAP), down = move(age, OVER, FLAT, Ease.DRIVE), rest = move(age, LAY_RISING, LAID, Ease.SMOOTH), smooth = Mth.sin(age * .7F) * .1F * down;
                both(main, off, in, l(rest, l(down, -1.75F * up, -.75F), -.1F), .1F * up * (1 - down), (.1F * up + (.35F + smooth) * down) * (1 - rest));
            }
            case WATER_HEAL -> {
                float cup = move(age, 0, CUPPED, Ease.SMOOTH), give = move(age, GIVING, GIVEN, Ease.SMOOTH), rest = move(age, GIVEN + 2, HEAL_DONE, Ease.SMOOTH);
                both(main, off, in, l(rest, l(give, -.95F * cup, aimX + .2F), -.1F), l(give, .6F * cup, .22F) * (1 - rest), 0);
            }
            case WATER_BURST -> {
                float out = move(age, -.5F, FLUNG, Ease.SNAP), rest = move(age, BURST_SETTLING, BURST_SETTLED, Ease.SMOOTH);
                both(main, off, in, l(rest, l(out, -1.2F, -1.05F), -.15F), .8F * (1 - out), l(out, 0, 1.4F) * (1 - rest));
            }
            case WATER_CALL -> {
                // Stirring something the size of a room.
                float on = move(age, 0, SET, Ease.SMOOTH), a = age * Mth.TWO_PI / 20;
                arm(main, in, (-1.05F + .32F * Mth.sin(a)) * on, (.12F + .42F * Mth.cos(a)) * on, .1F * on);
                arm(off, -in, (-1.05F - .32F * Mth.sin(a)) * on, (.12F - .42F * Mth.cos(a)) * on, .1F * on);
            }
            case WATER_OCTOPUS -> {
                // The two of them do what the eight do, and a little before it.
                float on = move(age, 0, SET, Ease.SMOOTH), a = age * .16F;
                arm(main, in, (-.55F + .28F * Mth.sin(a)) * on, 0, (.85F + .22F * Mth.cos(a)) * on);
                arm(off, -in, (-.55F + .28F * Mth.sin(a + 2.1F)) * on, 0, (.85F + .22F * Mth.cos(a + 2.1F)) * on);
            }
            case WATER_WHEEL -> {
                float out = move(age, 0, 2, Ease.SNAP), rest = move(age, 8, 14, Ease.SMOOTH);
                arm(main, in, l(rest, -1.15F * out, -.15F), 0, .75F * out * (1 - rest));
                arm(off, -in, l(rest, -.5F * out, -.15F), .75F * out * (1 - rest), 0);
            }
            case WATER_SURF -> {
                float on = move(age, 0, SET, Ease.SMOOTH), bob = Mth.sin(age * .21F) * .1F;
                arm(main, in, .25F * on, 0, (1.05F + bob) * on);
                arm(off, -in, -.35F * on, 0, (1.2F - bob) * on);
                legs(leg, stand, on, -.12F, .2F, in, .28F);
            }
            case WATER_FLOW -> {
                float out = move(age, -.5F, 1.5F, Ease.SNAP), rest = move(age, 5, 10, Ease.SMOOTH);
                arm(main, in, .55F * out * (1 - rest), 0, .75F * out * (1 - rest));
                arm(off, -in, -.7F * out * (1 - rest) - .1F, .35F * out * (1 - rest), .25F * out * (1 - rest));
            }
            case WATER_LEAP -> {
                float up = move(age, -.5F, 2.5F, Ease.SNAP), tuck = move(age, 3, 8, Ease.SMOOTH), land = move(age, 9, 16, Ease.SMOOTH);
                both(main, off, in, l(land, l(tuck, -2.6F * up, -.7F), -.35F), .25F * tuck * (1 - land), l(land, l(tuck, .4F * up, .35F), .75F));
                legs(leg, stand, 1, l(land, l(tuck, .45F * up, -1.15F), -.35F), l(land, l(tuck, .15F * up, -.55F), .3F), in, .05F);
            }
            case WATER_VAULT -> {
                float up = move(age, -.5F, 2.5F, Ease.SNAP), tuck = move(age, 2.5F, 6, Ease.SMOOTH), land = move(age, 9, 14, Ease.SMOOTH);
                both(main, off, in, l(land, l(tuck, -2.8F * up, -.9F), -.3F), .4F * tuck * (1 - land), l(land, .3F * up * (1 - tuck), .5F));
                legs(leg, stand, 1, l(land, -1.25F * tuck, 0), l(land, -1.05F * tuck, 0), in, 0);
            }
            case WATER_FLUNG -> {
                // It has them round the middle: arms and legs come along afterwards.
                float off1 = move(age, -.5F, 2.5F, Ease.SNAP), land = move(age, 11, 18, Ease.SMOOTH), flail = Mth.sin(age * .8F) * .18F * off1 * (1 - land);
                arm(main, in, l(land, 1.05F * off1 + flail, -.4F), 0, (.45F + .2F * land) * off1);
                arm(off, -in, l(land, .75F * off1 - flail, -.4F), 0, (.7F - .1F * land) * off1);
                legs(leg, stand, 1, l(land, .85F * off1 + flail, -.3F), l(land, .5F * off1 - flail, .25F), in, .08F);
            }
            case WATER_TOWED -> {
                // One straight arm, the heels ahead of them, and the other hand out for balance.
                float on = move(age, -.5F, 2, Ease.SNAP), rest = move(age, 13, 20, Ease.SMOOTH), pull = Mth.sin(time * 1.9F) * .03F;
                arm(main, in, l(rest, (-1.5F + pull) * on, -.2F), 0, 0);
                arm(off, -in, .45F * on * (1 - rest), 0, .85F * on * (1 - rest));
                legs(leg, stand, on * (1 - rest), -.75F, -.5F, in, .1F);
            }
            case WATER_LEGS -> {
                // Carried: hands folded low, feet hanging together a little clear of the ground.
                float on = move(age, 0, SET, Ease.SMOOTH), bob = Mth.sin(age * .7F) * .06F;
                both(main, off, in, (-.35F + bob) * on, 0, (.4F - bob) * on);
                legs(leg, stand, on, .28F + bob, .12F - bob, in, 0);
            }
            case WATER_LOW -> {
                float down = move(age, 0, SLUMPED, Ease.SMOOTH), drip = Mth.sin(age * .28F) * .05F;
                both(main, off, in, (-.62F + drip) * down, .02F, .06F * down);
            }
            case WATER_AWAKEN -> {
                // Rising high and circling, calling it up, shaking harder; then flung wide as it bursts out round them.
                float raise = move(age, 0, 8, Ease.SMOOTH), circle = Mth.sin(age * .45F) * .3F, burst = move(age, AWAKENED, AWAKENED + 2, Ease.SNAP);
                float shake = Mth.sin(age * 2.6F) * .05F * Beats.between(age, 0, AWAKENED) * (1 - burst);
                set(main, l(burst, -2.9F * raise, -2.2F) + shake, in * circle * raise * (1 - burst), in * l(burst, .3F * raise, 1.1F));
                set(off, l(burst, -2.9F * raise, -2.2F) - shake, in * circle * raise * (1 - burst), -in * l(burst, .3F * raise, 1.1F));
            }
            default -> { }
        }
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }

    /** {@code across} turns it over the body, {@code out} takes it off the side. Raised past level, out is the other way round. */
    private static void arm(ModelPart arm, float in, float x, float across, float out) { set(arm, x, in * across, x < -1.75F ? in * out : -in * out); }
    private static void both(ModelPart main, ModelPart off, float in, float x, float across, float out) { arm(main, in, x, across, out); arm(off, -in, x, across, out); }
    /** Both hands together, and how far they are home ({@code k}) at the main hip. */
    private static void hips(ModelPart main, ModelPart off, float in, float x, float across, float k, float rest) {
        arm(main, in, l(rest, x, -.1F), across * (1 - k) * (1 - rest), .22F * k * (1 - rest));
        arm(off, -in, l(rest, l(k, x, -.55F), -.1F), l(k, across, .95F) * (1 - rest), 0);
    }
    private static void legs(ModelPart leg, ModelPart stand, float k, float a, float b, float in, float apart) {
        leg.xRot = l(k, leg.xRot, a); stand.xRot = l(k, stand.xRot, b);
        leg.yRot = stand.yRot = 0;
        leg.zRot = -in * apart * k; stand.zRot = in * apart * k;
    }

    // ---- First person

    /** Out low over the ground; both shut at the one hip; flat over it; cupped. */
    private static final FirstHand REACH = new FirstHand(.24F, -.5F, -.6F, -72, 10, 20), HIP = new FirstHand(.5F, -.6F, -.3F, -74, 14, -30), NEAR = new FirstHand(-.02F, -.58F, -.36F, -78, 58, 0),
            FLOOR = new FirstHand(.34F, -.74F, -.5F, -50, 10, 0), PALMS = new FirstHand(.4F, -.2F, -.5F, -112, -6, 60), CUP = new FirstHand(.16F, -.46F, -.42F, -84, 34, 70), KNEES = new FirstHand(.4F, -.8F, -.4F, -30, 0, 0);

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        hand(pose, main, time, age).apply(stack, side);
    }

    private static FirstHand hand(ArmPose pose, boolean main, float time, float age) {
        double hum = .006 * Math.sin(time * 1.7);
        FirstHand low = FirstHand.LOW, ahead = FirstHand.AHEAD, home = main ? HIP : NEAR;
        return switch (pose) {
            case WATER_WHIP -> main ? HIP.by(.14, -.1, .05).to(ahead.by(0, .02, -.06), move(age, WOUND, CRACKED, Ease.SNAP)).to(ahead.by(-.16, .14, -.02).turned(-14, 16), move(age, CRACKED, FOLLOWED, Ease.SMOOTH)).to(low, move(age, FOLLOWED, SETTLED, Ease.SMOOTH)) : low;
            case WATER_LASH -> main ? low : NEAR.to(ahead.by(-.02, .04, -.05), move(age, -.5F, FLICKED, Ease.SNAP)).to(FirstHand.OPEN.by(.16, .02, 0), move(age, FLICKED, RETURNING, Ease.SMOOTH)).to(low, move(age, RETURNING, RETURNED, Ease.SMOOTH));
            case WATER_BACKHAND -> main ? NEAR.by(.04, .12, 0).to(FirstHand.OPEN, move(age, -.5F, FLICKED + .5F, Ease.SNAP)).to(FirstHand.WIDE, move(age, FLICKED + .5F, RETURNING + 2, Ease.SMOOTH)).to(low, move(age, RETURNING + 2, RETURNED + 1, Ease.SMOOTH)) : low;
            case WATER_DAGGERS -> REACH.by(0, .1, 0).to(home, move(age, OUT, HAULED, Ease.DRIVE)).to(low, move(age, HAULED + 3, DAGGERS_DONE, Ease.SMOOTH));
            case WATER_GATHER -> low.to(REACH.by(hum, hum, 0), move(age, 0, REACHED, Ease.SMOOTH)).to(home, move(age, SHUT, DRAWN, Ease.DRIVE)).to(low, move(age, DRAWN + 3, GATHER_DONE, Ease.SMOOTH));
            case WATER_SEND -> home.to(main ? ahead : ahead.by(.06, -.08, .1), move(age, main ? COILED : COILED + 1, main ? SENT : SENT + 1.5F, Ease.SNAP)).to(ahead.by(.04, .12, .02).turned(-16, 0), move(age, SENT, TRAILED, Ease.SMOOTH)).to(low, move(age, TRAILED, SEND_DONE, Ease.SMOOTH));
            case WATER_HEAVE -> PALMS.to(HIP, move(age, 0, 1.5F, Ease.SMOOTH)).to(ahead.by(-.02, .06, -.08), move(age, 1.5F, 4, Ease.DRIVE)).to(low, move(age, 8, 14, Ease.SMOOTH));
            case WATER_PUSH -> low.to(ahead.by(hum, .04 + hum, 0), move(age, 0, SET, Ease.DRIVE));
            case WATER_LIFT -> low.to(FLOOR, move(age, 0, SUNK, Ease.SMOOTH)).to(PALMS, move(age, SUNK, UP + 1, Ease.DRIVE)).to(low, move(age, UP + 3, LIFT_DONE, Ease.SMOOTH));
            case WATER_RAISE -> main ? low.to(FLOOR, move(age, 0, SUNK, Ease.SMOOTH)).to(PALMS.by(-.06, .06 + hum, 0), move(age, SUNK, UP + 1, Ease.DRIVE)).to(low, move(age, UP + 6, LIFT_DONE + 3, Ease.SMOOTH)) : low.to(FLOOR, move(age, SUNK, UP, Ease.SMOOTH)).to(low, move(age, UP + 6, LIFT_DONE + 3, Ease.SMOOTH));
            case WATER_TIDE -> low.to(FLOOR.by(hum, 0, 0), move(age, 0, 5, Ease.SMOOTH)).to(FirstHand.OPEN.by(-.02, .03 + hum, 0), move(age, 5, RISEN, Ease.DRIVE));
            case WATER_CATCH -> main ? ahead.to(FirstHand.WIDE.by(-.06, .1, 0), move(age, -.5F, TURNED, Ease.SNAP)).to(NEAR.by(.1, 0, 0), move(age, TURNED, ROUND, Ease.SMOOTH)).to(low, move(age, ROUND, CATCH_DONE, Ease.SMOOTH)) : NEAR.to(low, move(age, TURNED, ROUND, Ease.SMOOTH));
            case WATER_LAY -> low.to(FirstHand.RAISED.by(-.1, -.02, -.04), move(age, 0, OVER, Ease.SNAP)).to(FLOOR.by(.05 * Math.sin(age * .7), .08, 0), move(age, OVER, FLAT, Ease.DRIVE)).to(low, move(age, LAY_RISING, LAID, Ease.SMOOTH));
            case WATER_HEAL -> low.to(CUP.by(0, hum, 0), move(age, 0, CUPPED, Ease.SMOOTH)).to(CUP.by(.02, .06, -.16), move(age, GIVING, GIVEN, Ease.SMOOTH)).to(low, move(age, GIVEN + 2, HEAL_DONE, Ease.SMOOTH));
            case WATER_BURST -> FirstHand.CHEST.to(FirstHand.OPEN.by(.14, .04, 0), move(age, -.5F, FLUNG, Ease.SNAP)).to(low, move(age, BURST_SETTLING, BURST_SETTLED, Ease.SMOOTH));
            case WATER_CALL -> { double a = age * Math.PI / 10 + (main ? 0 : Math.PI); yield low.to(REACH.by(.12 * Math.cos(a), .08 + .07 * Math.sin(a), 0), move(age, 0, SET, Ease.SMOOTH)); }
            case WATER_OCTOPUS -> { double a = age * .16 + (main ? 0 : 2.1); yield low.to(FirstHand.WIDE.by(-.1 + .05 * Math.cos(a), .14 + .06 * Math.sin(a), 0), move(age, 0, SET, Ease.SMOOTH)); }
            case WATER_WHEEL -> main ? low.to(FirstHand.OPEN.by(.1, -.1, 0), move(age, 0, 2, Ease.SNAP)).to(low, move(age, 8, 14, Ease.SMOOTH)) : low;
            case WATER_SURF -> low.to(FirstHand.WIDE.by(-.06, .08 + .02 * Math.sin(age * .21 + (main ? 0 : 3)), 0), move(age, 0, SET, Ease.SMOOTH));
            case WATER_LEAP, WATER_VAULT -> low.to(FirstHand.RAISED, move(age, -.5F, 2.5F, Ease.SNAP)).to(FirstHand.CHEST, move(age, 3, 8, Ease.SMOOTH)).to(low, move(age, 9, 15, Ease.SMOOTH));
            case WATER_FLUNG -> low.to(FirstHand.WIDE.by(-.04, .16, 0), move(age, 0, 3, Ease.SMOOTH)).to(low, move(age, 11, 18, Ease.SMOOTH));
            case WATER_TOWED -> main ? HIP.to(ahead.by(-.06 + hum, .04 + 2 * hum, -.1), move(age, -.5F, 2, Ease.SNAP)).to(low, move(age, 13, 20, Ease.SMOOTH)) : low;
            case WATER_LEGS -> low.by(0, .02 * Math.sin(age * .7), 0);
            case WATER_LOW -> low.to(KNEES.by(0, .02 * Math.sin(age * .28), 0), move(age, 0, SLUMPED, Ease.SMOOTH));
            case WATER_AWAKEN -> {
                double grow = .015 * Beats.between(age, 0, AWAKENED);
                yield low.to(FirstHand.RAISED.by(.05 * Math.sin(age * .45) + grow * Math.sin(age * 2.6), .05 * Math.cos(age * .45), 0), move(age, 0, 8, Ease.SMOOTH)).to(FirstHand.OPEN.by(.1, .08, 0), move(age, AWAKENED, AWAKENED + 2, Ease.SNAP));
            }
            default -> low;
        };
    }

    private static float move(float age, float from, float to, Ease ease) { return Beats.move(age, from, to, ease); }
    private static float l(float k, float a, float b) { return Mth.lerp(k, a, b); }
    private static void set(ModelPart arm, float x, float y, float z) { arm.xRot = x; arm.yRot = y; arm.zRot = z; }
}

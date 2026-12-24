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

import static com.jayptucker.heroesevolved.electro.ElectroMotion.*;

/**
 * Electrokinesis's hands on {@link com.jayptucker.heroesevolved.electro.ElectroMotion}'s beats, in third person
 * ({@link #third}) and first ({@link #first}), in {@link AuroraPoses}' conventions. A hand is always one end of the line:
 * fingers open where the current leaves, the arm straight while it is live, and the other one thrown out to balance it.
 */
public final class ElectroPoses {
    private ElectroPoses() {}

    /** The coat on a held tool is {@link ConjurePoses}'. */
    public static boolean owns(ArmPose pose) { return pose != ArmPose.ELECTRO_COAT && pose.name().startsWith("ELECTRO_"); }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float time, float aimX, float aimY,
                             ModelPart main, ModelPart off, float in) {
        float age = ClientArmPoseState.ageTicks(id);
        boolean right = main == model.rightArm;
        ModelPart leg = right ? model.rightLeg : model.leftLeg, stand = right ? model.leftLeg : model.rightLeg;
        switch (pose) {
            // ---- The throw
            case ELECTRO_DRAW -> {
                // Drawn back past the hip, palm up, loading; the other out in front, two fingers laid along the aim.
                float load = move(age, 0, DRAWN, Ease.SMOOTH), hum = Mth.sin(time * 2.7F) * .03F * load;
                set(main, Mth.lerp(load, -.3F, .78F) + hum, in * .28F * load, -in * (.1F + .22F * load));
                set(off, Mth.lerp(load, -.5F, aimX + .06F), Mth.lerp(load, -in * .3F, aimY), 0);
            }
            case ELECTRO_CAST -> {
                // From behind the hip straight out along the aim, kicked up off it, then let drop. The other is thrown back.
                float snap = move(age, -.8F, ARRIVED, Ease.SNAP), kick = Beats.jolt(age, 2.4F, 6) * move(age, 2.4F, 3.6F, Ease.SNAP), drop = move(age, 5, 11, Ease.SMOOTH);
                set(main, Mth.lerp(drop, Mth.lerp(snap, .78F, aimX) - .42F * kick, -.3F), Mth.lerp(snap, in * .28F, aimY) * (1 - drop), -in * .3F * (1 - snap));
                set(off, Mth.lerp(snap, aimX + .06F, .7F) * (1 - .8F * drop), -in * .2F * snap, in * (.12F + .5F * snap * (1 - drop)));
            }
            case ELECTRO_STREAM -> {
                // Straight out on the line, jerked by every turn wound down it; the other out behind for balance.
                float out = move(age, -.8F, ARRIVED, Ease.SNAP), jerk = wave(age, 10, .07F) + Mth.sin(time * 2.4F) * .03F;
                set(main, Mth.lerp(out, .5F, aimX) + jerk, aimY + in * wave(age, 5, .03F), 0);
                set(off, .35F * out, 0, in * (.95F + wave(age, 10, .12F)) * out);
            }
            case ELECTRO_CUP -> {
                // Cocked low behind the hip, round the side with the arm long, and through along the aim as the orb leaves.
                float sling = move(age, COCKED, SLUNG, Ease.DRIVE), settle = move(age, SLUNG + 3, CUP_SETTLED, Ease.SMOOTH), arc = Mth.sin(sling * Mth.PI);
                set(main, Mth.lerp(settle, Mth.lerp(sling, .85F, aimX + .05F), -.25F), Mth.lerp(sling, in * .3F, aimY) * (1 - settle), -in * (.25F + .95F * arc) * (1 - settle));
                set(off, Mth.lerp(sling, -1.25F, .55F) * (1 - settle), -in * .4F * (1 - sling), in * (.15F + .6F * sling * (1 - settle)));
            }
            case ELECTRO_POINT -> {
                float out = move(age, -.8F, 1.4F, Ease.SNAP), flick = Beats.jolt(age, 1.4F, 5) * .3F * move(age, 1.4F, 2.6F, Ease.SNAP);
                set(main, Mth.lerp(out, -.6F, aimX) - flick, aimY, 0);
                set(off, .2F, -in * .45F, in * .6F);
            }
            case ELECTRO_LANCE -> {
                float kick = 1 - smooth(age / 6F);
                set(main, aimX - .3F * kick, aimY, 0);
                set(off, aimX + .32F - .1F * kick, aimY + in * .62F, 0);
            }
            case ELECTRO_CALL -> {
                // Two fingers at the sky until the bolt lands, then whipped down at the spot; the other thrown back as they come.
                float lift = move(age, 0, RAISED, Ease.SMOOTH), whip = move(age, CALLED - 1, CALLED + 1, Ease.SNAP), rest = move(age, CALLED + 4, CALL_SETTLED, Ease.SMOOTH);
                float hum = Mth.sin(time * 2.5F) * .025F * lift * (1 - whip);
                set(main, Mth.lerp(rest, Mth.lerp(whip, Mth.lerp(lift, -.6F, -3), aimX + .15F), -.3F) + hum, Mth.lerp(whip, in * .1F * lift, aimY) * (1 - rest), 0);
                set(off, Mth.lerp(whip, -.2F * lift, .6F) * (1 - rest), 0, in * Mth.lerp(whip, .85F * lift, .5F) * (1 - .8F * rest));
            }
            case ELECTRO_JAB, ELECTRO_CROSS -> {
                boolean cross = pose == ArmPose.ELECTRO_CROSS;
                ModelPart striking = cross ? main : off, guard = cross ? off : main;
                float side = cross ? in : -in, punch = move(age, -.8F, ARRIVED, Ease.SNAP) * (1 - move(age, 3.2F, 7, Ease.SMOOTH));
                set(striking, Mth.lerp(punch, -1.55F, aimX), Mth.lerp(punch, side * .5F, aimY + side * .04F), 0);
                set(guard, -1.8F + .25F * punch, -side * (.5F - .15F * punch), 0);
            }

            // ---- The close
            case ELECTRO_SHORT -> {
                // Overhead only for a blink, then flat on the floor. The other is flung out behind, low, and stays there.
                float down = move(age, .4F, SHUT, Ease.DRIVE), up = move(age, LIFTS, 16, Ease.SMOOTH), hum = Mth.sin(time * 3.1F) * .02F * down * (1 - up);
                set(main, Mth.lerp(up, Mth.lerp(down, -2.5F, -.1F), -.35F) + hum, in * .06F * down * (1 - up), 0);
                set(off, -.3F * down * (1 - up), 0, in * 1.15F * down * (1 - up));
            }
            case ELECTRO_GROUND -> {
                float drive = move(age, DRIVE, DRIVEN, Ease.SNAP), up = move(age, 9, 14, Ease.SMOOTH);
                set(main, Mth.lerp(up, Mth.lerp(drive, -2.95F, -.1F), -.35F), 0, 0);
                set(off, Mth.lerp(drive, .3F, -.35F) * (1 - up), 0, in * (.8F + .35F * drive) * (1 - up));
                set(leg, Mth.lerp(drive, .55F, 0), 0, 0);
                set(stand, Mth.lerp(drive, .2F, 0), 0, 0);
            }
            case ELECTRO_SLAM -> {
                float drop = move(age, -.4F, 2, Ease.DRIVE) * (1 - move(age, 10, 14, Ease.SMOOTH));
                set(main, Mth.lerp(drop, -1.7F, -.1F), in * .12F * drop, 0);
                set(off, -.3F * drop, 0, in * (.1F + 1.05F * drop));
            }
            case ELECTRO_CLAP -> {
                // Thrown wide, and swung in to meet palm to palm on whoever is between them.
                float open = move(age, -.8F, .8F, Ease.SNAP), meet = move(age, .8F, 2.4F, Ease.DRIVE), rest = move(age, 6, 12, Ease.SMOOTH);
                float x = Mth.lerp(rest, Mth.lerp(meet, -1.35F, aimX + .3F), -.25F), y = Mth.lerp(meet, -1.2F * open, .36F) * (1 - rest);
                set(main, x, in * y + aimY * meet * (1 - rest), 0);
                set(off, x, -in * y + aimY * meet * (1 - rest), 0);
            }

            // ---- The hold
            case ELECTRO_KEEP -> {
                // A line in each hand, arms wide and dead straight; whichever side pulls has its arm hauled forward.
                float out = move(age, -.4F, 4, Ease.SNAP), pull = tug(age), hum = Mth.sin(time * 2.9F) * .025F;
                float mine = Math.max(0, pull), theirs = Math.max(0, -pull);
                set(main, -1.4F * out + hum - .1F * mine, -in * (1.15F - .45F * mine) * out, 0);
                set(off, -1.4F * out - hum - .1F * theirs, in * (1.15F - .45F * theirs) * out, 0);
            }
            case ELECTRO_DRINK -> {
                // Hand over hand: one long, the other home at the chest, then both home, then thrown open.
                float one = move(age, 0, HAUL_ONE, Ease.DRIVE), two = move(age, HAUL_ONE, HAUL_TWO, Ease.DRIVE), three = move(age, HAUL_TWO, HAUL_THREE, Ease.DRIVE),
                        open = move(age, HAUL_THREE + 1, SWALLOWED, Ease.SNAP), rest = move(age, 19, 24, Ease.SMOOTH);
                float mine = Mth.clamp(one - two + three, 0, 1), theirs = Mth.clamp(two + .001F, 0, 1);
                float reachX = -1.5F, homeX = -1.05F;
                set(main, Mth.lerp(rest, Mth.lerp(open, Mth.lerp(mine, reachX, homeX), -.3F), -.15F), in * Mth.lerp(open, Mth.lerp(mine, -.05F, .75F), 0), -in * 1.05F * open * (1 - rest));
                set(off, Mth.lerp(rest, Mth.lerp(open, Mth.lerp(theirs, reachX, homeX), -.3F), -.15F), -in * Mth.lerp(open, Mth.lerp(theirs, -.05F, .75F), 0), in * 1.05F * open * (1 - rest));
            }
            case ELECTRO_FEED -> {
                float on = move(age, 0, 4, Ease.DRIVE), hum = Mth.sin(time * 3.1F) * .025F;
                set(main, Mth.lerp(on, -.5F, aimX + .08F) + hum + wave(age, 16, .05F), aimY + in * .1F, 0);
                set(off, Mth.lerp(on, -.5F, aimX + .16F) - hum - wave(age, 16, .05F), aimY - in * .12F, 0);
            }
            case ELECTRO_FLASH_ON -> {
                // Palms a coin apart in front of the chest until it catches; then dragged wide against it.
                float shut = move(age, -.8F, 2.5F, Ease.SNAP), pull = move(age, STRUCK, APART, Ease.SNAP), rest = move(age, 17, 23, Ease.SMOOTH);
                float shake = Mth.sin(time * 3.3F) * (.02F + .03F * pull) * (1 - rest);
                set(main, Mth.lerp(rest, Mth.lerp(pull, -1.3F * shut, -1.45F), -.25F) + shake, in * Mth.lerp(pull, .42F * shut, -1.05F) * (1 - rest), 0);
                set(off, Mth.lerp(rest, Mth.lerp(pull, -1.3F * shut, -1.45F), -.25F) - shake, -in * Mth.lerp(pull, .42F * shut, -1.05F) * (1 - rest), 0);
            }
            case ELECTRO_COIL -> {
                float gather = move(age, 0, COILED, Ease.SMOOTH), shiver = Mth.sin(time * 2.9F) * .03F * gather;
                set(main, Mth.lerp(gather, -.35F, -1.3F) + shiver, in * .55F * gather, -in * .95F * (1 - gather));
                set(off, Mth.lerp(gather, -.35F, -1.1F) - shiver, -in * .6F * gather, in * .95F * (1 - gather));
            }
            case ELECTRO_RELEASE -> {
                float open = move(age, -.8F, ARRIVED, Ease.SNAP), fall = move(age, 5, 12, Ease.SMOOTH);
                set(main, Mth.lerp(fall, -1.5F, -.2F), -in * 1.2F * open * (1 - fall), -in * .12F * fall);
                set(off, Mth.lerp(fall, -1.3F, -.15F), in * 1.2F * open * (1 - fall), in * .12F * fall);
            }
            case ELECTRO_JUMP -> {
                // Rubbed together, set down on them, thrown up off them by the jolt.
                float rub = wave(age, 2.6F, .18F) * (1 - move(age, RUBBED - 1, RUBBED, Ease.SMOOTH)), press = move(age, RUBBED, JOLTED - 1, Ease.DRIVE), jolt = move(age, JOLTED, JOLTED + 1.5F, Ease.SNAP), rest = move(age, 13, 19, Ease.SMOOTH);
                float x = Mth.lerp(rest, Mth.lerp(jolt, Mth.lerp(press, -1.35F, -.6F), -1.75F), -.5F);
                set(main, x + rub, in * Mth.lerp(press, .5F, .06F) * (1 - jolt), -in * .3F * jolt * (1 - rest));
                set(off, x - rub, -in * Mth.lerp(press, .5F, .06F) * (1 - jolt), in * .3F * jolt * (1 - rest));
            }
            case ELECTRO_OVERCHARGE -> {
                float flood = move(age, 0, FLOODED, Ease.SMOOTH), flex = move(age, FLOODED, FLOODED + 3, Ease.SNAP);
                float shake = Mth.sin(time * 3.7F) * (.02F + .05F * flood) * (1 - flex);
                set(main, Mth.lerp(flex, -.2F - .75F * flood, -.45F) + shake, in * .55F * flood * (1 - flex), -in * (.2F + .7F * flex));
                set(off, Mth.lerp(flex, -.2F - .75F * flood, -.45F) - shake, -in * .55F * flood * (1 - flex), in * (.2F + .7F * flex));
            }
            case ELECTRO_HAUL -> {
                float reach = move(age, 0, 3, Ease.DRIVE);
                set(main, Mth.lerp(reach, -.5F, aimX), aimY, 0);
                set(off, .6F * reach, 0, in * .5F * reach);
            }
            case ELECTRO_REEL -> {
                float yank = move(age, -.4F, 3, Ease.DRIVE), rest = move(age, 6, 11, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(yank, aimX, -.6F), -.3F), Mth.lerp(yank, aimY, in * .55F) * (1 - rest), 0);
                set(off, Mth.lerp(yank, .3F, -1.2F) * (1 - .7F * rest), -in * .15F * yank, in * .15F);
            }

            // ---- The ride
            case ELECTRO_RIDE -> {
                // Both hands out ahead like a diver's, legs together behind; then feet ahead, one arm low in front, one high behind.
                float dive = move(age, -.8F, ARRIVED, Ease.SNAP), round = move(age, THIN, SLID, Ease.SNAP), hum = Mth.sin(time * 2.9F) * .03F;
                set(main, Mth.lerp(round, -2.75F * dive, .1F) + hum, 0, -in * Mth.lerp(round, -.08F, 1.25F));
                set(off, Mth.lerp(round, -2.75F * dive, -.7F) - hum, 0, in * Mth.lerp(round, -.08F, .85F));
                set(leg, Mth.lerp(round, .5F * dive, -.55F), 0, in * .05F * round);
                set(stand, Mth.lerp(round, .42F * dive, .35F), 0, -in * .1F * round);
            }
            case ELECTRO_BECOME -> {
                // Both drawn in to the chest as it takes them; then the main hand gone ahead after the light, the other trailing.
                float coil = move(age, 0, 3.2F, Ease.SMOOTH), go = move(age, 3.4F, DRAWN + .6F, Ease.DRIVE), jitter = Mth.sin(time * 3.1F) * .05F;
                set(main, Mth.lerp(go, -1.15F * coil, aimX) + jitter, Mth.lerp(go, -in * .55F * coil, aimY), 0);
                set(off, Mth.lerp(go, -1.25F * coil, .75F) - jitter, Mth.lerp(go, in * .5F * coil, 0), in * .35F * go);
            }
            case ELECTRO_REFORM -> {
                // The front hand to the ground, the other flung up behind to balance the slide; then the front one shaken out.
                float down = move(age, -.8F, 2, Ease.SNAP), up = move(age, 8, 14, Ease.SMOOTH), shake = Beats.jolt(age, 13, 7) * move(age, 12, 13, Ease.SNAP) * Mth.sin(age * 2.4F);
                set(main, Mth.lerp(up, Mth.lerp(down, -.9F, -.55F), -.55F) + .35F * shake, Mth.lerp(up, 0, -in * .25F), -in * Mth.lerp(up, .28F, .12F));
                set(off, Mth.lerp(up, .55F * down, .05F), 0, in * Mth.lerp(up, .5F + 1.15F * down, .1F));
            }
            case ELECTRO_WIRE -> {
                // Arms straight out: the low side dips, the high side goes up after it. One foot sliding before the other.
                float out = move(age, 0, 4, Ease.SMOOTH), tip = teeter(age), flap = wave(age, 5.5F, .05F) * Math.abs(tip);
                set(main, -.12F * out, 0, -in * (1.45F + .42F * tip + flap) * out);
                set(off, -.12F * out, 0, in * (1.45F - .42F * tip + flap) * out);
                set(leg, -.42F * out, 0, in * .1F * out);
                set(stand, .42F * out, 0, -in * .1F * out);
            }
            case ELECTRO_TRAIL -> {
                // Dragged along the floor behind, the line coming off its fingers; the other out ahead.
                float reach = move(age, -.6F, 2, Ease.SNAP), rest = move(age, 7, 12, Ease.SMOOTH);
                set(main, .3F * reach * (1 - rest), 0, -in * .75F * reach * (1 - rest));
                set(off, Mth.lerp(rest, -1.7F * reach, -.3F), 0, in * .3F * (1 - rest));
            }
            case ELECTRO_STEP, ELECTRO_FLASH -> {
                boolean back = pose == ArmPose.ELECTRO_FLASH;
                float flung = move(age, -.6F, ARRIVED, Ease.SNAP) * (1 - move(age, 4, 9, Ease.SMOOTH));
                set(main, (back ? -1.55F : .75F) * flung, in * (back ? .1F : 0) * flung, -in * (.1F + .4F * flung));
                set(off, (back ? -1.25F : -1.5F) * flung, 0, in * (.1F + (back ? .4F : .1F) * flung));
                set(leg, (back ? -.65F : -.35F) * flung, 0, 0);
                set(stand, (back ? -.4F : .45F) * flung, 0, 0);
            }

            case ELECTRO_AWAKEN -> {
                // Fists clenched to the chest, jittering harder as it climbs; then a V thrown up at the sky.
                float up = move(age, AWAKENED, AWAKENED + 2, Ease.SNAP), jitter = Mth.sin(age * 2.6F) * .06F * Beats.between(age, 0, AWAKENED) * (1 - up);
                set(main, Mth.lerp(up, -1.05F, -2.5F) + jitter, in * .82F * (1 - up), in * .55F * up);
                set(off, Mth.lerp(up, -1.05F, -2.5F) - jitter, -in * .82F * (1 - up), -in * .55F * up);
            }
            default -> { }
        }
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }

    // ---- First person

    /** Drawn back into its corner, palm turning up; and flat on the floor at the bottom of the view. */
    private static final FirstHand BACK = new FirstHand(.62F, -.68F, -.36F, -46, -22, 0), FLOOR = new FirstHand(.34F, -.72F, -.5F, -52, 14, 0);
    /** A line in it, hauled out to the side. */
    private static final FirstHand SPREAD = new FirstHand(.66F, -.42F, -.5F, -84, -26, 0);
    /** Palms facing over a gap. */
    private static final FirstHand GAP = new FirstHand(.24F, -.46F, -.44F, -72, 14, 0);

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        hand(pose, main, time, age).apply(stack, side);
    }

    private static FirstHand hand(ArmPose pose, boolean main, float time, float age) {
        double hum = .004 * Math.sin(time * 2.9);
        return switch (pose) {
            case ELECTRO_DRAW -> main ? FirstHand.LOW.to(BACK.by(hum, hum, 0), move(age, 0, DRAWN, Ease.SMOOTH))
                    : FirstHand.LOW.to(FirstHand.AHEAD.by(.06, -.04, .04), move(age, 0, DRAWN, Ease.SMOOTH));
            case ELECTRO_CAST -> main ? BACK.to(FirstHand.AHEAD, move(age, -.8F, ARRIVED, Ease.SNAP)).to(FirstHand.KICKED, move(age, 2.4F, 3.6F, Ease.SNAP) * (1 - move(age, 4, 8, Ease.SMOOTH))).to(FirstHand.LOW, move(age, 5, 11, Ease.SMOOTH))
                    : FirstHand.AHEAD.by(.06, -.04, .04).to(FirstHand.GONE, move(age, -.8F, ARRIVED, Ease.SNAP));
            case ELECTRO_STREAM -> main ? BACK.to(FirstHand.AHEAD.by(.02 + hum, .012 * Beats.wave(age, 10, 1), .03 * Beats.wave(age, 10, 1)), move(age, -.8F, ARRIVED, Ease.SNAP)) : FirstHand.LOW;
            case ELECTRO_CUP -> {
                if (!main) yield FirstHand.LOW.by(.02, 0, 0).to(FirstHand.GONE, move(age, COCKED, SLUNG, Ease.DRIVE));
                yield BACK.to(new FirstHand(.7F, -.42F, -.46F, -74, -24, 0), move(age, COCKED, (COCKED + SLUNG) / 2, Ease.SMOOTH)).to(FirstHand.AHEAD.by(0, -.02, -.02), move(age, (COCKED + SLUNG) / 2, SLUNG, Ease.DRIVE))
                        .to(FirstHand.LOW, move(age, SLUNG + 3, CUP_SETTLED, Ease.SMOOTH));
            }
            case ELECTRO_POINT -> main ? FirstHand.HIP.to(FirstHand.AHEAD.by(-.02, .02, 0), move(age, -.8F, 1.4F, Ease.SNAP)).to(FirstHand.AHEAD.by(0, .07, .06).turned(16, 0), Beats.jolt(age, 1.4F, 5) * move(age, 1.4F, 2.6F, Ease.SNAP)) : FirstHand.LOW;
            case ELECTRO_LANCE -> main ? FirstHand.AHEAD.to(FirstHand.KICKED, .7F * (1 - smooth(age / 6F))) : new FirstHand(.12F, -.52F, -.42F, -70, 36, 0);
            case ELECTRO_CALL -> main ? FirstHand.LOW.to(FirstHand.RAISED.by(-.16, -.06 + hum, -.06), move(age, 0, RAISED, Ease.SMOOTH)).to(FirstHand.AHEAD.by(0, -.03, 0), move(age, CALLED - 1, CALLED + 1, Ease.SNAP)).to(FirstHand.LOW, move(age, CALLED + 4, CALL_SETTLED, Ease.SMOOTH))
                    : FirstHand.LOW;
            case ELECTRO_JAB, ELECTRO_CROSS -> {
                if (main != (pose == ArmPose.ELECTRO_CROSS)) yield FirstHand.HIP.by(.02, .06, 0);
                yield FirstHand.HIP.by(-.02, .08, 0).to(FirstHand.AHEAD.by(-.06, .03, -.06), move(age, -.8F, ARRIVED, Ease.SNAP) * (1 - move(age, 3.2F, 7, Ease.SMOOTH)));
            }

            case ELECTRO_SHORT -> main ? FirstHand.RAISED.by(-.1, 0, 0).to(FLOOR, move(age, .4F, SHUT, Ease.DRIVE)).to(FirstHand.LOW, move(age, LIFTS, 16, Ease.SMOOTH)) : FirstHand.LOW.to(FirstHand.GONE, move(age, 0, SHUT, Ease.DRIVE)).to(FirstHand.LOW, move(age, LIFTS, 16, Ease.SMOOTH));
            case ELECTRO_GROUND -> main ? FirstHand.RAISED.by(-.1, 0, 0).to(FLOOR, move(age, DRIVE, DRIVEN, Ease.SNAP)).to(FirstHand.LOW, move(age, 9, 14, Ease.SMOOTH)) : FirstHand.WIDE;
            case ELECTRO_SLAM -> main ? FirstHand.HIP.to(FLOOR, move(age, -.4F, 2, Ease.DRIVE)).to(FirstHand.LOW, move(age, 10, 14, Ease.SMOOTH)) : FirstHand.LOW.to(FirstHand.GONE, move(age, 0, 2, Ease.DRIVE)).to(FirstHand.LOW, move(age, 10, 14, Ease.SMOOTH));
            case ELECTRO_CLAP -> FirstHand.HIP.to(FirstHand.WIDE.by(-.1, .16, 0), move(age, -.8F, .8F, Ease.SNAP)).to(FirstHand.AHEAD.by(-.12, .02, -.04).turned(0, 12), move(age, .8F, 2.4F, Ease.DRIVE)).to(FirstHand.LOW, move(age, 6, 12, Ease.SMOOTH));

            // The side that pulls is hauled in toward the crosshair; the other hangs back on its line.
            case ELECTRO_KEEP -> {
                float pull = Math.max(0, main ? tug(age) : -tug(age));
                yield (main ? FLOOR : FirstHand.GONE).to(SPREAD.by(-.1 * pull + hum, .02 * pull, -.08 * pull).turned(0, 14 * pull), move(age, -.4F, 4, Ease.SNAP));
            }
            case ELECTRO_DRINK -> {
                float one = move(age, 0, HAUL_ONE, Ease.DRIVE), two = move(age, HAUL_ONE, HAUL_TWO, Ease.DRIVE), three = move(age, HAUL_TWO, HAUL_THREE, Ease.DRIVE);
                float home = main ? Mth.clamp(one - two + three, 0, 1) : two;
                yield FirstHand.AHEAD.by(.02, -.02, 0).to(FirstHand.CHEST, home).to(FirstHand.WIDE, move(age, HAUL_THREE + 1, SWALLOWED, Ease.SNAP)).to(FirstHand.LOW, move(age, 19, 24, Ease.SMOOTH));
            }
            case ELECTRO_FEED -> FirstHand.HIP.to(FirstHand.AHEAD.by(.07 + hum, -.04, .02 * Beats.wave(age, 16, main ? 1 : -1)), move(age, 0, 4, Ease.DRIVE));
            case ELECTRO_FLASH_ON -> FirstHand.LOW.to(GAP.by(hum, hum, 0), move(age, -.8F, 2.5F, Ease.SNAP)).to(new FirstHand(.52F, -.4F, -.46F, -82, -12, 0).by(hum, 0, 0), move(age, STRUCK, APART, Ease.SNAP)).to(FirstHand.LOW, move(age, 17, 23, Ease.SMOOTH));
            case ELECTRO_COIL -> FirstHand.LOW.to(GAP.by(hum, .02 + hum, .02), move(age, 0, COILED, Ease.SMOOTH));
            case ELECTRO_RELEASE -> GAP.to(new FirstHand(.6F, -.28F, -.46F, -42, -20, 0), move(age, -.8F, ARRIVED, Ease.SNAP)).to(FirstHand.LOW, move(age, 5, 12, Ease.SMOOTH));
            case ELECTRO_JUMP -> GAP.by(-.02 + .03 * Beats.wave(age, 2.6F, main ? 1 : -1) * (1 - move(age, RUBBED - 1, RUBBED, Ease.SMOOTH)), 0, 0).to(FLOOR.by(-.08, .08, 0), move(age, RUBBED, JOLTED - 1, Ease.DRIVE))
                    .to(FirstHand.OPEN.by(.04, .04, .04), move(age, JOLTED, JOLTED + 1.5F, Ease.SNAP)).to(FirstHand.LOW, move(age, 13, 19, Ease.SMOOTH));
            case ELECTRO_OVERCHARGE -> FirstHand.LOW.to(FirstHand.CHEST.by(3 * hum, 3 * hum, 0), move(age, 0, FLOODED, Ease.SMOOTH)).to(FirstHand.WIDE.by(-.1, .1, 0), move(age, FLOODED, FLOODED + 3, Ease.SNAP));
            case ELECTRO_HAUL -> main ? FirstHand.HIP.to(FirstHand.AHEAD.by(-.04, .02, -.06), move(age, 0, 3, Ease.DRIVE)) : FirstHand.LOW;
            case ELECTRO_REEL -> main ? FirstHand.AHEAD.to(FirstHand.HIP.by(0, 0, .04), move(age, -.4F, 3, Ease.DRIVE)).to(FirstHand.LOW, move(age, 6, 11, Ease.SMOOTH)) : FirstHand.LOW.to(FirstHand.AHEAD.by(.1, -.08, .04), move(age, -.4F, 3, Ease.DRIVE) * (1 - move(age, 6, 11, Ease.SMOOTH)));

            case ELECTRO_RIDE -> FirstHand.AHEAD.by(-.06, .02, -.06).to(main ? FirstHand.GONE : FirstHand.LOW.by(-.02, .06, -.04), move(age, THIN, SLID, Ease.SMOOTH));
            case ELECTRO_BECOME -> FirstHand.LOW.to(FirstHand.CHEST.by(3 * hum, 3 * hum, 0), move(age, 0, 3.2F, Ease.SMOOTH)).to(main ? FirstHand.AHEAD : FirstHand.GONE, move(age, 3.4F, DRAWN + .6F, Ease.DRIVE));
            case ELECTRO_REFORM -> main ? FLOOR.to(FirstHand.LOW.by(.02 * Math.sin(age * 2.4) * (1 - move(age, 14, 19, Ease.SMOOTH)), .05, 0), move(age, 8, 14, Ease.SMOOTH)).to(FirstHand.LOW, move(age, 15, 20, Ease.SMOOTH))
                    : FirstHand.WIDE.to(FirstHand.LOW, move(age, 7, 13, Ease.SMOOTH));
            case ELECTRO_WIRE -> SPREAD.by(.02, .07 * (main ? -teeter(age) : teeter(age)) - .06, 0).turned(8, -8);
            case ELECTRO_TRAIL -> main ? FirstHand.LOW.to(FirstHand.GONE, move(age, -.6F, 1.6F, Ease.SNAP)).to(FirstHand.LOW, move(age, 7, 12, Ease.SMOOTH)) : FirstHand.LOW.to(FirstHand.AHEAD.by(.12, -.08, .02), move(age, -.6F, 2, Ease.SNAP) * (1 - move(age, 7, 12, Ease.SMOOTH)));
            case ELECTRO_STEP, ELECTRO_FLASH -> {
                float flung = move(age, -.6F, ARRIVED, Ease.SNAP) * (1 - move(age, 4, 9, Ease.SMOOTH));
                yield FirstHand.LOW.to(pose == ArmPose.ELECTRO_FLASH ? FirstHand.OPEN.by(.1, 0, 0) : main ? FirstHand.WIDE : FirstHand.AHEAD.by(.14, -.08, 0), flung);
            }
            case ELECTRO_AWAKEN -> {
                double jitter = Math.sin(age * 2.6) * .012 * Beats.between(age, 0, AWAKENED);
                yield FirstHand.CHEST.by(jitter, .02 + jitter, -.04).to(new FirstHand(.55F, -.15F, -.5F, -18, -18, 0).by(Math.sin(age * 2.1) * .006, 0, 0), move(age, AWAKENED, AWAKENED + 2, Ease.SNAP));
            }
            default -> FirstHand.LOW;
        };
    }

    private static float move(float age, float from, float to, Ease ease) { return Beats.move(age, from, to, ease); }
    private static float wave(float age, float period, float size) { return (float) Beats.wave(age, period, size); }
    private static float smooth(float k) { return Beats.ease(Ease.SMOOTH, Mth.clamp(k, 0, 1)); }

    private static void set(ModelPart arm, float x, float y, float z) {
        arm.xRot = x;
        arm.yRot = y;
        arm.zRot = z;
    }
}

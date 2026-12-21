package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.aurora.AuroraGeometry;
import com.jayptucker.heroesevolved.aurora.AuroraMotion;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * Aurora's arms on {@link AuroraMotion}'s beats, in third person ({@link #third}, from {@code PowerArmPoses}) and first
 * ({@link #first}, from {@code FirstPersonArmGeometry}), in {@link KineticPoses}' conventions: {@code main} casts and
 * {@code off} is the other; an arm swings outward with {@code -inward * k} (main) or {@code inward * k} (off). The jab,
 * cross, kick, sweep and backflip throw the shared arms and legs instead; only their bodies are Aurora's.
 */
public final class AuroraPoses {
    private AuroraPoses() {}

    public static boolean owns(ArmPose pose) {
        return switch (pose) {
            case AURORA_PULL, AURORA_REEL, AURORA_FLING, AURORA_KNEE, AURORA_PUSH, AURORA_SLIDE, AURORA_SLIDE_LEFT, AURORA_SLIDE_RIGHT,
                    AURORA_AIM, AURORA_STORM, AURORA_RING, AURORA_GATHER, AURORA_LEAP, AURORA_HOVER, AURORA_ANCHOR, AURORA_FIELD,
                    AURORA_DOME, AURORA_WHIP, AURORA_WHIP_BACK, AURORA_CRACK, AURORA_CAST, AURORA_SWING, AURORA_THROW, AURORA_SPIN,
                    AURORA_GUARD, AURORA_SLAM, AURORA_CALL, AURORA_AWAKEN -> true;
            default -> false;
        };
    }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float time, float aimX, float aimY,
                             ModelPart main, ModelPart off, float in) {
        float age = ClientArmPoseState.ageTicks(id);
        float hum = Mth.sin(time * .9F) * .02F;
        switch (pose) {
            case AURORA_PULL -> {
                // Reached at the iron and stretched to it; torn loose, the hand comes back past the hip and the other swings through.
                float reach = move(age, -.8F, AuroraMotion.REACHED, Ease.SNAP), tear = move(age, AuroraGeometry.PULL_TEAR - 1, AuroraMotion.TORN, Ease.SNAP);
                set(main, Mth.lerp(tear, Mth.lerp(reach, -.5F, aimX), -.35F) + hum * (1 - tear), aimY * (1 - tear), -in * .25F * tear);
                set(off, Mth.lerp(tear, .35F * reach, -1.2F), in * -.3F * tear, in * .3F);
            }
            case AURORA_REEL -> {
                // Hand over hand along the line.
                float grip = move(age, -.8F, 3, Ease.SNAP), wave = Mth.sin(age * Mth.TWO_PI / 14F) * .32F;
                set(main, Mth.lerp(grip, -.4F, aimX + .2F + wave), aimY, 0);
                set(off, Mth.lerp(grip, -.4F, aimX + .2F - wave), aimY - in * .2F, 0);
            }
            case AURORA_FLING -> {
                float whip = move(age, -.4F, AuroraMotion.ARRIVED, Ease.DRIVE), rest = move(age, 5, 10, Ease.SMOOTH);
                set(main, Mth.lerp(whip, -2.6F, aimX - .1F) + .35F * rest, aimY - in * .3F * (1 - whip), -in * .15F);
                set(off, .5F * whip, 0, in * .4F);
            }
            case AURORA_KNEE -> {
                // Both hands hauled down past the knee that comes up.
                float drive = move(age, 0, 2, Ease.DRIVE) * (1 - move(age, 7, 13, Ease.SMOOTH));
                set(main, Mth.lerp(drive, -.5F, -.15F), 0, -in * .35F * drive);
                set(off, Mth.lerp(drive, -.5F, -.15F), 0, in * .35F * drive);
                boolean right = main == model.rightArm;
                set(right ? model.rightLeg : model.leftLeg, -1.75F * drive, in * .1F * drive, 0);
                set(right ? model.leftLeg : model.rightLeg, .45F * drive, 0, 0);
            }
            case AURORA_PUSH, AURORA_LEAP -> {
                float shove = move(age, -.8F, AuroraMotion.ARRIVED, Ease.SNAP), rest = move(age, 6, 13, Ease.SMOOTH);
                if (pose == ArmPose.AURORA_LEAP) {
                    // Pressed at the ground under and behind; the wave does the rest.
                    set(main, Mth.lerp(shove, -.9F, .5F) - .3F * rest, 0, -in * (.35F + .3F * rest));
                    set(off, Mth.lerp(shove, -.9F, .5F) - .3F * rest, 0, in * (.35F + .3F * rest));
                } else {
                    set(main, Mth.lerp(shove, aimX + .7F, aimX - .05F) + .4F * rest, aimY - in * .12F, 0);
                    set(off, Mth.lerp(shove, aimX + .7F, aimX - .05F) + .4F * rest, aimY + in * .12F, 0);
                }
            }
            case AURORA_SLIDE, AURORA_SLIDE_LEFT, AURORA_SLIDE_RIGHT -> {
                // One hand trails on the field under it, the other out ahead for balance.
                float on = move(age, -.8F, 1.5F, Ease.SNAP) * (1 - move(age, 8, 12, Ease.SMOOTH));
                boolean mainTrails = pose != ArmPose.AURORA_SLIDE_LEFT;
                ModelPart trail = mainTrails ? main : off, lead = mainTrails ? off : main;
                float side = mainTrails ? -in : in;
                set(trail, .45F * on, 0, side * .7F * on);
                set(lead, -1.15F * on, side * -.5F * on, 0);
            }
            case AURORA_AIM -> {
                // Two palms, the slug hung between them: one behind to drive it, one ahead to guide it.
                float draw = move(age, 0, AuroraGeometry.DRIVER_CHARGE, Ease.SMOOTH);
                set(main, aimX + .15F * draw + hum, aimY + in * .1F, 0);
                set(off, aimX - .08F - hum, aimY - in * .42F, 0);
            }
            case AURORA_STORM, AURORA_AWAKEN -> {
                // Fists dragged in to the chest, then both thrown up wide under the lights.
                boolean wake = pose == ArmPose.AURORA_AWAKEN;
                float at = wake ? AuroraMotion.AWAKENED : 5, gather = move(age, 0, wake ? 10 : 3, Ease.SMOOTH), open = move(age, at, at + 2, Ease.SNAP);
                float shake = wake && age < at ? Mth.sin(time * 3.1F) * .05F * age / at : hum;
                set(main, Mth.lerp(open, -1 * gather, -2.45F) + shake, in * .8F * gather * (1 - open), in * .6F * open);
                set(off, Mth.lerp(open, -1 * gather, -2.45F) - shake, -in * .8F * gather * (1 - open), -in * .6F * open);
            }
            case AURORA_RING, AURORA_GATHER -> {
                // Crossed tight over the middle; the ring flings them out flat.
                boolean held = pose == ArmPose.AURORA_GATHER;
                float in2 = move(age, -.8F, 3, Ease.SMOOTH), open = held ? 0 : move(age, 2.5F, AuroraGeometry.REPULSE_FIRES, Ease.SNAP), rest = held ? 0 : move(age, 8, 13, Ease.SMOOTH);
                float shake = held ? Mth.sin(time * 2.8F) * .04F * Beats.between(age, 4, AuroraGeometry.REPULSE_FULL) : 0;
                set(main, Mth.lerp(open, -1.05F * in2, -.4F) + .2F * rest + shake, in * .85F * in2 * (1 - open), -in * 1.2F * open * (1 - .6F * rest));
                set(off, Mth.lerp(open, -.85F * in2, -.4F) + .2F * rest - shake, -in * .85F * in2 * (1 - open), in * 1.2F * open * (1 - .6F * rest));
            }
            case AURORA_HOVER -> {
                float sway = Mth.sin(time * .13F) * .08F;
                set(main, -.3F + sway, 0, -in * (.75F + sway));
                set(off, -.3F - sway, 0, in * (.75F - sway));
            }
            case AURORA_ANCHOR -> {
                // Both palms driven down at the ground it stands on.
                float down = move(age, -.5F, 2.5F, Ease.DRIVE);
                set(main, Mth.lerp(down, -2.2F, -.3F), 0, Mth.lerp(down, in * .4F, -in * .35F));
                set(off, Mth.lerp(down, -2.2F, -.3F), 0, Mth.lerp(down, -in * .4F, in * .35F));
            }
            case AURORA_FIELD, AURORA_GUARD -> {
                // One palm laid flat on it; the other arm trails for balance.
                float lay = move(age, -.8F, 4, Ease.SNAP);
                set(main, Mth.lerp(lay, -.5F, aimX) + hum, aimY, -in * .06F);
                set(off, .4F * lay, 0, in * .5F * lay);
            }
            case AURORA_DOME -> {
                // Pressed up and out against the inside of it, one higher than the other.
                float up = move(age, 0, AuroraGeometry.DOME_RISE, Ease.SNAP);
                set(main, Mth.lerp(up, -.7F, -2.05F) + hum, Mth.lerp(up, in * .6F, 0), in * .5F * up);
                set(off, Mth.lerp(up, -.7F, -1.55F) - hum, Mth.lerp(up, -in * .6F, in * .85F), 0);
            }
            case AURORA_WHIP, AURORA_CAST -> {
                // From behind the hip, out along the aim, the wrist last.
                float out = move(age, 0, AuroraMotion.OUT, Ease.DRIVE), rest = move(age, 9, 15, Ease.SMOOTH);
                boolean under = pose == ArmPose.AURORA_CAST;
                set(main, Mth.lerp(out, under ? .7F : -1.9F, aimX) + .5F * rest, aimY - in * (under ? .15F : .9F) * (1 - out), -in * .3F * (1 - out));
                set(off, Mth.lerp(out, -.8F, .35F), -in * .35F * (1 - out), in * .4F);
            }
            case AURORA_WHIP_BACK -> {
                float out = move(age, 0, AuroraMotion.OUT, Ease.DRIVE), rest = move(age, 6, 12, Ease.SMOOTH);
                set(main, -1.35F + .7F * rest, Mth.lerp(out, in * .95F, -in * .95F), 0);
                set(off, -.2F, 0, in * (.3F + .3F * out));
            }
            case AURORA_CRACK -> {
                float down = move(age, 0, AuroraMotion.OUT, Ease.DRIVE), rest = move(age, 6, 12, Ease.SMOOTH);
                set(main, Mth.lerp(down, -2.95F, -.85F) + .3F * rest, 0, -in * .1F);
                set(off, Mth.lerp(down, -1.2F, .55F), 0, in * .35F);
            }
            case AURORA_SWING -> {
                // Hung from the ribbon by one hand.
                set(main, -3 + hum * 2, in * .1F, in * .08F);
                set(off, .3F, 0, in * .55F);
            }
            case AURORA_THROW -> {
                float whip = move(age, 1, AuroraGeometry.VOLLEY_THROW, Ease.DRIVE), rest = move(age, 7, 12, Ease.SMOOTH);
                set(main, Mth.lerp(whip, .5F, aimX) + .5F * rest, aimY, -in * .7F * (1 - whip));
                set(off, Mth.lerp(whip, -1.2F, .3F), 0, in * .25F);
            }
            case AURORA_SPIN -> {
                // One hand out over the ring, stirring it.
                float stir = age * Mth.TWO_PI / 20F;
                set(main, -1.3F + Mth.sin(stir) * .18F, -in * (.45F + Mth.cos(stir) * .35F), 0);
                set(off, -.45F, 0, in * .7F);
            }
            case AURORA_SLAM -> {
                float down = move(age, AuroraMotion.RAISED - 1, AuroraMotion.SLAMMED, Ease.DRIVE), rest = move(age, 10, 16, Ease.SMOOTH);
                set(main, Mth.lerp(down, -2.95F, -.55F) + .2F * rest, 0, Mth.lerp(down, in * .25F, -in * .15F));
                set(off, Mth.lerp(down, -2.95F, -.55F) + .2F * rest, 0, Mth.lerp(down, -in * .25F, in * .15F));
            }
            case AURORA_CALL -> {
                // One hand up under the lights, the other low and open to the iron below.
                float up = move(age, 0, 5, Ease.SNAP);
                set(main, Mth.lerp(up, -.5F, -2.85F) + hum * 2, 0, in * .22F * up);
                set(off, Mth.lerp(up, -.4F, -.35F), 0, in * .95F * up);
            }
            default -> { }
        }
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        double hum = Math.sin(time * .9) * .006;
        hand(pose, main, time, age).by(0, hum, 0).apply(stack, side);
    }

    private static FirstHand hand(ArmPose pose, boolean main, float time, float age) {
        return switch (pose) {
            case AURORA_PULL -> {
                float tear = move(age, AuroraGeometry.PULL_TEAR - 1, AuroraMotion.TORN, Ease.SNAP), reach = move(age, -.8F, AuroraMotion.REACHED, Ease.SNAP);
                yield main ? FirstHand.CHEST.to(FirstHand.AHEAD.by(0, 0, -.08), reach).to(FirstHand.HIP.by(-.02, .08, .02), tear) : FirstHand.GONE;
            }
            case AURORA_REEL -> {
                float wave = Mth.sin(age * Mth.TWO_PI / 14F) * (main ? 1 : -1);
                yield FirstHand.AHEAD.by(.05, -.03 - .04 * wave, .14 * wave);
            }
            case AURORA_FLING -> main ? FirstHand.UP.to(FirstHand.AHEAD.by(.03, 0, -.08), move(age, -.4F, 1.5F, Ease.DRIVE)) : FirstHand.LOW;
            case AURORA_KNEE -> FirstHand.AHEAD.to(FirstHand.GONE, move(age, 0, 2.5F, Ease.DRIVE));
            case AURORA_PUSH -> FirstHand.CHEST.to(FirstHand.OPEN.by(-.1, 0, -.12), move(age, -.8F, 1.5F, Ease.SNAP));
            case AURORA_FIELD, AURORA_GUARD -> main ? FirstHand.CHEST.to(FirstHand.AHEAD, move(age, -.8F, 4, Ease.SNAP)) : FirstHand.GONE;
            case AURORA_DOME -> FirstHand.CHEST.to(main ? FirstHand.OPEN.by(.1, .06, 0).turned(-14, 0) : FirstHand.OPEN.by(.08, -.06, 0), move(age, 0, 6, Ease.SNAP));
            case AURORA_AIM -> main ? FirstHand.AHEAD.by(.06, -.04, .16 * Beats.between(age, 0, AuroraGeometry.DRIVER_CHARGE))
                    : FirstHand.AHEAD.by(.02, -.1, -.04).turned(0, 10);
            case AURORA_GATHER -> FirstHand.CHEST.by(0, .03 * Mth.sin(time * 2.8F) * Beats.between(age, 4, AuroraGeometry.REPULSE_FULL), 0);
            case AURORA_RING -> FirstHand.CHEST.to(FirstHand.WIDE, move(age, 2.5F, AuroraGeometry.REPULSE_FIRES + 1, Ease.SNAP));
            case AURORA_STORM -> FirstHand.CHEST.to(FirstHand.GONE, move(age, 4, 7, Ease.SNAP));
            case AURORA_AWAKEN -> FirstHand.GONE.to(FirstHand.CHEST.by(0, .02 * Mth.sin(time * 3.1F), 0), move(age, 0, 4, Ease.SNAP))
                    .to(FirstHand.GONE, move(age, AuroraMotion.AWAKENED, AuroraMotion.AWAKENED + 2, Ease.SNAP));
            case AURORA_WHIP, AURORA_CAST -> main ? FirstHand.HIP.by(.2, -.1, .1).to(FirstHand.AHEAD.by(0, 0, -.1), move(age, 0, AuroraMotion.OUT, Ease.DRIVE)) : FirstHand.GONE;
            case AURORA_WHIP_BACK -> main ? FirstHand.AHEAD.by(-.12, 0, 0).turned(0, 26).to(FirstHand.AHEAD.by(.16, 0, 0).turned(0, -28), move(age, 0, AuroraMotion.OUT, Ease.DRIVE)) : FirstHand.GONE;
            case AURORA_CRACK -> main ? FirstHand.UP.to(FirstHand.AHEAD.by(.04, -.12, 0).turned(14, 0), move(age, 0, AuroraMotion.OUT, Ease.DRIVE)) : FirstHand.GONE;
            case AURORA_SWING, AURORA_CALL -> main ? FirstHand.LOW.to(FirstHand.RAISED, move(age, 0, 4, Ease.SMOOTH)) : FirstHand.GONE;
            case AURORA_THROW -> main ? FirstHand.HIP.by(.1, -.05, .14).to(FirstHand.AHEAD.by(.02, 0, -.1), move(age, 1, AuroraGeometry.VOLLEY_THROW, Ease.DRIVE)) : FirstHand.LOW;
            case AURORA_SPIN -> {
                float stir = age * Mth.TWO_PI / 20F;
                yield main ? FirstHand.AHEAD.by(.12 + .06 * Mth.cos(stir), -.04 + .03 * Mth.sin(stir), 0).turned(0, -14 - 10 * Mth.cos(stir)) : FirstHand.GONE;
            }
            case AURORA_SLAM -> FirstHand.AHEAD.by(.1, .1, 0).turned(-40, 0).to(FirstHand.GONE, move(age, 1, AuroraMotion.SLAMMED, Ease.DRIVE));
            case AURORA_ANCHOR -> FirstHand.AHEAD.by(.14, -.06, 0).to(FirstHand.GONE, move(age, 0, 3, Ease.DRIVE));
            case AURORA_SLIDE, AURORA_SLIDE_LEFT, AURORA_SLIDE_RIGHT -> main == (pose != ArmPose.AURORA_SLIDE_LEFT) ? FirstHand.GONE : FirstHand.LOW.by(-.06, .06, 0);
            case AURORA_LEAP, AURORA_HOVER -> FirstHand.LOW;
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

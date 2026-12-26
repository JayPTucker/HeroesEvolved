package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.motion.BodyRig;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.sword.KatanaMotion;
import com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry;
import com.jayptucker.heroesevolved.worldwalking.WorldwalkingMotion;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.*;

/**
 * Worldwalking's arms on {@link WorldwalkingMotion}'s beats. A gesture that carries the blade takes its arms from the same
 * {@link KatanaMotion.Shape} as the wrist ({@link ShardBlade} draws the blade in it), so hand and edge never part. The rest
 * are the open hand's: the sword hand keeps the blade as Hiro's sword is carried ({@link #rest}) while the other reaches,
 * except where both are needed.
 */
public final class WorldwalkingPoses {
    /** How much of the look's pitch a cut follows. */
    private static final float PITCH = .65F;

    private WorldwalkingPoses() {}

    public static boolean owns(ArmPose pose) { return pose.name().startsWith("WW_"); }

    private static Quaternionf look(PlayerModel<?> model, ArmPose pose) {
        return switch (pose) {
            case WW_THROW -> new Quaternionf().rotateY(model.head.yRot).rotateX(model.head.xRot);
            case WW_WORLDCUT, WW_CHOOSE, WW_PLANT, WW_SWORD_OUT, WW_SWORD_BACK, WW_REND, WW_CUT_UNDER, WW_CUT_LOW, WW_DASH, WW_KEY, WW_KEY_HELD, WW_KEY_PULL -> new Quaternionf();
            default -> new Quaternionf().rotateX(model.head.xRot * PITCH);
        };
    }

    /**
     * The sword arm with the blade waiting in it: vanilla's own way of carrying a thing, which is how Hiro's sword is
     * carried, so ours points the same way as his. An empty hand is taken to it; one holding the hilt is there already.
     */
    static void rest(LivingEntity body, ModelPart main) {
        if (body != null && !body.getMainHandItem().isEmpty()) return;
        main.xRot = main.xRot * .5F - Mth.PI / 10;
        main.yRot = 0;
    }

    static float side(LivingEntity body) { return body.getMainArm() == HumanoidArm.RIGHT ? 1 : -1; }

    static void turn(ModelPart arm, Quaternionf to) {
        Vector3f angles = BodyRig.angles(to);
        arm.setRotation(angles.x, angles.y, angles.z);
    }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float time, float aimX, float aimY,
                             ModelPart main, ModelPart off, float in) {
        float age = ClientArmPoseState.ageTicks(id);
        LivingEntity body = Minecraft.getInstance().level != null && Minecraft.getInstance().level.getEntity(id) instanceof LivingEntity l ? l : null;
        if (WorldwalkingMotion.sword(pose)) {
            KatanaMotion.Shape shape = WorldwalkingMotion.shape(pose, age);
            // The model's own main hand: its shoulder is on the wearer's right, at -x.
            float side = main == model.rightArm ? 1 : -1;
            KatanaMotion.Frame frame = KatanaMotion.frame(shape, side, body == null || body.getOffhandItem().isEmpty());
            Quaternionf look = look(model, pose);
            turn(main, new Quaternionf(look).mul(frame.main()));
            turn(off, shape.grip() > 0 ? new Quaternionf().slerp(look, shape.grip()).mul(frame.off()) : frame.off());
            return;
        }
        float breath = Mth.sin(time * .22F) * .02F, strain = Mth.sin(time * 2.1F) * .02F;
        // The blade's hand unless a gesture below takes it.
        rest(body, main);
        switch (pose) {
            case WW_SHOVE -> {
                float drive = move(age, 0, SHOVE_AT, Ease.DRIVE), rest = move(age, 9, 14, Ease.SMOOTH);
                off(off, in, Mth.lerp(drive, aimX + .55F, aimX) + .9F * rest, .5F * (1 - drive), aimY, 0);
                main.xRot += .3F * drive * (1 - rest);
            }
            case WW_EXILE_HOLD -> {
                float close = move(age, 0, 4, Ease.SMOOTH);
                off(off, in, aimX + .12F * close + strain, .12F * close, aimY, 0);
            }
            case WW_EXILE_OUT -> {
                float throwing = move(age, 1.2F, 3.4F, Ease.DRIVE), rest = move(age, 8, 14, Ease.SMOOTH);
                off(off, in, -1.5F + .8F * rest, Mth.lerp(throwing, -1.25F, .75F) * (1 - rest), 0, 0);
            }
            case WW_EXILE_DOWN -> {
                float down = move(age, 1, 3, Ease.DRIVE), rest = move(age, 9, 14, Ease.SMOOTH);
                off(off, in, Mth.lerp(down, -2.85F, -.95F) + .3F * rest, .1F, 0, .1F);
            }
            case WW_CARRY -> {
                float reach = move(age, -.5F, 3, Ease.SNAP), cast = move(age, 4, 6.5F, Ease.DRIVE), rest = move(age, 9, 14, Ease.SMOOTH);
                off(off, in, Mth.lerp(cast, .95F * reach, -1.6F) + 1.1F * rest, 0, 0, .35F * (1 - cast));
            }
            case WW_CATCH -> {
                float set = move(age, -.6F, 2, Ease.SNAP);
                off(off, in, Mth.lerp(set, -.5F, aimX) + breath * .6F, .06F, aimY, 0);
            }
            case WW_RAISE -> {
                float lift = move(age, 1.5F, RISES, Ease.DRIVE), rest = move(age, 11, 17, Ease.SMOOTH);
                off(off, in, Mth.lerp(lift, -.55F, -2.75F) + 1.9F * rest, .15F * (1 - lift), 0, .2F * lift);
            }
            case WW_DRAW_OUT -> {
                float haul = Mth.sin(age * Mth.TWO_PI / 10) * Beats.settled(age, 3);
                off(off, in, -1.05F - .3F * move(age, 0, 4, Ease.SMOOTH) + .12F * haul + strain, .1F, 0, .1F);
            }
            case WW_HEAVE -> {
                float up = move(age, 0, 6, Ease.SMOOTH), cast = move(age, 9, 11.5F, Ease.DRIVE), rest = move(age, 15, 22, Ease.SMOOTH);
                float x = Mth.lerp(cast, Mth.lerp(up, -.75F, -2.95F), -1.15F) + .7F * rest;
                main(main, in, x + strain * up * (1 - cast), .12F, 0, .12F * up); off(off, in, x - strain * up * (1 - cast), .12F, 0, .12F * up);
            }
            case WW_CLAP -> {
                float open = move(age, 0, 3.5F, Ease.SMOOTH), shut = move(age, 3.5F, 6, Ease.DRIVE), rest = move(age, 10, 16, Ease.SMOOTH);
                float yaw = Mth.lerp(shut, -1.2F * open, .36F) * (1 - rest), x = -1.48F + .9F * rest;
                main(main, in, x, yaw, 0, 0); off(off, in, x, yaw, 0, 0);
            }
            case WW_WALK_IN -> {
                float hold = move(age, 0, 2, Ease.SMOOTH), open = move(age, 2, WALK_OPENS, Ease.SNAP), rest = move(age, 9, 14, Ease.SMOOTH);
                float x = Mth.lerp(open, -1.35F * hold, -1.05F) + .8F * rest, yaw = Mth.lerp(open, .5F * hold, -.95F) * (1 - rest);
                main(main, in, x, yaw, 0, .15F * open); off(off, in, x, yaw, 0, .15F * open);
            }
            case WW_WALK_OUT -> {
                float rest = move(age, 1, 10, Ease.SMOOTH);
                main(main, in, Mth.lerp(rest, -1.1F, -.15F), 0, 0, .3F * (1 - rest)); off(off, in, Mth.lerp(rest, .5F, -.15F), 0, 0, .3F * (1 - rest));
            }
            case WW_HAND -> {
                float reach = move(age, 0, 4, Ease.SNAP), pull = move(age, 5, 11, Ease.SMOOTH), rest = move(age, 14, 20, Ease.SMOOTH);
                off(off, in, Mth.lerp(pull, Mth.lerp(reach, -.6F, aimX), -.95F) + .7F * rest, .15F * pull, aimY * (1 - pull), 0);
            }
            case WW_STEP -> {
                float rest = move(age, 3, 11, Ease.SMOOTH);
                off(off, in, Mth.lerp(rest, -1.5F, -.2F), .7F * (1 - rest), 0, .1F);
            }
            case WW_SHEATHE -> {
                float open = move(age, -.5F, 2, Ease.SNAP), shut = move(age, HOME_TICKS - .5F, HOME_TICKS + 1.5F, Ease.SNAP), rest = move(age, 11, 16, Ease.SMOOTH);
                main(main, in, Mth.lerp(shut, Mth.lerp(open, -.5F, aimX), .35F) - .3F * rest, 0, aimY * (1 - shut), .12F * shut);
                off(off, in, -.35F * (1 - rest), 0, 0, .3F * open * (1 - rest));
            }
            case WW_SHEATHE_ON -> {
                float cast = move(age, .4F, 3, Ease.DRIVE), rest = move(age, 7, 13, Ease.SMOOTH);
                main(main, in, Mth.lerp(cast, -2.6F, aimX) + .8F * rest, 0, aimY * cast, .1F);
                off(off, in, Mth.lerp(cast, -1.1F, .45F) * (1 - rest), 0, 0, .3F);
            }
            case WW_SHEATHE_ONE -> {
                float call = move(age, 0, 4, Ease.SNAP), rest = move(age, 7, 12, Ease.SMOOTH);
                main(main, in, Mth.lerp(call, aimX, -.95F) + .7F * rest, .45F * call * (1 - rest), aimY * (1 - call), 0);
                off(off, in, -.2F, 0, 0, .15F);
            }
            case WW_SHEATHE_HANG -> {
                float up = move(age, 0, 5, Ease.SMOOTH);
                main(main, in, Mth.lerp(up, aimX, -2.55F) + breath * 2, 0, aimY * (1 - up), .22F * up);
                off(off, in, -.3F - breath, 0, 0, .35F * up);
            }
            case WW_LEAP -> {
                float up = move(age, 0, 2.5F, Ease.SNAP), rest = move(age, 5, 14, Ease.SMOOTH);
                main(main, in, Mth.lerp(up, .7F, -.5F) * (1 - rest), 0, 0, .75F * up * (1 - rest)); off(off, in, Mth.lerp(up, .7F, -.9F) * (1 - rest), 0, 0, .55F * up * (1 - rest));
            }
            case WW_BROKEN -> {
                float flung = 1 - move(age, 3, 7, Ease.DRIVE), up = move(age, 18, 26, Ease.SMOOTH);
                main(main, in, Mth.lerp(flung, -1.15F, -.3F) * (1 - .8F * up) + strain * (1 - up), .1F * (1 - flung), 0, 1.35F * flung);
                off(off, in, Mth.lerp(flung, -.75F, .3F) * (1 - .8F * up), .55F * (1 - flung) * (1 - up), 0, 1.1F * flung);
            }
            case WW_SKIP -> {
                float press = move(age, -.5F, 2, Ease.SNAP), open = move(age, 5.5F, 7.5F, Ease.SNAP), rest = move(age, 11, 16, Ease.SMOOTH);
                main(main, in, Mth.lerp(open, -1.02F * press, -.5F) * (1 - rest), Mth.lerp(open, .92F * press, 0), 0, .85F * open * (1 - rest));
                off(off, in, Mth.lerp(open, -.5F, -.35F) * (1 - rest), 0, 0, Mth.lerp(open, .1F, .8F) * (1 - rest));
            }
            case WW_SHATTERPOINT -> {
                float shut = move(age, -.5F, 3, Ease.SNAP), open = move(age, 3, 5.5F, Ease.SNAP), rest = move(age, 15, 24, Ease.SMOOTH);
                main(main, in, Mth.lerp(open, -1.2F * shut, -.55F) * (1 - rest) - strain * (1 - open), .85F * shut * (1 - open), 0, 1.3F * open * (1 - rest));
                off(off, in, Mth.lerp(open, -1.0F * shut, -.4F) * (1 - rest) + strain * (1 - open), .85F * shut * (1 - open), 0, 1.2F * open * (1 - rest));
            }
            case WW_CAGE -> {
                float open = move(age, 1, 4, Ease.SNAP), slam = move(age, CAGE_SLAMS - 2, CAGE_SLAMS, Ease.DRIVE), rest = move(age, CAGE_SLAMS + 6, CAGE_SLAMS + 14, Ease.SMOOTH);
                float turn = Mth.sin(age * .5F) * .22F * open * (1 - slam);
                main(main, in, Mth.lerp(slam, -.9F, -1.35F) * open - turn + .9F * rest, .75F * slam * (1 - rest), 0, 1.15F * open * (1 - slam));
                off(off, in, Mth.lerp(slam, -.9F, -1.2F) * open + turn + .9F * rest, .75F * slam * (1 - rest), 0, 1.05F * open * (1 - slam));
            }
            case WW_SELF -> {
                float reach = move(age, 0, 5, Ease.SMOOTH), rest = move(age, 15, 24, Ease.SMOOTH);
                off(off, in, -1.15F * reach * (1 - rest) + breath, -.8F * reach * (1 - rest), 0, .1F);
            }
            case WW_DOORS -> {
                float up = move(age, 2, 6, Ease.SNAP), end = move(age, DOORS_END - 2, DOORS_END, Ease.DRIVE), rest = move(age, DOORS_END + 6, DOORS_END + 14, Ease.SMOOTH);
                float beat = age > DOORS_OPEN && age < DOORS_END - 3 ? Mth.sin((age - DOORS_OPEN) * Mth.TWO_PI / (2 * DOORS_STEP)) : 0;
                main(main, in, Mth.lerp(end, Mth.lerp(up, -.4F, -2.1F) + .35F * beat, -.55F) * (1 - rest), .45F * beat * up, 0, .15F * up);
                off(off, in, -.45F * up - .2F * beat, 0, 0, .7F * up * (1 - end));
            }
            case WW_CIRCLE -> {
                float rise = move(age, 0, 8, Ease.SMOOTH), rest = move(age, 18, 26, Ease.SMOOTH);
                main(main, in, Mth.lerp(rise, -.5F, -1.5F) * (1 - rest) + breath, -.7F * rise * (1 - rest), 0, .35F * rise * (1 - rest));
                off(off, in, Mth.lerp(rise, -.5F, -1.5F) * (1 - rest) - breath, -.7F * rise * (1 - rest), 0, .35F * rise * (1 - rest));
            }
            case WW_CROSSROADS -> {
                float grip = move(age, 0, 6, Ease.SMOOTH), pull = move(age, 8, 16, Ease.DRIVE), rest = move(age, 22, 30, Ease.SMOOTH);
                float yaw = Mth.lerp(pull, .32F * grip, -1.15F) * (1 - rest), x = -1.5F * grip * (1 - rest);
                main(main, in, x + strain * (1 - rest), yaw, 0, 0); off(off, in, x - strain * (1 - rest), yaw, 0, 0);
            }
            case WW_POCKET -> {
                float reach = move(age, 0, 4, Ease.SMOOTH), rest = move(age, 9, 14, Ease.SMOOTH);
                off(off, in, -1.0F * reach * (1 - rest), .3F * reach * (1 - rest), 0, 0);
            }
            case WW_AWAKEN -> {
                float at = WorldwalkingMotion.AWAKENED, on = at + WAKE_ON, goes = at + WAKE_GOES, shuts = at + WAKE_SHUTS;
                // On the heart; hanging, as the steel is drawn up out of it; flung open by the cut; one hand out toward home, further the nearer it is; thrown off it as it shuts; and back to the heart.
                float clutch = move(age, 0, 3, Ease.SNAP) * (1 - move(age, WAKE_OUT, WAKE_OUT + 3, Ease.DRIVE)), hang = move(age, WAKE_OUT, WAKE_OUT + 6, Ease.SMOOTH) * (1 - move(age, at - 1, at + 1.5F, Ease.SNAP));
                float open = move(age, at - 1, at + 1.5F, Ease.SNAP) * (1 - move(age, at + 3, at + 9, Ease.SMOOTH));
                float reach = (.72F * move(age, goes - 1, goes + 10, Ease.SMOOTH) + .28F * move(age, shuts - 12, shuts - 1, Ease.SMOOTH)) * (1 - move(age, shuts - .25F, shuts + 1.5F, Ease.SNAP));
                float thrown = move(age, shuts - .25F, shuts + 1.5F, Ease.SNAP) * (1 - .35F * move(age, shuts + 2, shuts + 7, Ease.SMOOTH)) * (1 - move(age, on - .5F, on + 2, Ease.SNAP)), back = move(age, on - .5F, on + 2, Ease.SNAP), rest = move(age, on + 8, on + WAKE_SETTLES, Ease.SMOOTH);
                main(main, in, -1.05F * clutch + .5F * hang - .45F * open - .3F * back * (1 - rest), .95F * clutch + .25F * back * (1 - rest), 0, .22F * hang + 1.35F * open + .85F * thrown);
                off(off, in, -.55F * clutch + .62F * hang - .3F * open - (1.5F + breath) * reach - 2.1F * thrown - 1.05F * back * (1 - rest), .5F * clutch + .95F * back * (1 - rest) - .1F * reach - .5F * thrown, 0, .3F * hang + 1.25F * open);
            }
            default -> { }
        }
    }

    /** The sword arm: raised ({@code x}, negative ahead and up), turned in across the body, turned with the look, and held off the side. */
    private static void main(ModelPart arm, float in, float x, float across, float look, float out) { arm.setRotation(x, look + in * across, -in * out); }
    private static void off(ModelPart arm, float in, float x, float across, float look, float out) { arm.setRotation(x, look - in * across, in * out); }

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        hand(pose, main, time, age).by(0, Math.sin(time * .22) * .005, 0).apply(stack, side);
    }

    private static final FirstHand HEART = FirstHand.CHEST.by(-.04, .02, .02);

    private static FirstHand hand(ArmPose pose, boolean main, float time, float age) {
        float strain = Mth.sin(time * 2.1F) * .004F;
        return switch (pose) {
            case WW_SHOVE -> main ? FirstHand.LOW : FirstHand.HIP.to(FirstHand.AHEAD.by(-.02, .02, -.08), move(age, 0, SHOVE_AT, Ease.DRIVE)).to(FirstHand.LOW, move(age, 9, 14, Ease.SMOOTH));
            case WW_EXILE_HOLD -> main ? FirstHand.LOW : FirstHand.AHEAD.by(-.02 + strain, .02, -.08).to(FirstHand.AHEAD.by(.02 + strain, .04, .04), move(age, 0, 4, Ease.SMOOTH));
            case WW_EXILE_OUT -> main ? FirstHand.LOW : FirstHand.AHEAD.by(.26, .02, .1).turned(0, -34).to(FirstHand.AHEAD.by(-.18, .02, -.06).turned(0, 26), move(age, 1.2F, 3.4F, Ease.DRIVE)).to(FirstHand.LOW, move(age, 8, 14, Ease.SMOOTH));
            case WW_EXILE_DOWN -> main ? FirstHand.LOW : FirstHand.RAISED.to(FirstHand.AHEAD.by(0, -.16, 0).turned(26, 0), move(age, 1, 3, Ease.DRIVE)).to(FirstHand.LOW, move(age, 9, 14, Ease.SMOOTH));
            case WW_CARRY -> main ? FirstHand.LOW : FirstHand.GONE.to(FirstHand.AHEAD.by(0, .04, -.06), move(age, 4, 6.5F, Ease.DRIVE)).to(FirstHand.LOW, move(age, 9, 14, Ease.SMOOTH));
            case WW_CATCH -> main ? FirstHand.LOW : FirstHand.LOW.to(FirstHand.AHEAD.by(-.04, .03, .02), move(age, -.6F, 2, Ease.SNAP));
            case WW_RAISE -> main ? FirstHand.LOW : FirstHand.LOW.to(FirstHand.RAISED.by(.1, -.2, -.14), move(age, 1.5F, RISES, Ease.DRIVE)).to(FirstHand.LOW, move(age, 11, 17, Ease.SMOOTH));
            case WW_DRAW_OUT -> main ? FirstHand.LOW : FirstHand.AHEAD.by(.04, -.08 + .03 * Math.sin(age * Mth.TWO_PI / 10), .04).turned(10, 0);
            case WW_HEAVE -> FirstHand.LOW.to(FirstHand.RAISED.by(.08 + strain, -.14, -.12), move(age, 0, 6, Ease.SMOOTH)).to(FirstHand.AHEAD.by(.02, -.04, -.06), move(age, 9, 11.5F, Ease.DRIVE)).to(FirstHand.LOW, move(age, 15, 22, Ease.SMOOTH));
            case WW_CLAP -> FirstHand.OPEN.to(FirstHand.WIDE, move(age, 0, 3.5F, Ease.SMOOTH)).to(FirstHand.AHEAD.by(-.16, -.02, 0).turned(0, 14), move(age, 3.5F, 6, Ease.DRIVE)).to(FirstHand.LOW, move(age, 10, 16, Ease.SMOOTH));
            case WW_WALK_IN -> FirstHand.CHEST.to(FirstHand.OPEN.by(-.12, 0, 0), move(age, 0, 2, Ease.SMOOTH)).to(FirstHand.WIDE, move(age, 2, WALK_OPENS, Ease.SNAP));
            case WW_HAND -> main ? FirstHand.LOW : FirstHand.LOW.to(FirstHand.AHEAD.by(0, .02, -.08), move(age, 0, 4, Ease.SNAP)).to(FirstHand.CHEST, move(age, 5, 11, Ease.SMOOTH)).to(FirstHand.LOW, move(age, 14, 20, Ease.SMOOTH));
            case WW_STEP -> FirstHand.GONE.to(FirstHand.LOW, move(age, 4, 11, Ease.SMOOTH));
            case WW_SHEATHE -> main ? FirstHand.LOW.to(FirstHand.OPEN.by(-.08, .04, -.04), move(age, -.5F, 2, Ease.SNAP)).to(FirstHand.HIP, move(age, HOME_TICKS - .5F, HOME_TICKS + 1.5F, Ease.SNAP)).to(FirstHand.LOW, move(age, 11, 16, Ease.SMOOTH)) : FirstHand.GONE;
            case WW_SHEATHE_ON -> main ? FirstHand.UP.to(FirstHand.AHEAD.by(.02, 0, -.08), move(age, .4F, 3, Ease.DRIVE)).to(FirstHand.LOW, move(age, 7, 13, Ease.SMOOTH)) : FirstHand.GONE;
            case WW_SHEATHE_ONE -> main ? FirstHand.AHEAD.to(FirstHand.CHEST.by(.04, .1, 0), move(age, 0, 4, Ease.SNAP)).to(FirstHand.LOW, move(age, 7, 12, Ease.SMOOTH)) : FirstHand.GONE;
            case WW_SHEATHE_HANG -> main ? FirstHand.AHEAD.to(FirstHand.RAISED, move(age, 0, 5, Ease.SMOOTH)) : FirstHand.GONE;
            case WW_LEAP -> FirstHand.GONE.to(FirstHand.WIDE.by(-.06, .06, 0), move(age, 0, 2.5F, Ease.SNAP)).to(FirstHand.LOW, move(age, 5, 14, Ease.SMOOTH));
            case WW_BROKEN -> FirstHand.WIDE.to(FirstHand.AHEAD.by(.1, -.2, .06).turned(34, 0), move(age, 3, 7, Ease.DRIVE)).to(FirstHand.LOW, move(age, 18, 26, Ease.SMOOTH));
            case WW_SKIP -> main ? HEART.to(FirstHand.WIDE, move(age, 5.5F, 7.5F, Ease.SNAP)) : FirstHand.LOW.to(FirstHand.WIDE, move(age, 5.5F, 7.5F, Ease.SNAP));
            case WW_SHATTERPOINT -> HEART.by(strain, 0, 0).to(FirstHand.WIDE, move(age, 3, 5.5F, Ease.SNAP));
            case WW_CAGE -> FirstHand.CHEST.to(FirstHand.OPEN.by(.14 + .04 * Math.sin(age * .5), 0, 0).turned(0, -14), move(age, 1, 4, Ease.SNAP))
                    .to(FirstHand.CHEST.by(-.02, .12, -.1), move(age, CAGE_SLAMS - 2, CAGE_SLAMS, Ease.DRIVE)).to(FirstHand.LOW, move(age, CAGE_SLAMS + 6, CAGE_SLAMS + 14, Ease.SMOOTH));
            case WW_SELF -> main ? FirstHand.LOW : FirstHand.LOW.to(FirstHand.OPEN.by(.12, -.02, 0).turned(0, -22), move(age, 0, 5, Ease.SMOOTH)).to(FirstHand.LOW, move(age, 15, 24, Ease.SMOOTH));
            case WW_DOORS -> main ? FirstHand.LOW.to(FirstHand.RAISED.by(age > DOORS_OPEN ? .05 * Math.sin((age - DOORS_OPEN) * Mth.TWO_PI / (2 * DOORS_STEP)) : 0, 0, 0), move(age, 2, 6, Ease.SNAP))
                    .to(FirstHand.AHEAD.by(0, -.1, 0), move(age, DOORS_END - 2, DOORS_END, Ease.DRIVE)).to(FirstHand.LOW, move(age, DOORS_END + 6, DOORS_END + 14, Ease.SMOOTH)) : FirstHand.LOW;
            case WW_CIRCLE -> FirstHand.LOW.to(FirstHand.OPEN.by(.14, .02, 0).turned(0, -16), move(age, 0, 8, Ease.SMOOTH)).to(FirstHand.LOW, move(age, 18, 26, Ease.SMOOTH));
            case WW_CROSSROADS -> FirstHand.LOW.to(FirstHand.AHEAD.by(-.16 + strain, 0, -.02).turned(0, 10), move(age, 0, 6, Ease.SMOOTH)).to(FirstHand.WIDE.by(-.1, .1, 0), move(age, 8, 16, Ease.DRIVE));
            case WW_POCKET -> main ? FirstHand.LOW : FirstHand.LOW.to(FirstHand.AHEAD.by(-.08, -.08, 0).turned(8, 12), move(age, 0, 4, Ease.SMOOTH)).to(FirstHand.LOW, move(age, 9, 14, Ease.SMOOTH));
            case WW_AWAKEN -> {
                float at = WorldwalkingMotion.AWAKENED, on = at + WAKE_ON, goes = at + WAKE_GOES, shuts = at + WAKE_SHUTS;
                FirstHand hand = (main ? FirstHand.GONE.to(HEART, move(age, 0, 3, Ease.SNAP)) : FirstHand.LOW).to(FirstHand.GONE, move(age, WAKE_OUT, WAKE_OUT + 4, Ease.DRIVE))
                        .to(FirstHand.WIDE, move(age, at - 1, at + 1.5F, Ease.SNAP)).to(FirstHand.GONE, move(age, at + 3, at + 9, Ease.SMOOTH));
                yield main ? hand.to(FirstHand.LOW, move(age, on, on + 6, Ease.SMOOTH))
                        : hand.to(FirstHand.AHEAD, move(age, goes - 1, goes + 10, Ease.SMOOTH)).to(FirstHand.AHEAD.by(-.08, .06, -.14), move(age, shuts - 12, shuts - 1, Ease.SMOOTH))
                        .to(FirstHand.WIDE.by(0, .12, .06), move(age, shuts - .25F, shuts + 1.5F, Ease.SNAP)).to(HEART, move(age, on - .5F, on + 2, Ease.SNAP)).to(FirstHand.LOW, move(age, on + 8, on + WAKE_SETTLES, Ease.SMOOTH));
            }
            default -> FirstHand.LOW;
        };
    }

    private static float move(float age, float from, float to, Ease ease) { return Beats.move(age, from, to, ease); }
}

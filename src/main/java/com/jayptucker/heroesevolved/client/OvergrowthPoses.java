package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

import static com.jayptucker.heroesevolved.overgrowth.OvergrowthMotion.*;

/**
 * Overgrowth's arms on {@link com.jayptucker.heroesevolved.overgrowth.OvergrowthMotion}'s beats: the arm always a little
 * after the shoulder that carries it, so the hand is the last thing to arrive, as the tip of a branch is.
 */
public final class OvergrowthPoses {
    private OvergrowthPoses() {}

    public static boolean owns(ArmPose pose) { return pose.name().startsWith("OG_"); }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float time, float aimX, float aimY,
                             ModelPart main, ModelPart off, float in) {
        float age = ClientArmPoseState.ageTicks(id), breath = Mth.sin(time * .16F) * .035F, strain = Mth.sin(time * 2.1F) * .02F;
        switch (pose) {
            // ---- The sow
            case OG_SOW -> {
                float back = move(age, -.8F, 3, Ease.SNAP);
                main(main, in, .52F * back, .1F, 0, .12F); off(off, in, -.5F * back, .25F, 0, .1F);
            }
            case OG_FEED -> {
                float up = move(age, 0, 7, Ease.SMOOTH);
                main(main, in, Mth.lerp(up, .45F, -.92F) + strain * .6F, .28F * up, 0, .1F); off(off, in, Mth.lerp(up, -.5F, -1.02F), .5F * up, 0, 0);
            }
            case OG_SOW_THROW -> {
                float swing = move(age, -.2F, SOWN + .6F, Ease.DRIVE), high = move(age, SOWN + .6F, 5.5F, Ease.SNAP), rest = move(age, 6.5F, SOW_REST, Ease.SMOOTH);
                main(main, in, Mth.lerp(swing, .75F, -1.05F) - .62F * high + 1.4F * rest, .06F * swing, aimY * swing * (1 - rest), .08F);
                off(off, in, Mth.lerp(swing, -.6F, .5F) * (1 - rest), 0, 0, .16F);
            }
            case OG_SCATTER -> {
                float open = move(age, 2.4F, 5.4F, Ease.DRIVE), rest = move(age, 9, 16, Ease.SMOOTH);
                float x = Mth.lerp(open, -1.05F, -.85F) * (1 - rest), yaw = Mth.lerp(open, .62F, -1.05F) * (1 - rest);
                main(main, in, x, yaw, 0, .3F * open * (1 - rest)); off(off, in, x, yaw, 0, .3F * open * (1 - rest));
            }
            case OG_SHAKE -> {
                // Low behind the hips and never up behind the back: what comes off falls at their heels.
                float on = move(age, -.4F, 2, Ease.SNAP) * (1 - move(age, 17, 23, Ease.SMOOTH)), flick = Mth.sin(age * 2.3F) * .2F * on;
                main(main, in, .52F * on + flick, 0, 0, .46F * on); off(off, in, .52F * on - flick, 0, 0, .46F * on);
            }
            case OG_SLAP -> {
                float round = move(age, 0, 2, Ease.DRIVE), rest = move(age, 6, 11, Ease.SMOOTH);
                main(main, in, -1.42F * (1 - .85F * rest), Mth.lerp(round, -1.1F, .62F) * (1 - rest), 0, 0); off(off, in, .35F * round * (1 - rest), 0, 0, .3F * (1 - rest));
            }
            case OG_PRESS -> {
                float down = move(age, 0, 3, Ease.SNAP), pat = move(age, 6, 7.5F, Ease.DRIVE) - move(age, 3, 6, Ease.SMOOTH), rest = move(age, 9, 13, Ease.SMOOTH);
                main(main, in, Mth.lerp(down, -.7F, -.14F) + .1F * pat, 0, 0, 0); off(off, in, Mth.lerp(down, -.4F, -.75F) * (1 - rest), .5F * down * (1 - rest), 0, 0);
            }
            case OG_MAST -> {
                float up = move(age, 3.4F, 7.4F, Ease.DRIVE), rest = move(age, 12, 19, Ease.SMOOTH);
                float x = Mth.lerp(up, -.7F, -2.35F) * (1 - rest), yaw = .5F * (1 - up);
                main(main, in, x, yaw, 0, -.6F * up * (1 - rest)); off(off, in, x, yaw, 0, -.6F * up * (1 - rest));
            }
            // ---- The reach
            case OG_REACH -> {
                float out = move(age, -.6F, REACHED + .6F, Ease.SMOOTH), in_ = move(age, GRIPPED, HAULED, Ease.SNAP), rest = move(age, 11, 16, Ease.SMOOTH);
                main(main, in, Mth.lerp(in_, Mth.lerp(out, -.55F, aimX), -.95F) + .75F * rest, Mth.lerp(in_, .3F * (1 - out), .22F) * (1 - rest), aimY * out * (1 - in_), 0);
                off(off, in, Mth.lerp(out, -.2F, .55F) * (1 - in_) - .5F * in_ * (1 - rest), .2F * in_ * (1 - rest), 0, .2F * out * (1 - rest));
            }
            case OG_HAUL -> {
                float a = move(age, 0, 5, Ease.DRIVE) - move(age, 5, 9, Ease.SMOOTH) + move(age, 9, 14, Ease.DRIVE), rest = move(age, 17, 23, Ease.SMOOTH);
                main(main, in, Mth.lerp(a, aimX, -.7F) + .5F * rest, .25F * a * (1 - rest), aimY * (1 - a), .12F * a); off(off, in, Mth.lerp(1 - a, aimX, -.85F) + .6F * rest, .3F * (1 - a) * (1 - rest), aimY * a, 0);
            }
            case OG_COIL -> {
                float take = move(age, -.8F, 2, Ease.SNAP);
                main(main, in, Mth.lerp(take, -1.6F, Math.min(aimX - .5F, -2.3F)) + breath, .08F, aimY * .6F, 0); off(off, in, .25F * take, 0, 0, .3F * take);
            }
            case OG_TRIP -> {
                float cast = move(age, .3F, 3, Ease.DRIVE), rest = move(age, 8, 15, Ease.SMOOTH);
                main(main, in, Mth.lerp(cast, .7F, -.62F) * (1 - rest), Mth.lerp(cast, -.2F, .1F), 0, .1F); off(off, in, Mth.lerp(cast, -.5F, .2F) * (1 - rest), 0, 0, .5F * cast * (1 - rest));
            }
            case OG_BEND_DOWN -> {
                float hang = move(age, 3, 8, Ease.DRIVE), rest = move(age, 12, 17, Ease.SMOOTH);
                float x = Mth.lerp(hang, -2.5F, -.34F) * (1 - .6F * rest) + strain * (1 - rest);
                main(main, in, x, .16F * (1 - rest), 0, 0); off(off, in, x + .06F, .16F * (1 - rest), 0, 0);
            }
            case OG_WRAP -> {
                float wind = move(age, .4F, 3.4F, Ease.DRIVE), rest = move(age, 8, 13, Ease.SMOOTH);
                main(main, in, Mth.lerp(wind, aimX, -.72F) * (1 - .7F * rest), Mth.lerp(wind, -.2F, .75F) * (1 - rest), aimY * (1 - wind), 0);
                off(off, in, -.35F * wind * (1 - rest), .3F * wind * (1 - rest), 0, .2F);
            }
            case OG_KNOT -> {
                float drag = move(age, 0, 5, Ease.DRIVE), cross = move(age, 5, 9, Ease.SMOOTH), tight = move(age, 9.4F, 12.4F, Ease.DRIVE), rest = move(age, 16, 22, Ease.SMOOTH);
                float yaw = Mth.lerp(tight, Mth.lerp(drag, -1.15F, .3F) + .42F * cross, -.75F) * (1 - rest), x = Mth.lerp(tight, -1.35F, -.95F) * (1 - .8F * rest);
                main(main, in, x - .22F * cross * (1 - tight), yaw, 0, 0); off(off, in, x + .22F * cross * (1 - tight), yaw, 0, 0);
            }
            case OG_STEP_ON -> {
                float set = move(age, -.4F, 4, Ease.SNAP), rest = move(age, 9, 14, Ease.SMOOTH);
                main(main, in, -.35F * set, -.6F * set * (1 - .5F * rest), 0, .75F * set * (1 - .4F * rest)); off(off, in, -.7F * set * (1 - rest), -.35F * set, 0, .55F * set * (1 - .4F * rest));
            }
            // ---- The bend
            case OG_RAISE -> {
                float up = move(age, 2.5F, 7.6F, Ease.DRIVE), rest = move(age, 11, 17, Ease.SMOOTH);
                main(main, in, Mth.lerp(up, -.1F, -2.45F) * (1 - rest), .18F * (1 - up), 0, -.12F * up * (1 - rest)); off(off, in, Mth.lerp(up, -.55F, .3F) * (1 - rest), 0, 0, .25F);
            }
            case OG_TRAIL -> {
                float back = move(age, 0, 4.4F, Ease.SNAP), rest = move(age, 17, 23, Ease.SMOOTH);
                main(main, in, Mth.lerp(back, -1.0F, .75F) * (1 - rest) + breath * back, 0, 0, .55F * back * (1 - rest)); off(off, in, -.7F * back * (1 - rest), .2F, 0, 0);
            }
            case OG_BOWER -> {
                float over = move(age, 2.6F, 8.4F, Ease.DRIVE), rest = move(age, 13, 20, Ease.SMOOTH);
                float x = Mth.lerp(over, -.35F, -2.72F) * (1 - rest), out = Mth.lerp(over, .8F, -.2F) * (1 - rest);
                main(main, in, x, .12F * over, 0, out); off(off, in, x, .12F * over, 0, out);
            }
            case OG_CANE -> {
                float up = move(age, -.2F, 2.6F, Ease.DRIVE), rest = move(age, 7, 13, Ease.SMOOTH);
                main(main, in, Mth.lerp(up, .4F, -2.2F) * (1 - rest), .25F * (1 - up), 0, .1F); off(off, in, Mth.lerp(up, -.8F, .4F) * (1 - rest), 0, 0, .25F);
            }
            case OG_DRAW -> {
                float up = move(age, 0, 5, Ease.SMOOTH);
                main(main, in, Mth.lerp(up, -.3F, aimX) + breath, .1F, aimY * up, 0); off(off, in, Mth.lerp(up, -.3F, aimX + .28F) - breath, .3F * up, aimY * up, 0);
            }
            case OG_HOLLOW -> {
                float shut = move(age, -.4F, 4, Ease.DRIVE);
                // Drawn in and folded on the chest, as the wood comes round.
                main(main, in, -1.28F * shut, .86F * shut, 0, 0); off(off, in, -1.12F * shut, .86F * shut, 0, 0);
            }
            case OG_HEAVE -> {
                float up = move(age, 1.4F, 5, Ease.DRIVE), rest = move(age, 9, 16, Ease.SMOOTH);
                float x = Mth.lerp(up, -.12F, -2.55F) * (1 - rest);
                main(main, in, x, .14F * (1 - up), 0, -.22F * up * (1 - rest)); off(off, in, x + .12F * up * (1 - rest), .14F * (1 - up), 0, -.22F * up * (1 - rest));
            }
            case OG_RIDE_UP -> {
                float hold = move(age, 0, 3, Ease.SNAP), rest = move(age, 19, 24, Ease.SMOOTH);
                main(main, in, -.2F * hold * (1 - rest), .05F, 0, .1F * hold); off(off, in, -.5F * hold * (1 - rest), -.7F * hold * (1 - rest), 0, .8F * hold * (1 - rest));
            }
            case OG_LEAP -> {
                float off_ = move(age, .4F, 3.4F, Ease.SNAP), rest = move(age, 9, 18, Ease.SMOOTH);
                main(main, in, Mth.lerp(off_, .8F, -2.1F) * (1 - rest), 0, 0, -.45F * off_ * (1 - rest)); off(off, in, Mth.lerp(off_, .8F, -1.9F) * (1 - rest), 0, 0, -.45F * off_ * (1 - rest));
            }
            case OG_STOMP -> {
                float up = move(age, 0, 3, Ease.SNAP), down = move(age, 5, 10, Ease.SMOOTH);
                float x = Mth.lerp(down, -2.4F * up, -.75F); main(main, in, x, .1F, 0, -.3F * up * (1 - down)); off(off, in, x, .1F, 0, -.3F * up * (1 - down));
            }
            case OG_LANDED -> {
                float rest = move(age, 6, 14, Ease.SMOOTH);
                main(main, in, -.14F * (1 - rest), 0, 0, .1F); off(off, in, -.1F * (1 - rest), 0, 0, .7F * (1 - rest));
            }
            case OG_DRIFT -> {
                float up = move(age, -.4F, 4, Ease.SNAP);
                main(main, in, Mth.lerp(up, -1.2F, -2.98F) + breath, .06F, 0, 0); off(off, in, -.18F * up - breath, 0, 0, .34F * up + breath);
            }
            // ---- Willow style
            case OG_WHIP -> {
                float go = move(age, .4F, WHIPPED + .4F, Ease.DRIVE), rest = move(age, 6, 10, Ease.SMOOTH);
                main(main, in, Mth.lerp(go, -1.18F, -1.32F) + .9F * rest, Mth.lerp(go, 1.05F, -.95F) * (1 - rest), aimY * go * (1 - rest), 0); off(off, in, Mth.lerp(go, -.65F, .3F) * (1 - rest), 0, 0, .32F);
            }
            case OG_WHIP_BACK -> {
                float go = move(age, .4F, WHIPPED + .4F, Ease.DRIVE), rest = move(age, 6, 10, Ease.SMOOTH);
                main(main, in, Mth.lerp(go, -.95F, -.78F) + .6F * rest, Mth.lerp(go, -1.15F, .85F) * (1 - rest), 0, 0); off(off, in, Mth.lerp(go, .3F, -.5F) * (1 - rest), 0, 0, .32F);
            }
            case OG_SNAP_BACK -> {
                float go = move(age, .7F, 3, Ease.DRIVE), rest = move(age, 7, 14, Ease.SMOOTH);
                main(main, in, Mth.lerp(go, -3.0F, -.85F) + .6F * rest, .12F * go, 0, -.1F); off(off, in, Mth.lerp(go, -2.4F, .5F) * (1 - rest), 0, 0, .3F * go);
            }
            case OG_SWEEP -> {
                float out = move(age, -.4F, 1.6F, Ease.SNAP), rest = move(age, 9, 13, Ease.SMOOTH);
                main(main, in, -.55F * out * (1 - rest), -.55F * out * (1 - rest), 0, .5F * out * (1 - rest)); off(off, in, -.2F * out * (1 - rest), 0, 0, .35F * out * (1 - rest));
            }
            case OG_SWAY, OG_BACKBEND -> {
                // The hands go back with the head and hang there: one of them brushes the ground.
                float over = move(age, -.4F, FLAT + .6F, Ease.SNAP), up = move(age, pose == ArmPose.OG_SWAY ? 5.5F : 7, SPRUNG + 1, Ease.DRIVE), rest = move(age, SPRUNG + 1, 13, Ease.SMOOTH);
                float x = Mth.lerp(up, -2.7F * over, -.9F) * (1 - rest);
                main(main, in, x, 0, 0, -.2F * over * (1 - up)); off(off, in, x + .35F * over * (1 - up), 0, 0, -.5F * over * (1 - up));
            }
            case OG_SWAY_RIGHT, OG_SWAY_LEFT -> {
                boolean near = pose == ArmPose.OG_SWAY_RIGHT;
                float over = move(age, -.4F, FLAT + .6F, Ease.SNAP), rest = move(age, 5.5F, SPRUNG + 1.5F, Ease.DRIVE);
                float low = over * (1 - rest);
                // The near hand hangs to the ground, the far one follows over the head.
                if (near) { main(main, in, -.35F * low, 0, 0, 1.05F * low); off(off, in, -2.75F * low, 0, 0, -.35F * low); }
                else { main(main, in, -2.75F * low, 0, 0, -.35F * low); off(off, in, -.35F * low, 0, 0, 1.05F * low); }
            }
            // ---- The pick
            case OG_GATHER -> {
                float down = move(age, -.8F, 3, Ease.SNAP);
                main(main, in, -.5F * down, -.12F, 0, .22F * down); off(off, in, -.5F * down, -.12F, 0, .22F * down);
            }
            case OG_SPRING -> {
                float rise = move(age, 4, 60, Ease.SMOOTH);
                float x = Mth.lerp(rise, -.5F, -1.25F) + strain * .7F + breath, yaw = -.7F * rise;
                main(main, in, x, yaw - .12F, 0, .34F); off(off, in, x - 2 * breath, yaw - .12F, 0, .34F);
            }
            case OG_PICK -> {
                float pull = move(age, CLOSED, PULLED + .5F, Ease.DRIVE), rest = move(age, 9, 15, Ease.SMOOTH);
                main(main, in, Mth.lerp(pull, -.32F, -1.25F) * (1 - rest), Mth.lerp(pull, .05F, .55F) * (1 - rest), 0, .12F * pull); off(off, in, Mth.lerp(pull, -.32F, -1.15F) * (1 - rest), Mth.lerp(pull, .05F, .55F) * (1 - rest), 0, .12F * pull);
            }
            case OG_PLUCK -> {
                float pull = move(age, CLOSED, PULLED + .4F, Ease.DRIVE), rest = move(age, 7, 13, Ease.SMOOTH);
                main(main, in, Mth.lerp(pull, aimX, -1.0F) + .8F * rest, .5F * pull * (1 - rest), aimY * (1 - pull), 0); off(off, in, .25F * (1 - pull), 0, 0, .15F);
            }
            case OG_PASS -> {
                float a = move(age, 0, 4, Ease.DRIVE), b = move(age, 4, 8, Ease.DRIVE), rest = move(age, 10, 15, Ease.SMOOTH);
                main(main, in, Mth.lerp(a, .4F, -1.7F) * (1 - .55F * b) * (1 - rest), -.35F * a * (1 - rest), 0, .2F); off(off, in, Mth.lerp(b, .4F, -1.7F) * (1 - rest), -.35F * b * (1 - rest), 0, .2F);
            }
            case OG_QUILLS -> {
                float open = move(age, 2, 3.8F, Ease.SNAP), rest = move(age, 9, 15, Ease.SMOOTH);
                float x = Mth.lerp(open, -1.8F, -.35F) * (1 - rest), yaw = .85F * (1 - open), out = 1.15F * open * (1 - rest);
                main(main, in, x, yaw, 0, out); off(off, in, x + .12F, yaw, 0, out);
            }
            case OG_WILD -> {
                float clutch = move(age, 0, 4, Ease.SMOOTH), open = move(age, 9, 14.5F, Ease.DRIVE), rest = move(age, 19, 26, Ease.SMOOTH);
                float x = Mth.lerp(open, -.95F * clutch, -2.35F) * (1 - rest) + strain * (1 - open), yaw = .8F * clutch * (1 - move(age, 7.6F, 10.4F, Ease.SNAP)), out = -.62F * open * (1 - rest);
                main(main, in, x, yaw, 0, out); off(off, in, x + .16F * open * (1 - rest), yaw, 0, out);
            }
            case OG_BURST_OUT -> {
                float open = move(age, 1.6F, 3.6F, Ease.SNAP), rest = move(age, 9, 17, Ease.SMOOTH);
                float x = Mth.lerp(open, -1.75F, -.3F) * (1 - rest), yaw = .8F * (1 - open), out = 1.3F * open * (1 - rest);
                main(main, in, x, yaw, 0, out); off(off, in, x, yaw, 0, out);
            }
            case OG_WOODEN -> {
                // Two boughs, and still: one up and out, one lower.
                float set = move(age, 0, 8, Ease.SMOOTH);
                main(main, in, -2.45F * set, 0, 0, -.42F * set); off(off, in, -1.25F * set, -.85F * set, 0, 0);
            }
            case OG_STEP_OUT -> {
                float fall = move(age, 0, 4, Ease.DRIVE), rest = move(age, 10, 17, Ease.SMOOTH);
                main(main, in, Mth.lerp(fall, -2.4F, -.75F) * (1 - rest), 0, 0, Mth.lerp(fall, -.4F, .2F) * (1 - rest)); off(off, in, Mth.lerp(fall, -1.2F, -.35F) * (1 - rest), 0, 0, .45F * (1 - rest));
            }
            // ---- The great ones
            case OG_PALMS -> {
                float down = move(age, -.4F, 3, Ease.DRIVE), rest = move(age, 31, 39, Ease.SMOOTH);
                float x = Mth.lerp(down, -1.6F, -.05F) * (1 - rest) + strain * down * (1 - rest) * .5F;
                main(main, in, x, .04F, 0, .1F); off(off, in, x, .04F, 0, .1F);
            }
            case OG_ARISE -> {
                float drag = move(age, 4, 13, Ease.SMOOTH), up = move(age, 13, GrowthGeometry.WALK_UP + .6F, Ease.DRIVE), rest = move(age, 23, 30, Ease.SMOOTH);
                float x = Mth.lerp(up, Mth.lerp(drag, -.2F, -.75F), -2.5F) * (1 - rest) + strain * (1 - up);
                main(main, in, x, 0, 0, Mth.lerp(up, .24F, -.5F) * (1 - rest)); off(off, in, x, 0, 0, Mth.lerp(up, .24F, -.5F) * (1 - rest));
            }
            case OG_TRAP -> {
                float s = GrowthGeometry.TRAP_SHUTS, open = move(age, 0, 5, Ease.SMOOTH), shut = move(age, s - 1.4F, s + .6F, Ease.DRIVE);
                float x = Mth.lerp(shut, -.8F - .15F * open, -1.5F), yaw = Mth.lerp(shut, -1.15F * open, .3F);
                main(main, in, x + strain * shut, yaw, 0, 0); off(off, in, x - strain * shut, yaw, 0, 0);
            }
            case OG_CALL_UP -> {
                float up = move(age, 6, 20, Ease.SMOOTH), rest = move(age, 24, 30, Ease.SMOOTH);
                float x = Mth.lerp(up, -.3F, -2.55F) * (1 - .8F * rest), out = Mth.lerp(up, .35F, -.62F) * (1 - rest);
                main(main, in, x + strain * (1 - up), 0, 0, out); off(off, in, x - strain * (1 - up), 0, 0, out);
            }
            case OG_AWAKEN -> {
                float a = AWAKENED, lift = move(age, 2, a - 6, Ease.SMOOTH), open = move(age, a - 2, a + 3.5F, Ease.DRIVE), rest = move(age, a + 14, a + 28, Ease.SMOOTH);
                // One hand held up before the face, turning over; the other in the ash.
                main(main, in, Mth.lerp(open, Mth.lerp(lift, -.35F, -1.25F), -2.5F) * (1 - .62F * rest) + strain * (1 - open) * .6F, .42F * lift * (1 - open), 0, -.5F * open * (1 - rest));
                off(off, in, Mth.lerp(open, -.12F, -2.4F) * (1 - rest), 0, 0, Mth.lerp(open, .1F, -.5F) * (1 - rest));
            }
            default -> { }
        }
    }

    /** Raised ({@code x}, negative ahead and up), turned in across the body, turned with the look, and held off the side. */
    private static void main(ModelPart arm, float in, float x, float across, float look, float out) { arm.setRotation(x, look + in * across, -in * out); }
    private static void off(ModelPart arm, float in, float x, float across, float look, float out) { arm.setRotation(x, look - in * across, in * out); }

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        hand(pose, main, time, age).by(0, Math.sin(time * .16) * .008, 0).apply(stack, side);
    }

    /** The palm turned up before you, something growing in it. */
    private static final FirstHand PALM = FirstHand.AHEAD.by(-.02, -.06, .02).turned(18, -12);
    /** Swept back past the hip, out of the view. */
    private static final FirstHand BACK = FirstHand.GONE.by(.06, .06, .1);

    private static FirstHand hand(ArmPose pose, boolean main, float time, float age) {
        float strain = Mth.sin(time * 2.1F) * .004F;
        return switch (pose) {
            case OG_SOW -> main ? FirstHand.HIP.to(BACK, move(age, -.4F, 3, Ease.SNAP)) : FirstHand.LOW;
            case OG_FEED -> main ? BACK.to(PALM.by(strain, 0, 0), move(age, 0, 7, Ease.SMOOTH)) : FirstHand.LOW.to(FirstHand.CHEST.by(.08, .06, -.04), move(age, 1, 8, Ease.SMOOTH));
            case OG_SOW_THROW -> main ? BACK.to(FirstHand.AHEAD.by(0, -.04, -.08), move(age, -.2F, SOWN + .4F, Ease.DRIVE)).to(FirstHand.AHEAD.by(-.02, .12, -.06).turned(-14, 0), move(age, SOWN + .4F, 5.5F, Ease.SNAP)).to(FirstHand.LOW, move(age, 6.5F, SOW_REST, Ease.SMOOTH)) : FirstHand.GONE;
            case OG_SCATTER -> FirstHand.CHEST.by(-.04, -.04, 0).to(FirstHand.OPEN.by(.18, -.08, 0).turned(0, -20), move(age, 2.4F, 5.4F, Ease.DRIVE)).to(FirstHand.LOW, move(age, 9, 16, Ease.SMOOTH));
            case OG_SHAKE, OG_TRAIL -> FirstHand.GONE;
            case OG_SLAP -> main ? FirstHand.WIDE.to(FirstHand.AHEAD.by(-.14, .02, -.04).turned(0, 20), move(age, 0, 2, Ease.DRIVE)).to(FirstHand.LOW, move(age, 6, 11, Ease.SMOOTH)) : FirstHand.LOW;
            case OG_PRESS -> main ? FirstHand.AHEAD.by(-.06, -.1, .02).turned(26, 0).to(FirstHand.AHEAD.by(-.1, -.22, .02).turned(34, 0), move(age, 0, 3, Ease.SNAP)).to(FirstHand.LOW, move(age, 9, 13, Ease.SMOOTH)) : FirstHand.LOW;
            case OG_MAST -> FirstHand.CHEST.to(FirstHand.RAISED.by(.04, 0, -.04), move(age, 3.4F, 7.4F, Ease.DRIVE)).to(FirstHand.LOW, move(age, 12, 19, Ease.SMOOTH));
            case OG_REACH -> main ? FirstHand.HIP.to(FirstHand.AHEAD.by(-.03, .04, -.12), move(age, -.6F, REACHED + .6F, Ease.SMOOTH)).to(FirstHand.CHEST.by(.02, .1, -.04), move(age, GRIPPED, HAULED, Ease.SNAP)).to(FirstHand.LOW, move(age, 11, 16, Ease.SMOOTH)) : FirstHand.LOW;
            case OG_HAUL -> {
                float a = move(age, 0, 5, Ease.DRIVE) - move(age, 5, 9, Ease.SMOOTH) + move(age, 9, 14, Ease.DRIVE), k = main ? a : 1 - a;
                yield FirstHand.AHEAD.by(-.02, .02, -.1).to(FirstHand.CHEST.by(.04, .04, 0), k).to(FirstHand.LOW, move(age, 17, 23, Ease.SMOOTH));
            }
            case OG_COIL -> main ? FirstHand.AHEAD.to(FirstHand.RAISED.by(-.12, .02, -.1), move(age, -.8F, 2, Ease.SNAP)) : FirstHand.LOW;
            case OG_TRIP -> main ? BACK.to(FirstHand.AHEAD.by(-.02, -.18, -.08).turned(14, 0), move(age, .3F, 3, Ease.DRIVE)).to(FirstHand.LOW, move(age, 8, 15, Ease.SMOOTH)) : FirstHand.GONE;
            case OG_BEND_DOWN -> FirstHand.RAISED.by(-.1, 0, -.08).to(FirstHand.AHEAD.by(-.08 + strain, -.2, .02).turned(30, 0), move(age, 3, 8, Ease.DRIVE)).to(FirstHand.LOW, move(age, 12, 17, Ease.SMOOTH));
            case OG_WRAP -> main ? FirstHand.AHEAD.to(FirstHand.CHEST.by(-.06, .06, 0), move(age, .4F, 3.4F, Ease.DRIVE)).to(FirstHand.LOW, move(age, 8, 13, Ease.SMOOTH)) : FirstHand.LOW;
            case OG_KNOT -> FirstHand.WIDE.to(FirstHand.AHEAD.by(-.16, .02, 0).turned(0, 16), move(age, 0, 5, Ease.DRIVE)).to(FirstHand.AHEAD.by(-.24, .04 * (main ? 1 : -1), 0).turned(0, 24), move(age, 5, 9, Ease.SMOOTH))
                    .to(FirstHand.OPEN.by(.14, -.04, .06).turned(0, -14), move(age, 9.4F, 12.4F, Ease.DRIVE)).to(FirstHand.LOW, move(age, 16, 22, Ease.SMOOTH));
            case OG_STEP_ON -> FirstHand.GONE.to(FirstHand.LOW.by(.04, .04, 0), move(age, 1, 6, Ease.SMOOTH));
            case OG_RAISE -> main ? FirstHand.AHEAD.by(-.04, -.22, .02).turned(20, 0).to(FirstHand.RAISED.by(.02, .02, -.1), move(age, 2.5F, 7.6F, Ease.DRIVE)).to(FirstHand.LOW, move(age, 11, 17, Ease.SMOOTH)) : FirstHand.LOW;
            case OG_BOWER -> FirstHand.GONE.to(FirstHand.RAISED.by(-.06, .06, -.08), move(age, 2.6F, 8.4F, Ease.DRIVE)).to(FirstHand.LOW, move(age, 13, 20, Ease.SMOOTH));
            case OG_CANE -> main ? BACK.to(FirstHand.RAISED.by(-.04, .02, -.12), move(age, -.2F, 2.6F, Ease.DRIVE)).to(FirstHand.LOW, move(age, 7, 13, Ease.SMOOTH)) : FirstHand.LOW;
            case OG_DRAW -> main ? FirstHand.LOW.to(FirstHand.AHEAD.by(-.02 + strain, 0, -.08), move(age, 0, 5, Ease.SMOOTH)) : FirstHand.LOW.to(FirstHand.AHEAD.by(.1 + strain, -.1, .02), move(age, 0, 5, Ease.SMOOTH));
            case OG_HOLLOW -> FirstHand.OPEN.to(FirstHand.CHEST.by(-.02, .12, -.02), move(age, -.4F, 4, Ease.DRIVE));
            case OG_HEAVE -> FirstHand.AHEAD.by(-.04, -.24, .02).turned(24, 0).to(FirstHand.RAISED.by(0, .02, -.1), move(age, 1.4F, 5, Ease.DRIVE)).to(FirstHand.LOW, move(age, 9, 16, Ease.SMOOTH));
            case OG_RIDE_UP -> main ? FirstHand.LOW.to(FirstHand.AHEAD.by(.02, -.2, .02).turned(30, 0), move(age, 0, 3, Ease.SNAP)).to(FirstHand.LOW, move(age, 19, 24, Ease.SMOOTH)) : FirstHand.GONE;
            case OG_LEAP -> FirstHand.GONE.to(FirstHand.RAISED.by(.08, -.04, 0), move(age, .4F, 3.4F, Ease.SNAP)).to(FirstHand.LOW, move(age, 9, 18, Ease.SMOOTH));
            case OG_STOMP -> FirstHand.LOW.to(FirstHand.RAISED, move(age, 0, 3, Ease.SNAP)).to(FirstHand.LOW, move(age, 5, 10, Ease.SMOOTH));
            case OG_LANDED -> main ? FirstHand.AHEAD.by(-.04, -.2, .02).turned(30, 0).to(FirstHand.LOW, move(age, 6, 14, Ease.SMOOTH)) : FirstHand.GONE.to(FirstHand.LOW, move(age, 8, 14, Ease.SMOOTH));
            case OG_DRIFT -> main ? FirstHand.AHEAD.to(FirstHand.RAISED.by(-.14, .03, -.1), move(age, -.4F, 4, Ease.SNAP)) : FirstHand.LOW;
            case OG_WHIP -> main ? FirstHand.CHEST.by(-.1, .12, -.1).to(FirstHand.AHEAD.by(.24, .04, -.04).turned(0, -34), move(age, .4F, WHIPPED + .4F, Ease.DRIVE)).to(FirstHand.LOW, move(age, 6, 10, Ease.SMOOTH)) : FirstHand.LOW;
            case OG_WHIP_BACK -> main ? FirstHand.WIDE.to(FirstHand.AHEAD.by(-.2, -.06, -.04).turned(6, 26), move(age, .4F, WHIPPED + .4F, Ease.DRIVE)).to(FirstHand.LOW, move(age, 6, 10, Ease.SMOOTH)) : FirstHand.LOW;
            case OG_SNAP_BACK -> main ? FirstHand.RAISED.to(FirstHand.AHEAD.by(-.08, -.12, -.1).turned(10, 6), move(age, .7F, 3, Ease.DRIVE)).to(FirstHand.LOW, move(age, 7, 14, Ease.SMOOTH)) : FirstHand.GONE;
            case OG_SWEEP -> main ? FirstHand.WIDE.to(FirstHand.AHEAD.by(-.16, -.2, 0).turned(14, 20), move(age, .5F, 5, Ease.SMOOTH)).to(FirstHand.LOW, move(age, 9, 13, Ease.SMOOTH)) : FirstHand.GONE;
            case OG_SWAY, OG_BACKBEND, OG_SWAY_LEFT, OG_SWAY_RIGHT -> FirstHand.GONE.to(FirstHand.LOW, move(age, SPRUNG - 1, 12, Ease.SMOOTH));
            case OG_GATHER -> FirstHand.LOW.to(FirstHand.AHEAD.by(-.02, -.2, .02).turned(22, 0), move(age, -.8F, 3, Ease.SNAP));
            case OG_SPRING -> FirstHand.AHEAD.by(-.02, -.2, .02).turned(22, 0).to(FirstHand.OPEN.by(.04 + strain, -.06, 0), move(age, 4, 50, Ease.SMOOTH));
            case OG_PICK -> FirstHand.AHEAD.by(-.04, -.18, -.02).turned(20, 0).to(FirstHand.CHEST.by(0, .14, -.02), move(age, CLOSED, PULLED + .5F, Ease.DRIVE)).to(FirstHand.LOW, move(age, 9, 15, Ease.SMOOTH));
            case OG_PLUCK -> main ? FirstHand.AHEAD.by(-.04, .02, -.1).to(FirstHand.CHEST.by(0, .1, -.02), move(age, CLOSED, PULLED + .4F, Ease.DRIVE)).to(FirstHand.LOW, move(age, 7, 13, Ease.SMOOTH)) : FirstHand.LOW;
            case OG_PASS -> main ? FirstHand.GONE.to(FirstHand.OPEN.by(.1, -.04, 0), move(age, 0, 4, Ease.DRIVE)).to(FirstHand.LOW, move(age, 6, 14, Ease.SMOOTH)) : FirstHand.GONE.to(FirstHand.OPEN.by(.1, -.04, 0), move(age, 4, 8, Ease.DRIVE)).to(FirstHand.LOW, move(age, 10, 15, Ease.SMOOTH));
            case OG_QUILLS, OG_BURST_OUT -> FirstHand.CHEST.by(-.04, .12, -.02).to(FirstHand.WIDE, move(age, pose == ArmPose.OG_QUILLS ? 2 : 1.6F, 3.8F, Ease.SNAP)).to(FirstHand.LOW, move(age, 9, 16, Ease.SMOOTH));
            case OG_WILD -> FirstHand.CHEST.by(strain, 0, 0).to(FirstHand.RAISED.by(.04, 0, -.06), move(age, 9, 14.5F, Ease.DRIVE)).to(FirstHand.LOW, move(age, 19, 26, Ease.SMOOTH));
            case OG_WOODEN -> main ? FirstHand.LOW.to(FirstHand.RAISED.by(.02, .02, -.06), move(age, 0, 8, Ease.SMOOTH)) : FirstHand.LOW.to(FirstHand.OPEN.by(.12, -.06, 0).turned(0, -12), move(age, 0, 8, Ease.SMOOTH));
            case OG_STEP_OUT -> FirstHand.RAISED.to(FirstHand.LOW, move(age, 0, 5, Ease.DRIVE));
            case OG_PALMS -> FirstHand.OPEN.to(FirstHand.AHEAD.by(-.04 + strain, -.2, .02).turned(32, 0), move(age, -.4F, 3, Ease.DRIVE)).to(FirstHand.LOW, move(age, 31, 39, Ease.SMOOTH));
            case OG_ARISE -> FirstHand.AHEAD.by(-.02 + strain, -.24, .02).turned(24, 0).to(FirstHand.AHEAD.by(.02 + strain, -.1, 0), move(age, 4, 13, Ease.SMOOTH)).to(FirstHand.RAISED, move(age, 13, GrowthGeometry.WALK_UP + .6F, Ease.DRIVE)).to(FirstHand.LOW, move(age, 23, 30, Ease.SMOOTH));
            case OG_TRAP -> FirstHand.OPEN.to(FirstHand.WIDE.by(-.1, .1, 0), move(age, 0, 5, Ease.SMOOTH)).to(FirstHand.AHEAD.by(-.16 + strain, .02, 0).turned(0, 14), move(age, GrowthGeometry.TRAP_SHUTS - 1.4F, GrowthGeometry.TRAP_SHUTS + .6F, Ease.DRIVE));
            case OG_CALL_UP -> FirstHand.GONE.to(FirstHand.AHEAD.by(0, -.2, 0).turned(16, 0), move(age, 2, 8, Ease.SMOOTH)).to(FirstHand.RAISED.by(.04, 0, -.04), move(age, 8, 20, Ease.SMOOTH)).to(FirstHand.LOW, move(age, 24, 30, Ease.SMOOTH));
            case OG_AWAKEN -> main ? FirstHand.GONE.to(PALM.by(-.05, -.12, 0), move(age, 2, 4.4F, Ease.SNAP)).to(PALM.by(-.06 + strain, .04, 0), move(age, 4, AWAKENED - 6, Ease.SMOOTH)).to(FirstHand.RAISED, move(age, AWAKENED - 2, AWAKENED + 3.5F, Ease.DRIVE)).to(PALM.by(0, -.02, 0), move(age, AWAKENED + 14, AWAKENED + 28, Ease.SMOOTH))
                    : FirstHand.GONE.to(FirstHand.RAISED, move(age, AWAKENED - 2, AWAKENED + 3.5F, Ease.DRIVE)).to(FirstHand.LOW, move(age, AWAKENED + 14, AWAKENED + 28, Ease.SMOOTH));
            default -> FirstHand.LOW;
        };
    }

    private static float move(float age, float from, float to, Ease ease) { return Beats.move(age, from, to, ease); }
}

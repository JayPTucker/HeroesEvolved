package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.entropy.EntropyGeometry;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.motion.Beats.Ease;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

import static com.jayptucker.heroesevolved.entropy.EntropyGeometry.*;
import static com.jayptucker.heroesevolved.entropy.EntropyMotion.*;

/**
 * Entropy's hands on {@link com.jayptucker.heroesevolved.entropy.EntropyMotion}'s beats: always open, never a fist but the
 * one, in third person ({@link #third}) and first ({@link #first}), in {@link AuroraPoses}' conventions. The hand nobody is
 * using hangs quite easy, or waits behind the back.
 */
public final class EntropyPoses {
    private EntropyPoses() {}

    public static boolean owns(ArmPose pose) { return pose.name().startsWith("ENT_"); }

    public static void third(PlayerModel<?> model, ArmPose pose, int id, float time, float aimX, float aimY,
                             ModelPart main, ModelPart off, float in) {
        float age = ClientArmPoseState.ageTicks(id);
        float breath = Mth.sin(time * .19F) * .02F;
        boolean right = main == model.rightArm;
        ModelPart leg = right ? model.rightLeg : model.leftLeg, stand = right ? model.leftLeg : model.rightLeg;
        switch (pose) {
            // ---- The style
            case ENT_HEEL -> {
                float out = move(age, -.8F, THERE, Ease.SNAP), rest = move(age, LINGERS, LIFTED, Ease.SMOOTH);
                set(off, Mth.lerp(rest, Mth.lerp(out, -.6F, aimX + .05F), -.4F), aimY * (1 - rest), 0);
                set(main, -.35F * out * (1 - rest * .5F), in * .1F, -in * .1F);
            }
            case ENT_BACKHAND -> {
                float across = move(age, -.4F, THERE + .6F, Ease.DRIVE), rest = move(age, LINGERS, LIFTED, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(across, -1.15F, -1.5F), -.35F), in * Mth.lerp(across, 1, -.5F) * (1 - rest), 0);
                set(off, -.35F * (1 - rest), -in * .35F * (1 - rest), in * .08F);
            }
            case ENT_PALMS -> {
                float shove = move(age, -.4F, THERE + .2F, Ease.DRIVE), rest = move(age, 8, 14, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(shove, -.5F, aimX + .12F), -.4F), (aimY - in * .12F) * (1 - rest), 0);
                set(off, Mth.lerp(rest, Mth.lerp(shove, -.5F, aimX + .18F), -.35F), (aimY + in * .12F) * (1 - rest), 0);
            }
            case ENT_LOW -> {
                float reach = move(age, -.8F, THERE, Ease.SNAP), rest = move(age, 5, LIFTED, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(reach, -.6F, -1.5F), -.4F), in * .12F * reach * (1 - rest), 0);
                set(off, .45F * reach * (1 - rest), 0, in * .45F * reach * (1 - rest));
            }
            case ENT_CUT -> {
                float cut = move(age, -.4F, THERE + .4F, Ease.DRIVE), rest = move(age, 5, LIFTED, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(cut, -1.75F, -1.15F), -.4F), in * Mth.lerp(cut, -.95F, .7F) * (1 - rest), 0);
                set(off, .3F * cut * (1 - rest), 0, in * .4F * (1 - rest));
            }
            case ENT_INSIDE -> {
                // The near forearm up by the head as it goes under; the other hand left behind on whatever swung.
                float in1 = move(age, -.6F, 3, Ease.SNAP), through = move(age, 5, 10, Ease.SMOOTH), rest = move(age, 10, 14, Ease.SMOOTH);
                set(main, Mth.lerp(through, -1.95F * in1, -.5F) * (1 - .5F * rest), in * .75F * in1 * (1 - through), 0);
                set(off, Mth.lerp(through, -.35F, -1.35F) * (1 - .7F * rest), in * Mth.lerp(through, -.2F, .5F) * (1 - rest), in * .15F);
            }
            case ENT_ALONG -> {
                float reach = move(age, -.8F, 1.5F, Ease.SNAP), down = move(age, 1, 10, Ease.SMOOTH), rest = move(age, 10, 14, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(down, -1.75F, -1.35F) * reach, -.4F), in * Mth.lerp(down, .55F, -.75F) * (1 - rest), 0);
                set(off, .2F, 0, in * .25F);
            }

            // ---- The touch
            case ENT_PRINT, ENT_BACK -> {
                boolean back = pose == ArmPose.ENT_BACK;
                float out = move(age, 0, PRINT_LANDS, back ? Ease.DRIVE : Ease.SMOOTH), lift = move(age, PRINT_LANDS + 3, OFF, Ease.SMOOTH), rest = move(age, OFF - 1, OFF + 3, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(out, -.55F, aimX + .02F) - .28F * lift, -.5F), aimY * out * (1 - rest), 0);
                set(off, .22F * out * (1 - rest), 0, in * (.12F + .14F * out));
            }
            case ENT_KEEP -> {
                float press = move(age, 0, 12, Ease.SMOOTH);
                set(main, aimX + .06F * press + breath * .5F, aimY, 0);
                set(off, .22F + .12F * press, 0, in * .26F);
            }
            case ENT_VAULT -> {
                // Straight down onto the crown of its head; both legs opened round it.
                float on = move(age, -.5F, VAULT * .45F, Ease.SNAP), leave = move(age, VAULT, VAULT + 6, Ease.SMOOTH);
                set(main, Mth.lerp(leave, Mth.lerp(on, -1.6F, -.75F), .35F), 0, in * .05F);
                set(off, Mth.lerp(leave, -.9F * on, -.2F), 0, in * .95F * on * (1 - .6F * leave));
                float open = on * (1 - leave);
                set(leg, -.75F * open, 0, -in * .75F * open);
                set(stand, -.75F * open, 0, in * .75F * open);
            }
            case ENT_TRAIL -> {
                float out = move(age, -.5F, 3, Ease.SNAP), rest = move(age, TRAIL, TRAIL + 4, Ease.SMOOTH);
                set(main, -.35F * out, 0, -in * (1.3F + breath) * out * (1 - rest));
                set(off, -.5F, 0, in * .15F);
            }
            case ENT_QUIET -> {
                float out = move(age, 0, PRINT_LANDS, Ease.SMOOTH), rest = move(age, PRINT_LANDS + 1, OFF, Ease.SMOOTH);
                set(main, -.8F * out * (1 - rest), in * .22F * out * (1 - rest), -in * .06F);
                set(off, 0, 0, in * .06F);
            }
            case ENT_CATCH -> {
                float up = move(age, -.6F, 2, Ease.SNAP), rest = move(age, CATCH, CATCH + 4, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(up, -.4F, aimX - .1F), -.4F), aimY * (1 - rest), 0);
                set(off, .3F * up * (1 - rest), 0, in * .1F);
            }
            case ENT_CAUGHT -> {
                // Knocked back in to the shoulder, held there, and pressed out again.
                float give = Beats.between(age, 0, 2.5F) * (1 - move(age, 3, 8, Ease.SMOOTH)), rest = move(age, 11, 16, Ease.SMOOTH);
                set(main, Mth.lerp(rest, aimX + .55F * give, -.4F), aimY * (1 - rest) + in * .3F * give, 0);
                set(off, -.75F * (1 - rest) * move(age, 1, 6, Ease.SMOOTH), -in * .4F * (1 - rest), 0);
            }
            case ENT_SHIELD -> {
                float up = move(age, -.6F, 3, Ease.SNAP), strain = Mth.sin(time * 1.9F) * .015F * Beats.settled(age, 10);
                set(main, Mth.lerp(up, -.5F, aimX + .06F) + strain, aimY - in * .2F, 0);
                set(off, Mth.lerp(up, -.5F, aimX + .16F) - strain, aimY + in * .26F, 0);
            }
            case ENT_SOFTEN -> {
                float down = move(age, 0, 5, Ease.SMOOTH);
                set(main, -1.05F * down + breath, 0, -in * .28F * down);
                set(off, -1.2F * down - breath, 0, in * .34F * down);
                set(leg, .25F * down, 0, 0);
                set(stand, -.35F * down, 0, 0);
            }
            case ENT_SNATCH -> {
                float grab = move(age, -.6F, 1.6F, Ease.SNAP), pull = move(age, 2, 4.5F, Ease.DRIVE), rest = move(age, 8, 13, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(pull, -1.45F * grab, -.55F), -.35F), in * Mth.lerp(pull, .75F, -.45F) * (1 - rest), -in * .3F * pull * (1 - rest));
                set(off, -.4F, 0, in * .15F);
            }
            case ENT_STAND_IN -> {
                float up = move(age, -.6F, 2.5F, Ease.SNAP), rest = move(age, 13, 18, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(up, -.4F, aimX), -.35F), aimY * (1 - rest), 0);
                set(off, .35F * up * (1 - rest), 0, in * 1.05F * up * (1 - rest));
            }
            case ENT_SHAKE -> {
                float on = move(age, 0, 5, Ease.SMOOTH), pump = wave(age, 9, .2F) * on;
                set(main, aimX + .42F + pump, aimY, 0);
                // The other one folded behind the back, as one does.
                set(off, .55F * on, -in * .55F * on, 0);
            }
            case ENT_TAKE -> {
                float out = move(age, 0, 3, Ease.SMOOTH), in1 = move(age, 4, TAKE, Ease.DRIVE), rest = move(age, 14, 21, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(in1, Mth.lerp(out, -.5F, aimX), -1.25F), -.3F), Mth.lerp(in1, aimY, in * .95F) * (1 - rest), 0);
                float cover = move(age, TAKE - 1, TAKE + 3, Ease.SNAP);
                set(off, Mth.lerp(cover, -.2F, -1.05F) * (1 - .7F * rest), -in * .95F * cover * (1 - rest), 0);
            }

            // ---- The ground and the wall
            case ENT_PALM_DOWN -> {
                float down = move(age, 0, EntropyGeometry.PALM_DOWN, Ease.DRIVE), rest = move(age, 12, 18, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(down, -1.9F, -1.28F), -.35F), 0, in * .05F * down);
                set(off, .4F * down * (1 - rest), 0, in * .5F * down * (1 - rest));
            }
            case ENT_KNEEL -> {
                float down = move(age, 0, 7, Ease.SMOOTH);
                set(main, -1.42F, in * .1F, 0);
                set(off, Mth.lerp(down, .4F, -1.42F), -in * .1F * down, in * .5F * (1 - down));
            }
            case ENT_CAVE -> {
                float down = move(age, 0, 3, Ease.DRIVE);
                set(main, Mth.lerp(down, -2.4F, -1.45F), 0, -in * .1F);
                set(off, Mth.lerp(down, -2.4F, -1.45F), 0, in * .1F);
            }
            case ENT_STOMP -> {
                float up = move(age, 0, 4, Ease.SNAP);
                set(main, -2.2F * up, 0, -in * .55F * up);
                set(off, -2.35F * up, 0, in * .6F * up);
                set(leg, -.85F * up, 0, -in * .06F);
                set(stand, -.85F * up, 0, in * .06F);
            }
            case ENT_STRIDE -> {
                float down = move(age, -.5F, 4, Ease.SNAP), rest = move(age, 9, 14, Ease.SMOOTH);
                set(main, -.62F * down * (1 - rest), 0, -in * .5F * down * (1 - rest));
                set(off, .55F * down * (1 - rest), 0, in * .5F * down * (1 - rest));
            }
            case ENT_WALL -> {
                float out = move(age, 0, 6, Ease.SMOOTH), lift = move(age, 15, 21, Ease.SMOOTH);
                set(main, Mth.lerp(lift, Mth.lerp(out, -.4F, aimX - .06F), -.5F), aimY * out * (1 - lift), 0);
                set(off, -.12F * out, 0, in * .1F);
            }
            case ENT_POINT -> {
                float up = move(age, 0, 4, Ease.SMOOTH), down = move(age, 4.6F, 6.8F, Ease.DRIVE), rest = move(age, 9, 14, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(down, Mth.lerp(up, -.4F, aimX), -.7F), -.25F), aimY * up * (1 - rest), 0);
                set(off, .1F, 0, in * .12F);
            }
            case ENT_CLIMB -> {
                float reach = wave(age, 20, .5F);
                set(main, -2.55F + reach, 0, -in * .12F);
                set(off, -2.55F - reach, 0, in * .12F);
                set(leg, -.45F - reach * .7F, 0, -in * .08F);
                set(stand, -.45F + reach * .7F, 0, in * .08F);
            }

            // ---- The slip, the knock, what is handed on
            case ENT_TRIP -> {
                float reach = move(age, -.5F, 4, Ease.DRIVE), up = move(age, 4, 7, Ease.SNAP), rest = move(age, 9, 15, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(up, -1.2F * reach, -1.85F), -.35F), in * .25F * (1 - rest), 0);
                set(off, .5F * reach * (1 - rest), 0, in * .5F * reach * (1 - rest));
            }
            case ENT_KNOCK -> {
                float coil = move(age, 0, KNOCK_LANDS - 1.4F, Ease.SMOOTH), hit = move(age, KNOCK_LANDS - 1.4F, KNOCK_LANDS, Ease.DRIVE), rest = move(age, 9, 14, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(hit, Mth.lerp(coil, -.7F, -.55F), aimX + .14F), -.4F), Mth.lerp(hit, in * .2F, aimY) * (1 - rest), 0);
                set(off, Mth.lerp(hit, -.75F, .2F) * (1 - rest), -in * .2F * (1 - hit), in * .15F);
            }
            case ENT_HOOK -> {
                float reach = move(age, 0, HOOK_LANDS - 2, Ease.SMOOTH), tear = move(age, HOOK_LANDS - 1.5F, HOOK_LANDS + .6F, Ease.DRIVE), rest = move(age, 11, 16, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(tear, Mth.lerp(reach, -.5F, aimX + .16F), -.65F), -.5F), aimY * reach * (1 - tear), -in * .55F * tear * (1 - rest));
                set(off, Mth.lerp(tear, -.2F, -1.35F) * (1 - rest), 0, in * .1F);
            }
            case ENT_KICK -> {
                float up = move(age, 0, KICK_LANDS - 1.5F, Ease.SMOOTH), out = move(age, KICK_LANDS - 1.5F, KICK_LANDS, Ease.DRIVE), rest = move(age, 9, 14, Ease.SMOOTH);
                float on = up * (1 - rest);
                set(main, .5F * out * on, 0, -in * .75F * on);
                set(off, -1.1F * on, -in * .3F * on, in * .35F * on);
                set(leg, Mth.lerp(out, -1.35F, -.8F) * on, in * .5F * (1 - out) * on, 0);
                set(stand, .12F * on, 0, in * .05F * on);
            }
            case ENT_SCRAPE -> {
                // The off arm held out across; the main palm wiped down it from the elbow, and flicked out.
                float hold = move(age, -.4F, 1.5F, Ease.SNAP), wipe = move(age, 1, WIPED, Ease.SMOOTH), out = move(age, WIPED, SCRAPE, Ease.DRIVE), rest = move(age, 11, 16, Ease.SMOOTH);
                set(off, Mth.lerp(out, -1.35F * hold, .25F) * (1 - rest), -in * Mth.lerp(out, .6F * hold, 0), in * .15F * out);
                set(main, Mth.lerp(rest, Mth.lerp(out, Mth.lerp(wipe, -.95F, -1.4F), aimX), -.4F), Mth.lerp(out, in * Mth.lerp(wipe, .95F, .55F), aimY) * (1 - rest), 0);
            }
            case ENT_THROW -> {
                float back = move(age, 0, WIPED, Ease.SMOOTH), out = move(age, WIPED, SCRAPE, Ease.DRIVE), rest = move(age, SCRAPE + 3, 16, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(out, Mth.lerp(back, -.5F, -2.85F), aimX + .15F), -.4F), Mth.lerp(out, -in * .15F * back, aimY) * (1 - rest), 0);
                set(off, Mth.lerp(out, -1.2F * back, .4F) * (1 - rest), -in * .1F * (1 - out), in * .25F * out);
            }
            case ENT_SCATTER -> {
                float open = move(age, 0, 4, Ease.DRIVE), rest = move(age, 10, 16, Ease.SMOOTH);
                set(main, Mth.lerp(open, -2.7F, -.95F) * (1 - .6F * rest), 0, -in * 1.15F * open * (1 - rest));
                set(off, Mth.lerp(open, -2.7F, -.85F) * (1 - .6F * rest), 0, in * 1.2F * open * (1 - rest));
            }

            // ---- The lean
            case ENT_LEAN -> {
                float on = move(age, -.5F, 3, Ease.SNAP), strain = Mth.sin(time * 2.1F) * .02F * Beats.settled(age, 12);
                set(main, Mth.lerp(on, -.6F, aimX + .05F) + strain, aimY - in * .1F, 0);
                set(off, Mth.lerp(on, -.6F, aimX + .05F) - strain, aimY + in * .1F, 0);
            }
            case ENT_THROUGH -> {
                float reach = move(age, -.5F, 4, Ease.SMOOTH), part = move(age, 4, 8, Ease.SNAP), rest = move(age, 9, 15, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(reach, -.5F, -1.6F), -.3F), in * Mth.lerp(part, .3F, -.85F) * reach * (1 - rest), 0);
                set(off, Mth.lerp(rest, Mth.lerp(reach, -.5F, -1.55F), -.3F), -in * Mth.lerp(part, .3F, -.85F) * reach * (1 - rest), 0);
            }
            case ENT_WALK -> {
                float on = move(age, -.5F, 4, Ease.SMOOTH), push = wave(age, 14, .07F) * on;
                set(main, Mth.lerp(on, -.6F, aimX + .08F) + push, aimY - in * .14F, 0);
                set(off, Mth.lerp(on, -.6F, aimX + .08F) - push, aimY + in * .14F, 0);
            }
            case ENT_SHOULDER -> {
                float tuck = move(age, -.6F, 2, Ease.SNAP), rest = move(age, SHOULDER, SHOULDER + 5, Ease.SMOOTH);
                set(main, -.85F * tuck * (1 - rest), in * .85F * tuck * (1 - rest), 0);
                set(off, .7F * tuck * (1 - rest), 0, in * .35F * tuck * (1 - rest));
            }

            // ---- The tree's own
            case ENT_HOLD_OUT -> {
                float out = move(age, 0, 5, Ease.SMOOTH), close = move(age, 13, 15.5F, Ease.DRIVE), rest = move(age, 16, 20, Ease.SMOOTH);
                set(main, Mth.lerp(close, -.5F * out, -1.1F) * (1 - .6F * rest), in * .35F * close * (1 - rest), -in * Mth.lerp(close, 1.3F * out, .15F));
                set(off, 0, 0, in * .08F);
            }
            case ENT_CRUMBLE -> {
                float on = move(age, 0, 4, Ease.SMOOTH) * (1 - move(age, 16, 22, Ease.SMOOTH)), rub = wave(age, 3.4F, .14F) * on;
                set(main, -1.2F * on + rub, in * .42F * on, 0);
                set(off, -1.2F * on - rub, -in * .42F * on, 0);
            }
            case ENT_SHAKE_OUT -> {
                float up = move(age, 0, 5, Ease.SMOOTH), rest = move(age, 16, 23, Ease.SMOOTH), shake = wave(age, 3.4F, .2F) * up * (1 - rest);
                set(main, Mth.lerp(rest, -2.65F * up, -.3F) + shake, 0, -in * .35F * up);
                set(off, Mth.lerp(rest, -2.65F * up, -.3F) - shake, 0, in * .35F * up);
            }

            // ---- The Signatures
            case ENT_HEART -> {
                float out = move(age, 0, 5, Ease.SMOOTH), rest = move(age, 12, 18, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(out, -.4F, aimX + .06F), .5F), aimY * out * (1 - rest) + in * .5F * rest, 0);
                set(off, .5F * rest, -in * .5F * rest, in * .08F);
            }
            case ENT_WAIT -> {
                set(main, .5F + breath, in * .5F, 0);
                set(off, .5F + breath, -in * .5F, 0);
            }
            case ENT_ONE_FINGER -> {
                float out = move(age, 0, TAKEN_PUSH / 2F, Ease.SMOOTH), rest = move(age, TAKEN_PUSH, TAKEN_PUSH + 9, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(out, .5F, aimX), -.1F), Mth.lerp(out, in * .5F, aimY) * (1 - rest), 0);
                set(off, .5F * (1 - rest), -in * .5F * (1 - rest), 0);
            }
            case ENT_OPEN_HAND -> {
                float up = move(age, 0, 8, Ease.SMOOTH), fill = Beats.between(age, 8, HANDFUL_FILL), press = move(age, HANDFUL_FILL, HANDFUL_SINK, Ease.DRIVE);
                set(main, Mth.lerp(press, Mth.lerp(up, -.5F, -2.35F - .25F * fill) + breath, -1.75F), in * .1F * (1 - press), 0);
                set(off, Mth.lerp(press, -.35F * up, .35F), 0, in * (.35F + .15F * press) * up);
            }
            case ENT_FIST -> {
                float snap = move(age, 0, 3, Ease.SNAP), wring = move(age, 3, HANDFUL_FIST, Ease.DRIVE), rest = move(age, 12, 18, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(wring, Mth.lerp(snap, -1.75F, -2.1F), -1.35F), -.4F), in * .3F * wring * (1 - rest), 0);
                set(off, .4F * (1 - rest), 0, in * .5F * (1 - rest));
            }

            // ---- The Supers
            case ENT_EVERYTHING -> {
                float gone = HANDS_DOWN + EVERYTHING_OUT, back = gone + EVERYTHING_STILL, home = back + EVERYTHING_BACK;
                float up = move(age, 0, HANDS_UP, Ease.SMOOTH), down = move(age, HANDS_UP, HANDS_DOWN, Ease.DRIVE), haul = move(age, back, back + 4, Ease.SMOOTH),
                        open = move(age, home - 5, home, Ease.DRIVE), rest = move(age, home + 4, home + 14, Ease.SMOOTH);
                float pull = wave(age - back, 13, .45F) * haul * (1 - open), tremble = Mth.sin(time * 2.4F) * .02F * down * (1 - haul);
                float x = Mth.lerp(open, Mth.lerp(haul, Mth.lerp(down, -3 * up, -1.45F), -1.35F), -1.9F) * (1 - .85F * rest), out = 1.05F * open * (1 - rest);
                set(main, x + pull + tremble, 0, -in * (out + .18F * up * (1 - down)));
                set(off, x - pull - tremble, 0, in * (out + .18F * up * (1 - down)));
            }
            case ENT_NOTHING -> {
                float smooth = move(age, 0, 12, Ease.SMOOTH), lower = move(age, 13, 23, Ease.SMOOTH);
                float x = Mth.lerp(lower, Mth.lerp(smooth, -.9F, -1.45F), -.15F);
                set(main, x, in * Mth.lerp(smooth, .4F, -1.15F) * (1 - lower), -in * .3F * lower);
                set(off, x, -in * Mth.lerp(smooth, .4F, -1.15F) * (1 - lower), in * .3F * lower);
            }
            case ENT_GOOD -> {
                float open = move(age, 0, OPENED, Ease.SMOOTH), fill = Beats.between(age, OPENED, GOOD_TAKES - 2), shut = move(age, GOOD_TAKES - 1, GOOD_TAKES + 2.5F, Ease.SNAP);
                float shake = Mth.sin(time * 2.3F) * .025F * shut, wide = (1.15F + .3F * fill) * open * (1 - shut);
                set(main, Mth.lerp(shut, -.45F * open - .35F * fill, -1.2F) + shake, in * .95F * shut, -in * wide);
                set(off, Mth.lerp(shut, -.45F * open - .35F * fill, -1) - shake, -in * .95F * shut, in * wide);
            }
            case ENT_GIVE -> {
                float out = move(age, 4.5F, 8, Ease.DRIVE), rest = move(age, 15, 25, Ease.SMOOTH);
                set(main, Mth.lerp(rest, Mth.lerp(out, -1.05F, aimX + .06F), -.15F), Mth.lerp(out, in * .75F, aimY - in * .12F) * (1 - rest), 0);
                set(off, Mth.lerp(rest, Mth.lerp(out, -.95F, aimX + .1F), -.15F), Mth.lerp(out, -in * .75F, aimY + in * .12F) * (1 - rest), 0);
            }

            // ---- What it costs
            case ENT_GREY -> {
                // Flung stiff from the sides; then both turned over in front of the face, and lowered.
                float stiff = move(age, -.5F, 3, Ease.SNAP), look = move(age, 8, 14, Ease.SMOOTH), rest = move(age, 19, 24, Ease.SMOOTH), shake = Mth.sin(time * 2.9F) * .05F * stiff * (1 - rest);
                set(main, Mth.lerp(rest, Mth.lerp(look, .25F * stiff, -1.35F), -.35F) + shake, in * .3F * look * (1 - rest), -in * .75F * stiff * (1 - look));
                set(off, Mth.lerp(rest, Mth.lerp(look, .25F * stiff, -1.25F), -.35F) - shake, -in * .3F * look * (1 - rest), in * .75F * stiff * (1 - look));
            }
            case ENT_KNEES -> {
                float down = move(age, 0, 6, Ease.DRIVE);
                set(main, -1.05F * down, 0, -in * .1F * down);
                set(off, -.95F * down + breath, -in * .2F * down, 0);
            }
            case ENT_STATUE -> {
                set(main, -1.2F, -in * .12F, 0);
                set(off, -.12F, 0, in * .1F);
            }
            case ENT_AWAKEN -> {
                // Two raised hands, and nothing else.
                float up = move(age, 0, 5, Ease.SNAP), look = move(age, AWAKENED + 9, AWAKENED + 18, Ease.SMOOTH), lower = move(age, AWAKENED + 42, AWAKENED + 50, Ease.SMOOTH);
                // One palm dragged down the other, harder each time; then the other one.
                float wipe = move(age, AWAKENED + 21, AWAKENED + 25, Ease.SMOOTH) * (1 - lower), rub = wipe * Mth.sin((age - AWAKENED) * 1.25F) * (age < AWAKENED + 33 ? 1 : -1);
                float shake = age < AWAKENED ? Mth.sin(time * 2.8F) * .04F * up : 0, jolt = Beats.jolt(age, AWAKENED, 6) * .25F;
                set(main, Mth.lerp(lower, Mth.lerp(look, -2 * up, -1.25F), -.35F) + shake + jolt + .16F * wipe + .15F * rub, in * (Mth.lerp(look, .42F * up, .14F) * (1 - lower) + .4F * wipe), 0);
                set(off, Mth.lerp(lower, Mth.lerp(look, -1.8F * up, -1.2F), -.3F) - shake + jolt + .12F * wipe - .15F * rub, -in * (Mth.lerp(look, .48F * up, .14F) * (1 - lower) + .4F * wipe), 0);
            }
            default -> { }
        }
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }

    // ---- First person

    /** Out to what it touches, just under the crosshair; and waiting at the hip. No roll in either: at this pitch that swings the arm sideways. */
    private static final FirstHand AHEAD = new FirstHand(.38F, -.37F, -.48F, -76, 14, 0), HIP = new FirstHand(.5F, -.6F, -.34F, -76, 4, 0);
    private static final FirstHand TOUCH = AHEAD.by(-.02, .015, -.03), SIDE = new FirstHand(.62F, -.46F, -.46F, -84, -30, 0),
            GROUND = new FirstHand(.36F, -.7F, -.5F, -52, 14, 0), ACROSS = FirstHand.CHEST.by(-.06, .06, -.12).turned(0, 26);

    public static void first(PoseStack stack, HumanoidArm arm, float side, ArmPose pose, float time, float age) {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        boolean main = player == null || arm == player.getMainArm();
        hand(pose, main, time, age).by(0, pose == ArmPose.ENT_STATUE ? 0 : Math.sin(time * .19) * .005, 0).apply(stack, side);
    }

    private static FirstHand hand(ArmPose pose, boolean main, float time, float age) {
        return switch (pose) {
            case ENT_HEEL -> main ? FirstHand.LOW.by(.04, -.06, 0)
                    : HIP.to(TOUCH, move(age, -.8F, THERE, Ease.SNAP)).to(FirstHand.LOW, move(age, LINGERS, LIFTED, Ease.SMOOTH));
            case ENT_BACKHAND -> main ? ACROSS.to(AHEAD.by(.12, .03, 0).turned(0, -20), move(age, -.4F, THERE + .6F, Ease.DRIVE)).to(FirstHand.LOW, move(age, LINGERS, LIFTED, Ease.SMOOTH))
                    : FirstHand.LOW;
            case ENT_PALMS -> HIP.to(TOUCH.by(.02, 0, 0), move(age, -.4F, THERE + .2F, Ease.DRIVE)).to(FirstHand.LOW, move(age, 8, 14, Ease.SMOOTH));
            case ENT_LOW -> main ? HIP.to(AHEAD.by(.02, -.2, .04).turned(18, 0), move(age, -.8F, THERE, Ease.SNAP)).to(FirstHand.LOW, move(age, 5, LIFTED, Ease.SMOOTH)) : FirstHand.GONE;
            case ENT_CUT -> main ? AHEAD.by(.2, .08, .06).turned(18, -34).to(AHEAD.by(-.1, -.06, 0).turned(0, 30), move(age, -.4F, THERE + .4F, Ease.DRIVE)).to(HIP, move(age, 5, LIFTED, Ease.SMOOTH)) : FirstHand.GONE;
            case ENT_INSIDE -> main ? FirstHand.LOW.to(FirstHand.RAISED.by(-.02, -.04, 0), move(age, -.6F, 3, Ease.SNAP)).to(FirstHand.LOW, move(age, 5, 10, Ease.SMOOTH)) : FirstHand.LOW;
            case ENT_ALONG -> main ? AHEAD.by(-.08, .06, .02).turned(0, 24).to(SIDE, move(age, 1, 10, Ease.SMOOTH)).to(FirstHand.LOW, move(age, 10, 14, Ease.SMOOTH)) : FirstHand.LOW;

            case ENT_PRINT, ENT_BACK, ENT_KEEP, ENT_HEART -> {
                if (!main) yield FirstHand.LOW.by(.05, -.12, 0);
                if (pose == ArmPose.ENT_KEEP) yield TOUCH.by(0, 0, -.03 * Beats.settled(age, 12));
                float off = pose == ArmPose.ENT_HEART ? 12 : PRINT_LANDS + 3;
                yield HIP.to(TOUCH, move(age, 0, PRINT_LANDS, pose == ArmPose.ENT_BACK ? Ease.DRIVE : Ease.SMOOTH)).to(TOUCH.by(.05, .1, .1).turned(14, 0), move(age, off, off + 3, Ease.SMOOTH))
                        .to(FirstHand.LOW, move(age, off + 2, off + 6, Ease.SMOOTH));
            }
            case ENT_VAULT -> main ? AHEAD.by(-.02, -.1, .02).turned(26, 4).to(FirstHand.GONE, move(age, VAULT * .6F, VAULT + 3, Ease.SMOOTH)) : FirstHand.WIDE;
            case ENT_TRAIL -> main ? FirstHand.LOW.to(SIDE.by(.06, .02, 0).turned(0, -16), move(age, -.5F, 3, Ease.SNAP)).to(FirstHand.LOW, move(age, TRAIL, TRAIL + 4, Ease.SMOOTH)) : FirstHand.LOW;
            case ENT_QUIET -> main ? FirstHand.GONE.to(FirstHand.LOW.by(-.14, -.02, -.08).turned(-14, 26), move(age, 0, PRINT_LANDS, Ease.SMOOTH)).to(FirstHand.GONE, move(age, PRINT_LANDS + 1, OFF, Ease.SMOOTH)) : FirstHand.GONE;
            case ENT_CATCH -> main ? FirstHand.LOW.to(FirstHand.OPEN.by(-.14, .04, -.02).turned(0, 14), move(age, -.6F, 2, Ease.SNAP)).to(FirstHand.LOW, move(age, CATCH, CATCH + 4, Ease.SMOOTH)) : FirstHand.LOW;
            case ENT_CAUGHT -> main ? FirstHand.OPEN.by(-.14, .04, -.02).turned(0, 14).to(FirstHand.CHEST.by(.04, .14, .02), Beats.between(age, 0, 2.5F) * (1 - move(age, 3, 8, Ease.SMOOTH))).to(FirstHand.LOW, move(age, 11, 16, Ease.SMOOTH))
                    : FirstHand.LOW.to(FirstHand.CHEST.by(.06, .02, -.06), Beats.between(age, 1, 5) * (1 - move(age, 11, 16, Ease.SMOOTH)));
            case ENT_SHIELD -> FirstHand.LOW.to(FirstHand.OPEN.by(-.04 + .003 * Math.sin(time * 1.9), .02, -.02), move(age, -.6F, 3, Ease.SNAP));
            case ENT_SOFTEN -> FirstHand.LOW.to(GROUND.by(.06, .06, -.04), move(age, 0, 5, Ease.SMOOTH));
            case ENT_SNATCH -> main ? HIP.to(TOUCH.by(-.08, 0, 0).turned(0, 16), move(age, -.6F, 1.6F, Ease.SNAP)).to(HIP.by(-.03, .03, .04), move(age, 2, 4.5F, Ease.DRIVE)).to(FirstHand.LOW, move(age, 8, 13, Ease.SMOOTH)) : FirstHand.LOW;
            case ENT_STAND_IN -> main ? FirstHand.LOW.to(FirstHand.OPEN.by(-.12, .02, -.04).turned(0, 12), move(age, -.6F, 2.5F, Ease.SNAP)).to(FirstHand.LOW, move(age, 13, 18, Ease.SMOOTH)) : FirstHand.WIDE;
            case ENT_SHAKE -> main ? TOUCH.by(0, -.06 + .035 * Beats.wave(age, 9, 1), .04) : FirstHand.GONE;
            case ENT_TAKE -> main ? HIP.to(TOUCH, move(age, 0, 3, Ease.SMOOTH)).to(FirstHand.CHEST.by(-.04, 0, .04), move(age, 4, TAKE, Ease.DRIVE)).to(FirstHand.LOW, move(age, 14, 21, Ease.SMOOTH))
                    : FirstHand.GONE.to(FirstHand.CHEST.by(.02, -.04, 0), move(age, TAKE - 1, TAKE + 3, Ease.SNAP)).to(FirstHand.LOW, move(age, 14, 21, Ease.SMOOTH));

            case ENT_PALM_DOWN -> main ? HIP.to(GROUND, move(age, 0, EntropyGeometry.PALM_DOWN, Ease.DRIVE)).to(FirstHand.LOW, move(age, 12, 18, Ease.SMOOTH)) : FirstHand.GONE;
            case ENT_KNEEL -> main ? GROUND : FirstHand.GONE.to(GROUND, move(age, 0, 7, Ease.SMOOTH));
            case ENT_CAVE -> HIP.to(GROUND.by(-.02, 0, -.06), move(age, 0, 3, Ease.DRIVE));
            case ENT_STOMP -> FirstHand.LOW.to(FirstHand.RAISED.by(.12, 0, 0), move(age, 0, 4, Ease.SNAP));
            case ENT_STRIDE -> main ? FirstHand.LOW.to(SIDE.by(-.02, -.2, 0).turned(26, 0), move(age, -.5F, 4, Ease.SNAP)).to(FirstHand.LOW, move(age, 9, 14, Ease.SMOOTH)) : FirstHand.GONE;
            case ENT_WALL -> main ? HIP.to(TOUCH, move(age, 0, 6, Ease.SMOOTH)).to(FirstHand.LOW, move(age, 15, 21, Ease.SMOOTH)) : FirstHand.LOW;
            case ENT_POINT -> main ? HIP.to(TOUCH, move(age, 0, 4, Ease.SMOOTH)).to(TOUCH.by(.02, -.22, .04).turned(30, 0), move(age, 4.6F, 6.8F, Ease.DRIVE)).to(FirstHand.LOW, move(age, 9, 14, Ease.SMOOTH)) : FirstHand.LOW;
            case ENT_CLIMB -> FirstHand.RAISED.by(-.06, .06 * Beats.wave(age, 20, main ? 1 : -1), -.04);

            case ENT_TRIP -> main ? HIP.to(GROUND.by(-.04, .06, -.04), move(age, -.5F, 4, Ease.DRIVE)).to(HIP.by(0, .12, 0), move(age, 4, 7, Ease.SNAP)).to(FirstHand.LOW, move(age, 9, 15, Ease.SMOOTH)) : FirstHand.GONE;
            case ENT_KNOCK -> main ? HIP.to(HIP.by(0, .02, .1), move(age, 0, KNOCK_LANDS - 1.4F, Ease.SMOOTH)).to(TOUCH.by(0, 0, -.05), move(age, KNOCK_LANDS - 1.4F, KNOCK_LANDS, Ease.DRIVE)).to(FirstHand.LOW, move(age, 9, 14, Ease.SMOOTH)) : FirstHand.LOW;
            case ENT_HOOK -> main ? HIP.to(TOUCH, move(age, 0, HOOK_LANDS - 2, Ease.SMOOTH)).to(HIP.by(-.02, .06, .06), move(age, HOOK_LANDS - 1.5F, HOOK_LANDS + .6F, Ease.DRIVE)).to(FirstHand.LOW, move(age, 11, 16, Ease.SMOOTH))
                    : FirstHand.LOW.to(TOUCH.by(.02, -.06, .06), move(age, HOOK_LANDS - 1.5F, HOOK_LANDS + .6F, Ease.DRIVE) * (1 - move(age, 9, 14, Ease.SMOOTH)));
            case ENT_KICK -> FirstHand.LOW.by(.05, 0, 0);
            case ENT_SCRAPE -> main ? ACROSS.to(ACROSS.by(.02, .02, -.08), move(age, 1, WIPED, Ease.SMOOTH)).to(TOUCH, move(age, WIPED, SCRAPE, Ease.DRIVE)).to(FirstHand.LOW, move(age, 11, 16, Ease.SMOOTH))
                    : AHEAD.by(.02, -.06, .04).turned(0, 18).to(FirstHand.GONE, move(age, WIPED, SCRAPE + 1, Ease.SMOOTH));
            case ENT_THROW -> main ? HIP.to(FirstHand.UP, move(age, 0, WIPED, Ease.SMOOTH)).to(TOUCH.by(0, -.04, 0), move(age, WIPED, SCRAPE, Ease.DRIVE)).to(FirstHand.LOW, move(age, 10, 16, Ease.SMOOTH)) : FirstHand.LOW;
            case ENT_SCATTER -> FirstHand.RAISED.to(FirstHand.WIDE, move(age, 0, 4, Ease.DRIVE)).to(FirstHand.LOW, move(age, 10, 16, Ease.SMOOTH));

            case ENT_LEAN -> HIP.to(TOUCH.by(.02 + .003 * Math.sin(time * 2.1), -.02, -.02), move(age, -.5F, 3, Ease.SNAP));
            case ENT_THROUGH -> FirstHand.LOW.to(TOUCH.by(-.02, 0, 0), move(age, -.5F, 4, Ease.SMOOTH)).to(FirstHand.WIDE, move(age, 4, 8, Ease.SNAP)).to(FirstHand.LOW, move(age, 9, 15, Ease.SMOOTH));
            case ENT_WALK -> TOUCH.by(.03, -.03, .02 * Beats.wave(age, 14, main ? 1 : -1));
            case ENT_SHOULDER -> main ? FirstHand.LOW.to(FirstHand.CHEST.by(-.02, .06, -.02).turned(0, 20), move(age, -.6F, 2, Ease.SNAP)).to(FirstHand.LOW, move(age, SHOULDER, SHOULDER + 5, Ease.SMOOTH)) : FirstHand.GONE;

            case ENT_HOLD_OUT -> main ? FirstHand.LOW.to(SIDE, move(age, 0, 5, Ease.SMOOTH)).to(AHEAD.by(.06, -.04, .06), move(age, 13, 15.5F, Ease.DRIVE)).to(HIP, move(age, 16, 20, Ease.SMOOTH)) : FirstHand.GONE;
            case ENT_CRUMBLE -> FirstHand.LOW.to(FirstHand.CHEST.by(-.02 + .025 * Beats.wave(age, 3.4F, main ? 1 : -1), .02, -.12), move(age, 0, 4, Ease.SMOOTH)).to(FirstHand.LOW, move(age, 16, 22, Ease.SMOOTH));
            case ENT_SHAKE_OUT -> FirstHand.LOW.to(FirstHand.RAISED.by(0, .03 * Beats.wave(age, 3.4F, main ? 1 : -1), 0), move(age, 0, 5, Ease.SMOOTH)).to(FirstHand.LOW, move(age, 16, 23, Ease.SMOOTH));

            case ENT_WAIT, ENT_KNEES -> pose == ArmPose.ENT_KNEES && main ? FirstHand.LOW.to(GROUND, move(age, 0, 6, Ease.DRIVE)) : FirstHand.GONE;
            case ENT_ONE_FINGER -> main ? FirstHand.GONE.to(TOUCH, move(age, 0, TAKEN_PUSH / 2F, Ease.SMOOTH)).to(FirstHand.LOW, move(age, TAKEN_PUSH, TAKEN_PUSH + 9, Ease.SMOOTH)) : FirstHand.GONE;
            case ENT_OPEN_HAND -> main ? FirstHand.LOW.to(FirstHand.RAISED.by(-.1, 0, -.06), move(age, 0, 8, Ease.SMOOTH)).to(FirstHand.OPEN.by(-.1, -.02, -.06).turned(20, 10), move(age, HANDFUL_FILL, HANDFUL_SINK, Ease.DRIVE)) : FirstHand.LOW;
            case ENT_FIST -> main ? FirstHand.OPEN.by(-.1, -.02, -.06).turned(20, 10).to(AHEAD.by(0, .06, .06), move(age, 0, 3, Ease.SNAP)).to(HIP.by(-.1, .04, -.1), move(age, 3, HANDFUL_FIST, Ease.DRIVE)).to(FirstHand.LOW, move(age, 12, 18, Ease.SMOOTH)) : FirstHand.LOW;

            case ENT_EVERYTHING -> {
                float back = HANDS_DOWN + EVERYTHING_OUT + EVERYTHING_STILL, home = back + EVERYTHING_BACK, haul = move(age, back, back + 4, Ease.SMOOTH) * (1 - move(age, home - 5, home, Ease.SMOOTH));
                yield FirstHand.LOW.to(FirstHand.RAISED.by(-.02, .02, 0), move(age, 0, HANDS_UP, Ease.SMOOTH)).to(GROUND, move(age, HANDS_UP, HANDS_DOWN, Ease.DRIVE))
                        .to(GROUND.by(0, .1 + .09 * Beats.wave(age - back, 13, main ? 1 : -1), .05), haul)
                        .to(FirstHand.WIDE, move(age, home - 5, home, Ease.DRIVE)).to(FirstHand.LOW, move(age, home + 4, home + 14, Ease.SMOOTH));
            }
            case ENT_NOTHING -> FirstHand.CHEST.to(FirstHand.OPEN.by(.12, 0, 0).turned(0, -14), move(age, 0, 12, Ease.SMOOTH)).to(FirstHand.LOW, move(age, 13, 23, Ease.SMOOTH));
            case ENT_GOOD -> FirstHand.LOW.to(FirstHand.WIDE.by(-.12, .1, -.05).turned(0, 14), move(age, 0, OPENED, Ease.SMOOTH)).to(FirstHand.CHEST.by(-.02 + .004 * Math.sin(time * 2.3), 0, .02), move(age, GOOD_TAKES - 1, GOOD_TAKES + 2.5F, Ease.SNAP));
            case ENT_GIVE -> FirstHand.CHEST.to(TOUCH.by(.02, 0, -.03), move(age, 4.5F, 8, Ease.DRIVE)).to(FirstHand.LOW, move(age, 15, 25, Ease.SMOOTH));

            // Flung stiff at the edges, then both turned over in front of them.
            case ENT_GREY -> FirstHand.WIDE.to(FirstHand.OPEN.by(-.1 + .004 * Math.sin(time * 2.9), -.08, .04).turned(18, 20), move(age, 8, 14, Ease.SMOOTH)).to(FirstHand.LOW, move(age, 19, 24, Ease.SMOOTH));
            case ENT_STATUE -> main ? AHEAD.by(.06, -.06, .02) : FirstHand.LOW;
            case ENT_AWAKEN -> FirstHand.LOW.to(FirstHand.OPEN.by(-.1 + (age < AWAKENED ? .005 * Math.sin(time * 2.8) : 0), .05, .02).turned(-4, 18), move(age, 0, 5, Ease.SNAP))
                    .to(FirstHand.OPEN.by(-.1, -.1, .04).turned(18, 20), move(age, AWAKENED + 9, AWAKENED + 18, Ease.SMOOTH))
                    .to(FirstHand.OPEN.by(-.24, -.12 + (main ? .05 : -.05) * Math.sin((age - AWAKENED) * 1.25), .02).turned(26, 30), move(age, AWAKENED + 21, AWAKENED + 25, Ease.SMOOTH)).to(FirstHand.LOW, move(age, AWAKENED + 42, AWAKENED + 50, Ease.SMOOTH));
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

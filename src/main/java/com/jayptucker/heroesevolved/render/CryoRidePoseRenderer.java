package com.jayptucker.heroesevolved.render;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.CryoRideClient;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import java.util.HashMap;
import java.util.Map;

/**
 * Glacier Ride's body: a speed skater. Pulling away it pushes off each foot in turn, out to the side and back, with the
 * arms swinging against the legs and the weight rolling over the gliding foot; as momentum builds it folds lower into a
 * tuck with the off hand behind the back (the main hand too, at full glide); in a carve it banks into the turn and the
 * inside hand trails toward the ice; a leap draws the knees up, throws the arms wide and turns the body once round in the
 * air; a landing is taken on one foot forward and one back. The whole body leans here, about the hips; the legs are set
 * back under it and the head kept on the way ahead in {@code PowerArmPoses}, both from this same {@link Stance}, so the
 * feet stay on the ice. The rider's camera never moves.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class CryoRidePoseRenderer {
    /** Height of the hips (model pivot), in blocks. */
    private static final float HIP = .7F;
    private static final Map<Integer, Float> BANK = new HashMap<>(), GLIDE = new HashMap<>(), SPIN = new HashMap<>();
    private static final Map<Integer, Stance> LAST = new HashMap<>();
    private CryoRidePoseRenderer() {}

    /**
     * The skater this frame. Whole-body turns are in degrees ({@code lean} forward, {@code bank} toward the player's right,
     * {@code spin} about the vertical) and {@code drop} in blocks; the limbs are model angles in radians, relative to the
     * leaning body.
     */
    public record Stance(float lean, float bank, float spin, float drop,
                         float rightLegX, float rightLegZ, float leftLegX, float leftLegZ,
                         float rightArmX, float rightArmZ, float leftArmX, float leftArmZ, float age) {
        public float leanRadians() { return lean * Mth.DEG_TO_RAD; }
    }

    /** Worked out once a frame (the smoothing moves only then); later asks in the same frame get the same answer. */
    public static Stance stance(Player player, float partial) {
        int id = player.getId();
        float age = player.tickCount + partial;
        Stance last = LAST.get(id);
        if (last != null && last.age == age) return last;
        float speed = CryoRideClient.speed(id), speedFrac = Mth.clamp(speed / 1.4F, 0, 1);
        float glide = GLIDE.getOrDefault(id, 0F);
        glide += (CryoRideClient.glide(id) - glide) * .1F;
        GLIDE.put(id, glide);
        float tuck = smooth(.25F, .85F, glide), push = CryoRideClient.stridePush(speed, glide);
        float leapAge = CryoRideClient.leapAge(id, partial), air = leapAge < 0 ? 0 : smooth(0, 3, leapAge);
        float landed = CryoRideClient.sinceLanding(id, partial);
        float dip = landed >= 10 ? 0 : Mth.clamp(landed / 1.5F, 0, 1) * (1 - smooth(1.5F, 10, landed));

        // Lean into the speed, lower still in the tuck; compact in the air.
        float lean = Mth.lerp(air, 6 + 14 * speedFrac + 12 * tuck, 16) + 10 * dip;
        // Bank into the turn (turning right leans right), and roll the weight over the gliding foot.
        float turn = Mth.wrapDegrees(player.getYRot() - player.yRotO);
        float bank = BANK.getOrDefault(id, 0F);
        bank = Mth.lerp(.25F, bank, Mth.clamp(turn * 3.5F, -28, 28) * Math.max(.3F, speedFrac) * (1 - air));
        BANK.put(id, bank);
        float s = Mth.sin(age * Mth.TWO_PI / CryoRideClient.STRIDE_TICKS);
        float shift = -4 * push * s * (1 - air);
        // One turn round in the air, the way you were carving (or to the left on a straight).
        float spin = 0;
        if (leapAge >= 0) {
            float sign = SPIN.computeIfAbsent(id, k -> Math.abs(BANK.getOrDefault(k, 0F)) > 3 ? -Math.signum(BANK.get(k)) : 1);
            spin = 360 * smooth(1, 15, leapAge) * sign;
        } else SPIN.remove(id);

        float theta = lean * Mth.DEG_TO_RAD;
        // Legs: the pushing foot goes out and back, the gliding one a touch forward; knees up in the air; a landing
        // takes one foot forward and one back.
        float rPush = Math.max(0, s) * push, lPush = Math.max(0, -s) * push;
        float rx = -theta + .55F * rPush - .12F * lPush - .15F * tuck, lx = -theta + .55F * lPush - .12F * rPush + .1F * tuck;
        float rz = .06F + .42F * rPush, lz = -.06F - .42F * lPush;
        rx = Mth.lerp(air, rx, -theta - 1.0F) - .55F * dip;
        lx = Mth.lerp(air, lx, -theta - .75F) + .45F * dip;
        rz = Mth.lerp(air, rz, .12F);
        lz = Mth.lerp(air, lz, -.12F);
        // The hips come down by what the planted (longer-reaching) leg needs, so neither foot sinks; none in the air.
        float reach = Math.max(12 * Mth.cos(rx + theta) * Mth.cos(rz), 12 * Mth.cos(lx + theta) * Mth.cos(lz));
        float drop = (12 - reach) / 16 * .9375F * (1 - air);

        // Arms: swinging against the legs; folded behind the back in the tuck; the inside hand trailing in a carve;
        // flung wide in the air; forward to catch a landing.
        boolean leftHanded = player.getMainArm() == HumanoidArm.LEFT;
        float swing = .95F * push;
        float rax = -theta - swing * s + .1F, lax = -theta + swing * s + .1F;
        float raz = .12F + .1F * push, laz = -.12F - .1F * push;
        float rTuck = tuck * (leftHanded ? 1 : .6F), lTuck = tuck * (leftHanded ? .6F : 1);
        rax = Mth.lerp(rTuck, rax, .7F); raz = Mth.lerp(rTuck, raz, -.35F);
        lax = Mth.lerp(lTuck, lax, .7F); laz = Mth.lerp(lTuck, laz, .35F);
        float carve = Mth.clamp(Math.abs(bank) / 22, 0, 1) * (1 - air);
        if (bank > 0) { rax = Mth.lerp(carve, rax, -theta + .25F); raz = Mth.lerp(carve, raz, .9F); }
        else { lax = Mth.lerp(carve, lax, -theta + .25F); laz = Mth.lerp(carve, laz, -.9F); }
        rax = Mth.lerp(air, rax, -theta - .3F); raz = Mth.lerp(air, raz, 1.25F);
        lax = Mth.lerp(air, lax, -theta - .3F); laz = Mth.lerp(air, laz, -1.25F);
        rax = Mth.lerp(dip, rax, -theta - .9F); raz = Mth.lerp(dip, raz, .35F);
        lax = Mth.lerp(dip, lax, -theta - .9F); laz = Mth.lerp(dip, laz, -.35F);

        Stance stance = new Stance(lean, bank + shift, spin, drop, rx, rz, lx, lz, rax, raz, lax, laz, age);
        LAST.put(id, stance);
        return stance;
    }

    private static float smooth(float from, float to, float v) {
        float k = Mth.clamp((v - from) / (to - from), 0, 1);
        return k * k * (3 - 2 * k);
    }

    // Last, so a handler that hides or replaces this body has already spoken (see PoseBracket).
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void pre(RenderPlayerEvent.Pre event) {
        var player = event.getEntity();
        if (!CryoRideClient.isRiding(player.getId()) || !player.isAlive()) return;
        float partial = event.getPartialTick();
        Stance s = stance(player, partial);
        float yaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
        var pose = event.getPoseStack();
        PoseBracket.open(pose, player, PoseBracket.Kind.PLAYER);
        // Turned in the body's own frame: forward is the way it faces, and the turns are undone before vanilla's yaw.
        pose.translate(0, HIP - s.drop(), 0);
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.mulPose(Axis.YP.rotationDegrees(s.spin()));
        pose.mulPose(Axis.ZP.rotationDegrees(s.bank()));
        pose.mulPose(Axis.XP.rotationDegrees(s.lean()));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.translate(0, -HIP, 0);
    }
    @SubscribeEvent public static void post(RenderPlayerEvent.Post event) {
        PoseBracket.close(event.getPoseStack(), event.getEntity(), PoseBracket.Kind.PLAYER);
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) { BANK.clear(); GLIDE.clear(); SPIN.clear(); LAST.clear(); }
    }
}

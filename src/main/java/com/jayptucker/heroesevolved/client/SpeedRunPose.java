package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.motion.BodyPose;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.render.PoseBracket;
import com.jayptucker.heroesevolved.speed.SpeedMotion;
import com.jayptucker.heroesevolved.speed.SpeedMovement;
import com.jayptucker.heroesevolved.speed.WakeGeometry;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * A speedster's run: long and low. All of them tips forward from the feet, further the faster they go, over quick deep strides with the
 * hands like blades; the head never moves. In a corner they lie right over on the inside, one hand down by the floor and the other out to
 * hold it there. Only while the power's running them: an ordinary sprint is vanilla's.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class SpeedRunPose {
    /** {@code k} how far into the run's own shape (0 is standing), {@code phase} the swing of the legs, {@code bank} how far over, in radians (+ to their right). */
    public record Stride(float k, float phase, float bank) {
        /** How far the whole of them's tipped, in radians, and how much lower they are, in blocks. */
        public float tip() { return (.06F + .22F * k) * Math.min(1, k * 5); }
        public float down() { return .1F * k + .16F * Math.min(1, Math.abs(bank)); }
    }
    private static final class Runner { float k, kWas, phase, phaseWas, bank, bankWas; Vec3 way; }
    private static final Map<Integer, Runner> RUNNERS = new HashMap<>();

    private SpeedRunPose() {}

    public static Stride of(LivingEntity body, float partial) {
        Runner r = RUNNERS.get(body.getId());
        if (r == null || r.k <= 0 && r.kWas <= 0) return null;
        return new Stride(Mth.lerp(partial, r.kWas, r.k), Mth.lerp(partial, r.phaseWas, r.phase), Mth.lerp(partial, r.bankWas, r.bank));
    }
    public static boolean running(LivingEntity body) { return of(body, 1) != null; }

    // After client/ClientWakes has worked out how fast they're going.
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        for (ClientWakes.Shown s : ClientWakes.all()) {
            if (!(s.body() instanceof Player p)) continue;
            Vec3 moved = new Vec3(p.getX() - p.xo, 0, p.getZ() - p.zo);
            double far = moved.length();
            boolean up = SpeedMovement.accelerating(p) && p.isSprinting() && far > .3 && !p.isShiftKeyDown() && !p.isSwimming() && !p.isVisuallySwimming() && !p.getAbilities().flying && ClientArmPoseState.get(p.getId()) != ArmPose.SPEED_WALL_RUN;
            Runner r = RUNNERS.get(s.runner);
            if (r == null) { if (!up) continue; RUNNERS.put(s.runner, r = new Runner()); }
            r.kWas = r.k; r.phaseWas = r.phase; r.bankWas = r.bank;
            // Never quite as many steps as the ground wants: past a pace they're long ones.
            r.phase += (float) Math.min(1.15, far * 1.15);
            float pace = Mth.clamp((float) ((far - WakeGeometry.JOG) / (WakeGeometry.FLAT_OUT - WakeGeometry.JOG)), .2F, 1);
            r.k += ((up ? pace : 0) - r.k) * (up ? .3F : .45F);
            if (!up && r.k < .03F) r.k = 0;
            float bend = 0;
            if (up) {
                Vec3 way = moved.normalize();
                if (r.way != null) bend = (float) (Mth.wrapDegrees(yaw(way) - yaw(r.way)) * Mth.DEG_TO_RAD * 1.6);
                r.way = way;
            }
            r.bank += (Mth.clamp(bend, -.8F, .8F) * r.k - r.bank) * .3F;
            if (r.k == 0 && r.kWas == 0) RUNNERS.remove(s.runner);
        }
        RUNNERS.keySet().removeIf(id -> !(mc.level.getEntity(id) instanceof Player));
    }
    private static float yaw(Vec3 way) { return (float) (Math.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90; }

    /** The limbs of a stride on a model: {@code arms} false leaves the arms to what they hold. */
    public static void limbs(PlayerModel<?> m, Stride s, boolean arms) {
        float k = s.k, w = Math.min(1, k * 5), ph = Mth.sin(s.phase), reach = .75F + .4F * k;
        ease(m.rightLeg, -(reach * ph) - .16F * k, 0, .02F, w);
        ease(m.leftLeg, reach * ph - .16F * k, 0, -.02F, w);
        if (arms) {
            // Straight up and straight back, in past the chest and out behind, flat as knives.
            float drive = .8F + .45F * k;
            ease(m.rightArm, .1F + drive * ph, -.3F * k * Math.max(0, -ph), .1F + .08F * Math.max(0, ph), w);
            ease(m.leftArm, .1F - drive * ph, .3F * k * Math.max(0, ph), -.1F - .08F * Math.max(0, -ph), w);
            // On a corner: the inside one's down by the floor, and the outside one's holding them up.
            float over = Mth.clamp(Math.abs(s.bank) * 2.6F - .25F, 0, 1);
            if (over > 0) {
                boolean right = s.bank > 0;
                ease(right ? m.rightArm : m.leftArm, -.2F, 0, right ? .45F : -.45F, over);
                ease(right ? m.leftArm : m.rightArm, -.35F, 0, right ? -1.25F : 1.25F, over);
            }
        }
        m.head.xRot -= s.tip() * .9F;
        m.head.zRot -= s.bank * .6F;
        m.hat.copyFrom(m.head);
    }
    private static void ease(ModelPart part, float x, float y, float z, float w) {
        part.xRot = Mth.lerp(w, part.xRot, x); part.yRot = Mth.lerp(w, part.yRot, y); part.zRot = Mth.lerp(w, part.zRot, z);
    }
    /** Each shoulder going after its own hand; never a fold at the waist. {@code main}: 1 for a right-handed body, -1 for a left-handed one. */
    public static BodyPose torso(Stride s, float main) { return s.k <= .01F ? BodyPose.NONE : BodyPose.torso(3 + 5 * s.k, -15 * s.k * Mth.sin(s.phase) * main, 0).head(0, 0); }
    /** Tips a whole body standing at the stack's origin, facing {@code yaw}, from its feet. */
    public static void lean(PoseStack pose, Stride s, float yaw) {
        pose.translate(0, -s.down(), 0);
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.mulPose(Axis.ZP.rotation(s.bank));
        pose.mulPose(Axis.XP.rotation(s.tip()));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
    }

    // ---- On the runner
    static boolean apply(PlayerModel<?> model, LivingEntity body, float ageInTicks) {
        Stride s = of(body, Mth.clamp(ageInTicks - body.tickCount, 0, 1));
        if (s == null) return false;
        limbs(model, s, body.attackAnim <= 0 && !body.isUsingItem());
        return true;
    }
    /** The run under a gesture made on the way: its legs, for the gesture to put its own arms over. False for one made standing, and for somebody who isn't running. */
    static boolean under(PlayerModel<?> model, ArmPose pose, int id, float time) {
        if (!SpeedMotion.strides(pose) || Minecraft.getInstance().level == null || !(Minecraft.getInstance().level.getEntity(id) instanceof LivingEntity body)) return false;
        Stride s = of(body, Mth.clamp(time - body.tickCount, 0, 1));
        if (s != null) limbs(model, s, false);
        return s != null;
    }
    static BodyPose torso(LivingEntity body, float partial) { Stride s = of(body, partial); return s == null ? BodyPose.NONE : torso(s, body.getMainArm() == HumanoidArm.RIGHT ? 1 : -1); }

    @SubscribeEvent(priority = EventPriority.LOWEST) public static void pre(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        // A gesture turns the whole of them itself (SpeedMotion.whole).
        if (!player.isAlive() || ClientArmPoseState.get(player.getId()) != null) return;
        Stride s = of(player, event.getPartialTick());
        if (s == null) return;
        PoseBracket.open(event.getPoseStack(), player, PoseBracket.Kind.PLAYER);
        lean(event.getPoseStack(), s, Mth.rotLerp(event.getPartialTick(), player.yBodyRotO, player.yBodyRot));
    }
    @SubscribeEvent public static void post(RenderPlayerEvent.Post event) { PoseBracket.close(event.getPoseStack(), event.getEntity(), PoseBracket.Kind.PLAYER); }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) { if (event.getLevel().isClientSide()) RUNNERS.clear(); }
}

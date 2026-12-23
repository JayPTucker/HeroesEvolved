package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.motion.BodyPose;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.redshift.RedshiftGeometry;
import com.jayptucker.heroesevolved.redshift.RedshiftMotion;
import com.jayptucker.heroesevolved.redshift.RedshiftService;
import com.jayptucker.heroesevolved.render.PoseBracket;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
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
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * A Redshift's run: tall, one long line from heel to head tipped into the way they go (never bent at the waist, which is how
 * the game draws somebody sneaking), long skater's strides and never a blur of legs, each arm
 * driving forward with the other side's leg and never further back than the line of the back, banked into every bend. The
 * same stride poses the runner and every late image they leave ({@link #limbs}, {@link #lean}), so an image is them as
 * they were. Only while the power is running them; an ordinary sprint is vanilla's.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class RedshiftRunPose {
    /** A stride: {@code k} how far into the run's own shape (0 is standing), {@code phase} the swing of the legs, {@code turn} the bend (radians, + right). */
    public record Stride(float k, float phase, float turn) {
        public static final Stride STILL = new Stride(0, 0, 0);
        /**
         * How far the torso folds and the whole body tips, in radians, and banks. The lean is the whole body's: vanilla's sneak
         * is a torso folded half a radian over straight legs, and a run folded nearly that far read as one (Jay, December 23, 2026).
         */
        public float fold() { return (.05F + .09F * k) * Math.min(1, k * 5); }
        public float tumble() { return (.05F + .2F * k) * Math.min(1, k * 5); }
        public float roll() { return Mth.clamp(turn * 1.1F, -.85F, .85F) * k; }
    }

    private static final class Runner {
        float phase, phaseWas, k, kWas, turn, turnWas, bank, bankWas;
        Vec3 at, way;
        /** Going flat out, whatever their pace. */
        boolean line;
    }
    private static final Map<Integer, Runner> RUNNERS = new HashMap<>();

    private RedshiftRunPose() {}

    /** The runner's stride now, or null when the power isn't running them. */
    public static Stride of(LivingEntity body, float partial) {
        Runner r = RUNNERS.get(body.getId());
        if (r == null || r.k <= 0 && r.kWas <= 0) return null;
        return new Stride(Mth.lerp(partial, r.kWas, r.k), Mth.lerp(partial, r.phaseWas, r.phase), Mth.lerp(partial, r.turnWas, r.turn) + Mth.lerp(partial, r.bankWas, r.bank));
    }
    public static boolean running(LivingEntity body) { return of(body, 1) != null; }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.isPaused()) return;
        for (ClientReserves.Held held : ClientReserves.of("redshift")) {
            if (!(mc.level.getEntity(held.entity) instanceof LivingEntity body)) { RUNNERS.remove(held.entity); continue; }
            ArmPose gesture = ClientArmPoseState.get(held.entity);
            // A pass is made at a run too, whatever carries them.
            boolean passing = gesture != null && RedshiftMotion.strides(gesture), up = (held.flag(RedshiftService.RUNNING) || passing) && !body.isPassenger() && !body.isShiftKeyDown() && !body.isFallFlying() && !body.isSwimming() && body.isAlive();
            Runner r = RUNNERS.get(held.entity);
            if (r == null) { if (!up) continue; RUNNERS.put(held.entity, r = new Runner()); }
            r.phaseWas = r.phase; r.kWas = r.k; r.turnWas = r.turn; r.bankWas = r.bank;
            Vec3 at = body.position(), moved = r.at == null ? Vec3.ZERO : at.subtract(r.at).multiply(1, 0, 1);
            double far = Math.min(4, moved.length());
            r.at = at;
            r.phase += RedshiftGeometry.stride(far);
            ClientRoads.Strand road = ClientRoads.laying(held.entity);
            // Straight Line is flat out by its name. In a story scene's slowed time it covers little ground, and is the same run
            // stretched out, through whatever they do on the way (somebody caught up in their arms), until they stop.
            r.line = passing && far > .05 && (r.line || gesture == ArmPose.RS_LINE);
            float pace = held.flag(RedshiftService.FLAT) || r.line ? 1 : Mth.clamp((float) (far - .3) / .9F, passing ? 0 : .25F, passing ? 1 : .85F);
            r.k += ((up ? pace : 0) - r.k) * (up ? .28F : .5F);
            if (!up && r.k < .03F) r.k = 0;
            float bend = 0;
            if (far > .12) {
                Vec3 way = moved.normalize();
                // How far round they go in each block and a half, whatever their speed.
                if (r.way != null) bend = Mth.wrapDegrees(RedshiftGeometry.yaw(way) - RedshiftGeometry.yaw(r.way)) * Mth.DEG_TO_RAD * (float) (1.2 / Math.max(.4, far));
                r.way = way;
            }
            r.turn += (Mth.clamp(bend, -.8F, .8F) - r.turn) * .35F;
            r.bank += ((held.flag(RedshiftService.BANK_RIGHT) ? -.9F : held.flag(RedshiftService.BANK_LEFT) ? .9F : 0) - r.bank) * .4F;
            if (r.k == 0 && r.kWas == 0) RUNNERS.remove(held.entity);
        }
        RUNNERS.keySet().removeIf(id -> ClientReserves.get(id, "redshift") == null);
    }

    // ---- The shape

    /** How far past the line of the back an arm swings, in radians. */
    private static final float BACK = .1F;

    /**
     * The limbs of a stride on a model, over whatever is there: {@code arms} false leaves the arms to what they hold.
     * An arm swings up in front of the chest and back to the hip, and stops there: {@code BACK} past the line of the back is
     * as far behind them as it ever goes. The head looks back up to where they go, whatever
     * the body does under it.
     */
    public static void limbs(PlayerModel<?> m, Stride s, boolean arms) {
        float k = s.k, w = Math.min(1, k * 5), ph = Mth.sin(s.phase);
        float reach = .5F + .55F * k, drive = .4F + .45F * k, down = BACK - drive;
        ease(m.rightLeg, -(reach * ph + .1F), 0, .03F, w);
        ease(m.leftLeg, reach * ph - .1F, 0, -.03F, w);
        if (arms) {
            // In toward the middle as it comes up in front: the arm has no elbow, and this is what reads as a bent one.
            ease(m.rightArm, down + drive * ph, -.3F * k * (1 - ph) / 2, .1F, w);
            ease(m.leftArm, down - drive * ph, .3F * k * (1 + ph) / 2, -.1F, w);
        }
        m.head.xRot -= s.tumble() * .85F;
        m.hat.copyFrom(m.head);
    }
    static void ease(ModelPart part, float x, float y, float z, float w) {
        part.xRot = Mth.lerp(w, part.xRot, x); part.yRot = Mth.lerp(w, part.yRot, y); part.zRot = Mth.lerp(w, part.zRot, z);
    }
    /** What the torso does over those legs: folded into the run, each shoulder going forward with its own arm. {@code main}: 1 for a right-handed body, -1 for a left-handed one. */
    public static BodyPose torso(Stride s, float main) {
        return s.k <= .01F ? BodyPose.NONE : BodyPose.torso(Math.toDegrees(s.fold()), -12 * s.k * Mth.sin(s.phase) * main, 0).head(0, 0);
    }
    /** Folds the torso of a model whose limbs are set ({@link #limbs}). */
    public static void fold(PlayerModel<?> m, Stride s) { BodyMotion.bend(m, torso(s, 1)); }
    /** Tips and banks a whole body standing at the stack's origin, facing {@code yaw}. */
    public static void lean(PoseStack pose, Stride s, float yaw) { lean(pose, s.tumble(), s.roll(), yaw); }
    static void lean(PoseStack pose, float tumble, float roll, float yaw) {
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.mulPose(Axis.ZP.rotation(roll));
        pose.mulPose(Axis.XP.rotation(tumble));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
    }

    // ---- On the runner

    static boolean apply(PlayerModel<?> model, LivingEntity body, float ageInTicks) {
        Stride s = of(body, Mth.clamp(ageInTicks - body.tickCount, 0, 1));
        if (s == null) return false;
        limbs(model, s, free(body));
        return true;
    }
    /** The run under a gesture made on the way ({@link RedshiftMotion#strides}): its limbs, for the gesture to take the arm it needs. Null for one made standing, and for somebody who isn't running. */
    static @Nullable Stride under(PlayerModel<?> model, ArmPose pose, int id, float time) {
        if (!RedshiftMotion.strides(pose) || Minecraft.getInstance().level == null || !(Minecraft.getInstance().level.getEntity(id) instanceof LivingEntity body)) return null;
        Stride s = of(body, Mth.clamp(time - body.tickCount, 0, 1));
        if (s != null) limbs(model, s, free(body));
        return s;
    }
    /** Busy hands stay with what they do; a swing over the run is the shoulder's, so the arm it uses is left alone too. */
    static boolean free(LivingEntity body) { return body.attackAnim <= 0 && !body.isUsingItem(); }
    /** The run's own torso, for a body with no gesture on it ({@link BodyMotion}). */
    static BodyPose torso(LivingEntity body, float partial) { Stride s = of(body, partial); return s == null ? BodyPose.NONE : torso(s, body.getMainArm() == HumanoidArm.RIGHT ? 1 : -1); }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void pre(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        Stride s = player.isAlive() ? of(player, event.getPartialTick()) : null;
        ArmPose gesture = ClientArmPoseState.get(player.getId());
        if (s == null || gesture != null && !RedshiftMotion.strides(gesture)) return;
        PoseBracket.open(event.getPoseStack(), player, PoseBracket.Kind.PLAYER);
        lean(event.getPoseStack(), s, Mth.rotLerp(event.getPartialTick(), player.yBodyRotO, player.yBodyRot));
    }
    @SubscribeEvent public static void post(RenderPlayerEvent.Post event) { PoseBracket.close(event.getPoseStack(), event.getEntity(), PoseBracket.Kind.PLAYER); }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) { if (event.getLevel().isClientSide()) RUNNERS.clear(); }
}

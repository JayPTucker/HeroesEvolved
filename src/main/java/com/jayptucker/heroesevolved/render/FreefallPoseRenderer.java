package com.jayptucker.heroesevolved.render;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.newworld.LandfallClient;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The body falling into the new world (newworld/Landfall; the user, December 21, 2026: "freefalling down in an animation,
 * not just standing"). Three shapes, as different as they can be:
 * <ol>
 *   <li><b>Thrown out of the hole</b> ({@link #TUMBLE} ticks): head over heels once, arms windmilling and legs kicking,
 *   rolled off true; it comes out of the flip a little past flat and settles.</li>
 *   <li><b>Falling</b>: belly to the ground, spread wide, back arched (arms out and up past the shoulders, legs apart and
 *   lifted behind), the head up to watch the land coming. The wind never lets it be still: the limbs shake in it, the
 *   body rocks slowly.</li>
 *   <li><b>Bracing</b>: in the last {@link #BRACE_FROM} blocks it snaps upright, feet first, one knee drawn up and both
 *   forearms across the face, and strikes like that.</li>
 * </ol>
 * The whole body turns here, about its middle, in its own frame (as {@link CryoRidePoseRenderer} leans the skater); the
 * limbs and head are set in {@code PowerArmPoses} from this same {@link Stance}. Seen by everyone who sees them fall
 * ({@code LandfallClient.faller}), not only the one falling. Nothing here moves the camera or the hitbox.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class FreefallPoseRenderer {
    /** Height of the turn's pivot (the middle of the body), in blocks. */
    private static final float MIDDLE = .9F;
    /** How long the tumble out of the hole takes, in ticks. */
    public static final float TUMBLE = 26;
    /** How many blocks over the ground the brace begins, and is complete. */
    public static final float BRACE_FROM = 26, BRACED = 10;
    /** The falling body's pitch, in degrees: nearly flat, face down. */
    private static final float FLAT = 78;

    private FreefallPoseRenderer() {}

    /**
     * The body this frame: {@code pitch} forward and {@code roll} to its right, in degrees, about the middle; the limbs
     * as model angles in radians, relative to the turned body.
     */
    public record Stance(float pitch, float roll,
                         float rightArmX, float rightArmY, float rightArmZ, float leftArmX, float leftArmY, float leftArmZ,
                         float rightLegX, float rightLegZ, float leftLegX, float leftLegZ, float headX) {}

    /** Whether {@code player} is falling into the new world now. */
    public static boolean falling(Player player) {
        return !player.onGround() && player.isAlive() && LandfallClient.faller(player.getId()) != null;
    }

    /**
     * How high {@code player} is over what they will strike: the top of whatever stands under them (trees included, by
     * this client's own heightmap), never below the ground the fall was aimed at. Measured from the aim alone, a landing
     * in a wood struck the canopy two ticks into the brace (the hole preview, December 21, 2026).
     */
    public static double height(Player player, LandfallClient.Faller fall, float partial) {
        var at = player.getPosition(partial);
        int top = player.level().getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, Mth.floor(at.x), Mth.floor(at.z));
        return at.y - Math.max(fall.aim().y, top);
    }

    /** The body falling, or null when {@code player} isn't. */
    public static @Nullable Stance stance(Player player, float partial) {
        LandfallClient.Faller fall = LandfallClient.faller(player.getId());
        if (fall == null || player.onGround() || !player.isAlive()) return null;
        return shape(fall.age(partial), smooth(0, 1, (float) ((BRACE_FROM - height(player, fall, partial)) / (BRACE_FROM - BRACED))));
    }

    /** The body {@code age} ticks out of the hole, {@code brace} (0 falling, 1 braced) of the way into bracing: anybody's (client/effects/setpiece/SkyRiftArt has one who is no player). */
    public static Stance shape(float age, float brace) {
        // How far out of the tumble (0 tumbling, 1 settled).
        float settled = smooth(TUMBLE * .55F, TUMBLE, age);

        // The tumble: head over heels, out of the flip a tenth past flat, back to flat.
        float flip = ease(Mth.clamp(age / TUMBLE, 0, 1));
        float tumblePitch = -25 + (360 + FLAT + 25) * flip;
        float over = age < TUMBLE ? 0 : 9 * (float) Math.exp(-(age - TUMBLE) / 5) * Mth.cos((age - TUMBLE) * .5F);
        // Rolled off true while tumbling; then the wind rocks it, slowly.
        float wind = Mth.sin(age * .13F) * 4 + Mth.sin(age * .31F + 1) * 1.5F;
        float roll = Mth.lerp(settled, 28 * Mth.sin(age * .35F) * (1 - flip * .5F), wind);
        float pitch = (age < TUMBLE ? tumblePitch : FLAT + over) + Mth.sin(age * .21F) * 2 * settled;
        // Snapped upright to strike, feet first and leaning back a touch.
        pitch = Mth.lerp(brace, pitch % 360, -6);
        roll = Mth.lerp(brace, roll, 0);

        // Shaking in the wind: quick, small, every limb its own beat.
        float shake = .05F * settled * (1 - brace);
        float rs = Mth.sin(age * 1.7F) * shake, ls = Mth.sin(age * 1.9F + 2) * shake;
        float rl = Mth.sin(age * 1.5F + 1) * shake, ll = Mth.sin(age * 1.6F + 3) * shake;
        // Tumbling: the arms windmill out of step, the legs kick.
        float wr = age * .95F, wl = age * .95F + 2.2F;
        float tRAX = -1.4F + 1.7F * Mth.sin(wr), tRAZ = .7F + .5F * Mth.sin(wr * .7F);
        float tLAX = -1.2F + 1.7F * Mth.sin(wl), tLAZ = -.8F - .5F * Mth.sin(wl * .8F);
        float tRLX = .65F * Mth.sin(age * .8F), tLLX = -.65F * Mth.sin(age * .8F + .6F);
        // Falling: arms out and up past the shoulders, a little behind; legs apart and lifted behind.
        float fRAX = .3F + rs, fRAZ = 1.95F + ls * .8F, fLAX = .26F + ls, fLAZ = -1.9F - rs * .8F;
        float fRLX = .32F + rl, fRLZ = .34F, fLLX = .28F + ll, fLLZ = -.38F;
        // Bracing: forearms across the face (one a little higher), one knee drawn up, chin down.
        float bRAX = -1.85F, bRAY = -.62F, bRAZ = .05F, bLAX = -1.6F, bLAY = .58F, bLAZ = -.05F;
        float bRLX = -.6F, bRLZ = .1F, bLLX = -.12F, bLLZ = -.12F;

        float rax = Mth.lerp(brace, Mth.lerp(settled, tRAX, fRAX), bRAX);
        float raz = Mth.lerp(brace, Mth.lerp(settled, tRAZ, fRAZ), bRAZ);
        float lax = Mth.lerp(brace, Mth.lerp(settled, tLAX, fLAX), bLAX);
        float laz = Mth.lerp(brace, Mth.lerp(settled, tLAZ, fLAZ), bLAZ);
        float rlx = Mth.lerp(brace, Mth.lerp(settled, tRLX, fRLX), bRLX);
        float rlz = Mth.lerp(brace, Mth.lerp(settled, .2F, fRLZ), bRLZ);
        float llx = Mth.lerp(brace, Mth.lerp(settled, tLLX, fLLX), bLLX);
        float llz = Mth.lerp(brace, Mth.lerp(settled, -.2F, fLLZ), bLLZ);
        // The head: thrown about in the tumble, then up to watch the land coming, then tucked.
        float head = Mth.lerp(brace, Mth.lerp(settled, .3F * Mth.sin(age * .6F), -.95F), .35F);
        return new Stance(pitch, roll, rax, brace * bRAY, raz, lax, brace * bLAY, laz, rlx, rlz, llx, llz, head);
    }

    /** The limbs and the head of it, on whatever model has them. */
    public static void limbs(PlayerModel<?> model, Stance s) {
        set(model.rightArm, s.rightArmX(), s.rightArmY(), s.rightArmZ());
        set(model.leftArm, s.leftArmX(), s.leftArmY(), s.leftArmZ());
        set(model.rightLeg, s.rightLegX(), 0, s.rightLegZ());
        set(model.leftLeg, s.leftLegX(), 0, s.leftLegZ());
        set(model.head, s.headX(), 0, 0);
        model.hat.copyFrom(model.head);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        model.rightPants.copyFrom(model.rightLeg);
        model.leftPants.copyFrom(model.leftLeg);
    }
    private static void set(ModelPart part, float x, float y, float z) { part.xRot = x; part.yRot = y; part.zRot = z; }

    /** The whole body of it, about its middle, in the frame of a body facing {@code yaw}: forward is the way it faces, and the turns are undone before vanilla's own yaw. */
    public static void turn(PoseStack pose, Stance s, float yaw) {
        pose.translate(0, MIDDLE, 0);
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.mulPose(Axis.ZP.rotationDegrees(s.roll()));
        pose.mulPose(Axis.XP.rotationDegrees(s.pitch()));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.translate(0, -MIDDLE, 0);
    }

    private static float smooth(float from, float to, float v) {
        float k = Mth.clamp((v - from) / (to - from), 0, 1);
        return k * k * (3 - 2 * k);
    }

    /** Fast out of the hole, slowing into the last of the flip. */
    private static float ease(float k) { return 1 - (1 - k) * (1 - k) * (1 - k); }

    // Last, so a handler that hides or replaces this body has already spoken (see PoseBracket).
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void pre(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        float partial = event.getPartialTick();
        Stance s = stance(player, partial);
        if (s == null) return;
        float yaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
        var pose = event.getPoseStack();
        PoseBracket.open(pose, player, PoseBracket.Kind.PLAYER);
        turn(pose, s, yaw);
    }

    @SubscribeEvent public static void post(RenderPlayerEvent.Post event) {
        PoseBracket.close(event.getPoseStack(), event.getEntity(), PoseBracket.Kind.PLAYER);
    }
}

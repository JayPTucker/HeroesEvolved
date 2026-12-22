package com.jayptucker.heroesevolved.render;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.aurora.AuroraService;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.client.ClientReserves;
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
 * Field Surf's body ({@code newpower/Soaring}): a surfer, side-on with the feet set along the board and the arms out for
 * balance, leaning into the speed and banking into a turn about the board, so the feet never slide off it. Throwing a
 * move squares the body up to the aim (an arm's gesture points along the look) and the feet stay where they are, one
 * ahead and one behind. The whole body turns here; the limbs and head are set in {@code PowerArmPoses} from the same
 * {@link Stance}. The rider's camera never moves.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class SurfPoseRenderer {
    /** How far round from the way ahead the body stands, in degrees, and how wide the feet are set, in radians. */
    private static final float SIDE = 58, SPREAD = .42F;
    private static final Map<Integer, Stance> LAST = new HashMap<>();
    private SurfPoseRenderer() {}

    /**
     * The surfer this frame: {@code up} how far onto the board they are (0 to 1); {@code turn} (degrees, + to the right),
     * {@code lean} forward and {@code bank} (+ to the right) of the whole body; {@code drop} in blocks; the limbs in the
     * turned body's own radians; and {@code squared}, how far a move has turned them back to the aim.
     */
    public record Stance(float age, float up, float squared, float turn, float lean, float bank, float drop,
                         float rightLegX, float rightLegZ, float leftLegX, float leftLegZ,
                         float rightArmX, float rightArmZ, float leftArmX, float leftArmZ) {}

    /** On the board, or still stepping off it. */
    public static boolean riding(Player player) {
        ClientReserves.Held held = ClientReserves.get(player.getId(), "aurora");
        return held != null && held.eased(AuroraService.BOARD, 1) > 0 && !player.isPassenger();
    }

    /** Null when they aren't on the board. Worked out once a frame. */
    public static Stance stance(Player player, float partial) {
        int id = player.getId();
        ClientReserves.Held held = ClientReserves.get(id, "aurora");
        float up = held == null ? 0 : held.eased(AuroraService.BOARD, partial);
        if (up <= 0 || player.isPassenger()) { LAST.remove(id); return null; }
        float age = player.tickCount + partial;
        Stance last = LAST.get(id);
        if (last != null && last.age == age) return last;
        float passed = last == null ? 0 : Mth.clamp(age - last.age, 0, 3);
        float squared = last == null ? 0 : last.squared, bank = last == null ? 0 : last.bank;
        squared += ((ClientArmPoseState.get(id) != null ? 1 : 0) - squared) * (1 - (float) Math.exp(-.55F * passed));
        float swing = Mth.wrapDegrees(player.yBodyRot - player.yBodyRotO);
        bank += (Mth.clamp(swing * 2.6F, -24, 24) - bank) * (1 - (float) Math.exp(-.3F * passed));

        // The front foot is the one the main arm isn't on, as a right-hander rides left foot first.
        float lead = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
        float turn = lead * SIDE * (1 - squared) * up, round = Math.abs(turn) * Mth.DEG_TO_RAD;
        float along = SPREAD * up * Mth.cos(round), across = SPREAD * up * Mth.sin(round);
        float sway = Mth.sin(age * .13F);
        double dx = player.getX() - player.xOld, dz = player.getZ() - player.zOld;
        float speed = Mth.clamp((float) Math.sqrt(dx * dx + dz * dz) / .6F, 0, 1);
        float lean = up * (4 + 7 * speed + sway);
        float drop = up * 12 * (1 - Mth.cos(SPREAD)) / 16 * .9375F;
        // Arms out over the board: the front one ahead and a little low, the back one higher, trading as they bank.
        float level = Mth.clamp(bank / 24, -1, 1) * .35F * lead;
        float front = 1.15F - level + .06F * sway, back = 1.35F + level - .06F * sway;
        float rightArm = lead > 0 ? back : front, leftArm = lead > 0 ? front : back;
        Stance now = new Stance(age, up, squared, turn, lean, bank * up, drop,
                lead * along, across, -lead * along, -across,
                -.18F, rightArm, -.18F, -leftArm);
        LAST.put(id, now);
        return now;
    }

    // Last, so a handler that hides or replaces this body has already spoken (see PoseBracket).
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void pre(RenderPlayerEvent.Pre event) {
        var player = event.getEntity();
        if (!player.isAlive()) return;
        float partial = event.getPartialTick();
        Stance s = stance(player, partial);
        if (s == null) return;
        float yaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot);
        var pose = event.getPoseStack();
        PoseBracket.open(pose, player, PoseBracket.Kind.PLAYER);
        // Leaned and banked about the board, in the frame of the way ahead; then turned side-on.
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.mulPose(Axis.ZP.rotationDegrees(s.bank()));
        pose.mulPose(Axis.XP.rotationDegrees(s.lean()));
        pose.mulPose(Axis.YP.rotationDegrees(-s.turn()));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.translate(0, -s.drop(), 0);
    }
    @SubscribeEvent public static void post(RenderPlayerEvent.Post event) {
        PoseBracket.close(event.getPoseStack(), event.getEntity(), PoseBracket.Kind.PLAYER);
    }
    @SubscribeEvent public static void unload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) LAST.clear();
    }
}

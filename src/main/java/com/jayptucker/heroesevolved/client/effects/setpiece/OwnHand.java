package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.HandMotion;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Where your own hands are on your own screen, for whatever leaves them. A first-person hand is not where the model's is,
 * and moves with its gesture, so a beam begun at a fixed spot of the view starts in the air beside the arm.
 */
final class OwnHand {
    /** How near a place the server gave must be to your own hand to be taken for it, squared. */
    private static final double SAME = .9 * .9;

    private OwnHand() {}

    /**
     * The fist as {@link HandMotion} last drew it, in the world. {@code resting}, a fixed spot of the view, stands in while
     * no gesture has that hand up, and the two are mixed as it leaves the view, so nothing jumps.
     */
    static Vec3 at(Canvas c, LivingEntity body, boolean main, Vec3 resting) {
        Vector3f fist = HandMotion.fist(main ? body.getMainArm() : body.getMainArm().getOpposite());
        if (fist == null) return resting;
        // 1 at the bottom edge of the view, whatever its size.
        float low = -fist.y / (-fist.z * .7002F), wide = Math.abs(fist.x) / (-fist.z * .7002F);
        float seen = (1 - Canvas.smooth(1, 1.4F, low)) * (1 - Canvas.smooth(1.9F, 2.6F, wide));
        return seen <= 0 ? resting : resting.lerp(ConjureArt.view(c, body, fist.x, fist.y, fist.z), seen);
    }

    /**
     * The start of something the server sent from {@code said}: your own drawn hand when that is where yours is and you are
     * looking through your own eyes, or {@code said} for everybody else's.
     */
    static Vec3 start(Canvas c, Vec3 said) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.getCameraType() != CameraType.FIRST_PERSON || mc.getCameraEntity() != mc.player) return said;
        Vec3 best = said;
        double near = SAME;
        for (int i = 0; i < 2; i++) {
            Vec3 model = com.jayptucker.heroesevolved.combat.StyleHits.hand(mc.player, c.partial, i == 0);
            double off = model.distanceToSqr(said);
            if (off < near) { near = off; best = ConjureArt.hand(c, mc.player, i == 0); }
        }
        return best;
    }
}

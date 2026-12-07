package com.jayptucker.heroesevolved.client.effects.setpiece;

import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;

/**
 * A small nosebleed in the body's frame, with an occasional drop; blood stays in the lit matter pass. Scale 1 starts
 * a bleed (it wells up and runs down); scale 2 carries on one already running (a held power straining, a collapse, the
 * fade after letting go), so the server's refreshes never restart it: full length at once, and the drops come quicker.
 */
final class OverexertionArt {
    private static final float[] BLOOD = rgb(0x70212D), WET = rgb(0xAB3D43);
    static void draw(Canvas c, SetPieceClient.Active a, float t) {
        var body = a.bound(c);
        if (!(body instanceof net.minecraft.world.entity.LivingEntity living) || !living.isAlive() || !c.soft()) return;
        var mc = Minecraft.getInstance();
        if (body == mc.player && mc.options.getCameraType().isFirstPerson()) return;
        // Laid flat (a collapse), the eye sits at the feet and the head is drawn elsewhere: the bleed waits until they
        // are up again rather than hang off the boots.
        if (living.getPose() == net.minecraft.world.entity.Pose.SLEEPING) return;
        if (SetPieceClient.superseded(a, java.util.Set.of(a.piece()), c.level.getGameTime())) return;
        boolean running = a.scale() >= 1.5F;
        float duration = Math.clamp(a.seed(), 1, 6000);
        float alpha = (running ? 1 : smooth(0, 6, t)) * (1 - smooth(Math.max(0, duration - 30), duration, t));
        if (alpha < .003) return;
        Vec3 look = living.getViewVector(c.partial), side = new Vec3(-look.z, 0, look.x).normalize();
        Vec3 nose = living.getEyePosition(c.partial).add(look.scale(.265)).add(side.scale(.025)).add(0, -.09, 0);
        float length = .06F + .09F * (running ? 1 : smooth(0, 35, t));
        Vec3 end = nose.add(0, -length, 0);
        // A bead at the nostril, the trickle over the lip, a wet highlight down its middle.
        c.line(nose.add(0, .012, 0), nose.add(0, -.01, 0), .03F, BLOOD, .95F * alpha, .9F * alpha);
        c.line(nose, end, .022F, BLOOD, .95F * alpha, .85F * alpha);
        c.line(nose.add(look.scale(.002)), end.add(look.scale(.002)), .008F, WET, .6F * alpha, .35F * alpha);
        float period = running ? 20 : 32;
        float drop = (t % period) / period;
        if (drop < .6F) c.line(end.add(0, -drop * drop * 1.4, 0), end.add(0, -drop * drop * 1.4 - .025, 0),
                .018F * (1 - drop), BLOOD, alpha * (1 - drop), alpha * (1 - drop));
    }
}

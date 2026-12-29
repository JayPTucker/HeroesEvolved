package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.dungeon.Sealed;
import com.jayptucker.heroesevolved.dungeon.Tunnel;
import com.jayptucker.heroesevolved.signal.Aspect;
import com.jayptucker.heroesevolved.signal.PassingPayload;
import com.jayptucker.heroesevolved.signal.SignalAct;
import com.jayptucker.heroesevolved.signal.SignalmanEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector4f;

import java.util.List;

import static com.jayptucker.heroesevolved.dungeon.TunnelGeometry.*;
import static com.jayptucker.heroesevolved.signal.SignalGeometry.*;

/** The red of the 9:14's signal: a Redshift's Slow Light over a whole tunnel, drawn by {@link RedshiftView} with the rest of held light. Whoever stands in it keeps their own colours. */
final class TunnelRed {
    private TunnelRed() {}

    static void places(ClientLevel level, Vec3 eye, float partial, List<Vector4f> places, List<Vector4f> own) {
        BlockPos at = Sealed.origin(level, Tunnel.NAME);
        if (at == null) return;
        Vec3 corner = Vec3.atLowerCornerOf(at).subtract(MOUTH, GROUND, CZ), in = eye.subtract(corner);
        if (in.x < 0 || in.x > LONG || in.y < 0 || in.y > GROUND + 3 || Math.abs(in.z - MZ) > 18) return;
        // Out from where its light is held, down the whole of the line.
        float line = in.x < HALL - 2 ? PassingPayload.red(level.getGameTime() + (double) partial) : 0;
        if (line > .01F) places.add(round(corner.add(LINE_END, FEET, MZ), eye, 66 * line));
        SignalmanEntity him = in.x < HALL - 8 ? null : SignalmanEntity.client();
        boolean hall = him != null && him.level() == level && hall(him, corner, eye, partial, places);
        if (line <= .01F && !hall) return;
        if (hall) own.add(body(him, eye, partial, 1.4F));
        for (Player p : level.players()) if (p.distanceToSqr(eye) < 60 * 60) own.add(body(p, eye, partial, .35F));
    }
    private static Vector4f round(Vec3 middle, Vec3 eye, double r) { return new Vector4f((float) (middle.x - eye.x), (float) (middle.z - eye.z), (float) r, 0); }
    private static Vector4f body(LivingEntity e, Vec3 eye, float partial, float over) {
        Vec3 off = e.getPosition(partial).subtract(eye);
        return new Vector4f((float) off.x, (float) off.y, (float) off.z, e.getBbHeight() + over);
    }
    /** The hall, or half of it, as his arm has it: out from his lamp, and gone as it drops. False if it isn't red in there. */
    private static boolean hall(SignalmanEntity him, Vec3 corner, Vec3 eye, float partial, List<Vector4f> places) {
        double since = him.since(partial);
        if (him.act() == SignalAct.KNEELS || him.act() == SignalAct.LETS_GO) {
            // At the last all he has left of it is round the train.
            double k = him.says() == Aspect.RED ? smooth(0, GOES_UP, since) : 1 - smooth(0, GOES_DOWN, since);
            if (k > .01) places.add(round(corner.add(HALL_WAITS - 3.5 + 60, FEET, MZ), eye, 60 * k));
            return k > .01;
        }
        boolean any = false;
        double west = side(him, true, since), east = side(him, false, since);
        if (west > .01 && east > .01 && Math.abs(west - east) < .01) { places.add(round(him.getPosition(partial), eye, 46 * west)); return true; }
        // Cut in two it has a straight edge: as good as straight, by being the edge of something so wide.
        for (int s = 0; s < 2; s++) {
            double k = s == 0 ? west : east;
            if (k <= .01) continue;
            double r = 3 * Math.pow(150, k);
            places.add(round(corner.add(SEAM + (s == 0 ? -r : r), FEET, MZ), eye, r));
            any = true;
        }
        return any;
    }
    private static double side(SignalmanEntity him, boolean west, double since) {
        boolean is = him.says().red(west), was = him.said().red(west);
        return is && was ? 1 : is ? smooth(0, GOES_UP, since) : was && him.says() != Aspect.NONE ? 1 - smooth(0, GOES_DOWN, since) : 0;
    }
}

package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.dungeon.Sealed;
import com.jayptucker.heroesevolved.dungeon.Tunnel;
import com.jayptucker.heroesevolved.signal.PassingPayload;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector4f;

import java.util.List;

import static com.jayptucker.heroesevolved.dungeon.TunnelGeometry.*;

/** The red of the 9:14's signal: a Redshift's Slow Light over a whole tunnel, drawn by {@link RedshiftView} with the rest of held light. Whoever stands in it keeps their own colours. */
final class TunnelRed {
    private TunnelRed() {}

    static void places(ClientLevel level, Vec3 eye, float partial, List<Vector4f> places, List<Vector4f> own) {
        BlockPos at = Sealed.origin(level, Tunnel.NAME);
        if (at == null) return;
        Vec3 corner = Vec3.atLowerCornerOf(at).subtract(MOUTH, GROUND, CZ), in = eye.subtract(corner);
        if (in.x < 0 || in.x > LONG || in.y < 0 || in.y > GROUND + 3 || Math.abs(in.z - MZ) > 18) return;
        double now = level.getGameTime() + (double) partial;
        float red = PassingPayload.red(now);
        if (red <= .01F) return;
        // Out from where its light is held, down the whole of the line.
        Vec3 from = corner.add(LINE_END, FEET, MZ);
        places.add(new Vector4f((float) (from.x - eye.x), (float) (from.z - eye.z), 66 * red, 0));
        for (Player p : level.players()) {
            Vec3 off = p.getPosition(partial).subtract(eye);
            if (off.lengthSqr() < 60 * 60) own.add(new Vector4f((float) off.x, (float) off.y, (float) off.z, p.getBbHeight() + .35F));
        }
    }
}

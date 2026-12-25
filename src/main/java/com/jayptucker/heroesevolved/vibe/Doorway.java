package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.network.BreachViewPayload;
import com.jayptucker.heroesevolved.vibe.VibeBreaches.Gate;
import com.jayptucker.heroesevolved.vibe.VibeBreaches.Mouth;
import com.jayptucker.heroesevolved.vibe.VibeBreaches.View;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Set;

/**
 * One real door in two places, by a breach's own machinery ({@link VibeBreaches}, {@link Passage}): seen through live, walked
 * through without a hitch (across worlds too), heard through. It is not a breach: nobody's Vibe opens or shuts it, and
 * whoever stands it says how long, who may pass and what is drawn ({@link Rules}; Worldwalking's is {@code worldwalking/ShopDoor}).
 * <p>
 * It is square, a door two blocks high, and unlike a breach each side of it has one way in. The near end, standing in the
 * open, leads in from the front <em>and</em> from behind: there is nothing behind a door but the place it opens on. The far
 * end is built into a wall, and leads out from the inside only: whoever comes in from that street finds the room as always.
 */
public final class Doorway {
    /** Half as wide and half as tall as it opens. */
    public static final double WIDTH = .5, HEIGHT = 1;
    /** Ticks after it stands at which its leaf begins to swing (by then the far side is there to be seen), and at which it is open to walk through. */
    public static final int SWINGS = 7, OPEN = 15;

    /** One end: the middle of its sill, and the way somebody faces who goes in (level). */
    public record End(ServerLevel level, Vec3 sill, Vec3 in) {
        /** Room for somebody in the opening itself, and loaded ground: nothing solid, wet or burning. */
        public boolean clear(LivingEntity body) { return VibeBreaches.clear(body, level, new AABB(sill.x - .3, sill.y + .02, sill.z - .3, sill.x + .3, sill.y + 1.9, sill.z + .3)); }
        public Vec3 middle() { return sill.add(0, HEIGHT, 0); }
    }

    /** What whoever stands the door decides, asked every tick. */
    public interface Rules {
        /** Whether it stands open still. */
        boolean stands();
        boolean lets(LivingEntity who);
        /** {@code who} has come through: into the far end's room ({@code in}), or out of it. */
        void through(LivingEntity who, boolean in);
        /** It has shut, for whatever reason. */
        void shut();
    }

    final Rules rules;
    /** Into it from the front, from behind, and from inside the room it leads to; and where the first two come out. */
    final Mouth front, behind, back, inside;
    /** The far door's own leaf, left out of the view through it. */
    final Set<BlockPos> leaf;
    private Gate gate;

    private Doorway(End near, End far, Set<BlockPos> leaf, Rules rules) {
        this.rules = rules;
        this.leaf = leaf;
        front = mouth(near, near.in);
        behind = mouth(near, near.in.reverse());
        back = mouth(far, far.in.reverse());
        inside = mouth(far, far.in);
    }
    private static Mouth mouth(End end, Vec3 way) { return new Mouth(end.level, end.sill, way, false, false, VibeGeometry.yaw(way), HEIGHT); }

    /** Stands one open between {@code near} and {@code far}, whose ground is loaded, for at most {@code ticks}. */
    public static Doorway open(ServerPlayer owner, End near, End far, Set<BlockPos> leaf, int ticks, Rules rules) {
        Doorway door = new Doorway(near, far, leaf, rules);
        door.gate = new Gate(owner, door, ticks);
        VibeBreaches.DOORWAYS.add(door.gate);
        return door;
    }

    public void shut() {
        if (!VibeBreaches.DOORWAYS.remove(gate)) return;
        if (VibeBreaches.open().isEmpty()) BreachVoiceRoutes.clear();
        for (View view : gate.views) for (ServerPlayer viewer : view.sent.values())
            if (!viewer.hasDisconnected()) PacketDistributor.sendToPlayer(viewer, BreachViewPayload.ended(view.id));
        rules.shut();
    }

    List<Mouth> mouths() { return List.of(front, behind, back); }
    /** Out of the room is out of the front of the near end: where whoever opened it stood. */
    Mouth next(Mouth from) { return from == back ? behind : inside; }

    /** Whether {@code viewer} has been sent what one of its faces shows (0 the front, 1 behind, 2 from inside). For tests. */
    public boolean shown(int face, ServerPlayer viewer) { return gate.views[face].sent.containsKey(viewer.getUUID()); }
    /** What that face is sent as, once somebody has seen it; null before. For tests. */
    public BreachViewPayload view(int face) { return gate.views[face].snapshot == null ? null : VibeBreaches.viewPayload(gate, gate.views[face], gate.lifetime); }
    /** Every end of a breach shows the land round the other; these say it from the client's own numbers. */
    public int id(int face) { return gate.views[face].id; }
}

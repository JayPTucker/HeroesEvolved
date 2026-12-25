package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.network.SelvesPayload;
import com.jayptucker.heroesevolved.network.SelvesViewPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/** What their own screen is told: who they all are, and whose eyes they are looking out of. */
final class Told {
    private Told() {}

    static void tell(Selves s) {
        if (s.p.connection == null) return;
        List<SelvesPayload.Self> others = new ArrayList<>();
        boolean whole = s.whole();
        for (One o : s.ones()) others.add(new SelvesPayload.Self(o.body.getId(), whole ? s.p.getHealth() : (float) o.hearts, o.job.ordinal()));
        PacketDistributor.sendToPlayer(s.p, new SelvesPayload(whole ? s.p.getHealth() : (float) s.own(), s.limit(), Homebody.has(s.p), others));
    }
    private static void view(ServerPlayer p, int kind, int entity) { if (p.connection != null) PacketDistributor.sendToPlayer(p, new SelvesViewPayload(kind, entity, Vec3.ZERO, Vec3.ZERO, 0)); }
    /** The view folds shut from both sides, and opens on whatever is there by then. */
    static void screen(ServerPlayer p) { view(p, SelvesViewPayload.SCREEN, -1); }
    static void look(ServerPlayer p, One o) { view(p, SelvesViewPayload.LOOK, o.body.getId()); }
    static void back(ServerPlayer p) { view(p, SelvesViewPayload.BACK, -1); }
    static void bridge(ServerPlayer p, Vec3 from, Vec3 to, int ticks) { PacketDistributor.sendToPlayersNear(p.serverLevel(), null, from.x, from.y, from.z, 96, new SelvesViewPayload(SelvesViewPayload.BRIDGE, p.getId(), from, to, ticks)); }
}

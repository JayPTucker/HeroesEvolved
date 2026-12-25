package com.jayptucker.heroesevolved.duplication;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** What the preview needs of Duplication that nothing outside it does: some of them out already, one struck, a full house. */
public final class DuplicationPreviewLink {
    private DuplicationPreviewLink() {}

    public static void reset(ServerPlayer p) { DuplicationService.forget(p); PaperSolids.clear(); FullHouse.HOUSE.fill(p); }
    /** {@code n} of them out, and following. */
    public static void out(ServerPlayer p, int n) { for (int i = 0; i < n; i++) if (Selves.of(p).stepOut(null, One.Job.FOLLOW, true) == null) System.out.println("NEW_POWERS FAIL nobody would step out"); }
    /** One of them at a place, told to stay there. */
    public static void post(ServerPlayer p, Vec3 at) { if (Selves.of(p).stepOut(at, One.Job.SPOT, true) == null) System.out.println("NEW_POWERS FAIL nobody would stand at " + at); }
    public static void full(ServerPlayer p) { FullHouse.HOUSE.glow(p, 1); FullHouse.HOUSE.sync(p, true); }
    public static void home(ServerPlayer p) { FullHouse.HOUSE.endSurge(p); }
    /** A blow of {@code amount} on the {@code i}th of them. */
    public static void hurt(ServerPlayer p, int i, LivingEntity by, float amount) {
        var ones = Selves.of(p).ones();
        if (i < ones.size()) ones.get(i).body.hurt(p.damageSources().mobAttack(by), amount);
    }
    /** They are the first of the others now. Returns whether there was one. */
    public static boolean change(ServerPlayer p) {
        var ones = Selves.of(p).ones();
        if (ones.isEmpty()) return false;
        Selves.of(p).change(ones.getFirst());
        return true;
    }
    /** Their own arm, as their own client would swing it. */
    public static void swing(ServerPlayer p) { p.swing(InteractionHand.MAIN_HAND, true); }
}

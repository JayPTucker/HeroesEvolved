package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.flight.FlightMoves.Move;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** What the previews need of Flight's own package: somebody already up there, as fast as a fall has made them. */
public final class FlightPreviewLink {
    private FlightPreviewLink() {}

    public static void reset(ServerPlayer p) {
        EntityCarryService.release(p);
        FlightService.stopForPowerRemoval(p);
        DiveBombService.forget(p);
        FlightSkillService.forget(p);
        FlightMoves.forget(p);
        for (Tempests.Twister t : Casts.all(Tempests.Twister.class)) t.stop();
        p.setNoGravity(false);
    }
    /** {@code high} blocks over the spot and {@code ahead} of it, flying, with {@code fallen} blocks behind them. */
    public static void up(ServerPlayer p, Vec3 at, double fallen, Vec3 going) {
        p.teleportTo(p.serverLevel(), at.x, at.y, at.z, p.getYRot(), p.getXRot());
        if (!Wings.flying(p)) FlightService.toggleFlight(p);
        fallen(p, fallen);
        moving(p, going);
    }
    public static void fallen(ServerPlayer p, double blocks) { Height.HEIGHT.pool(p).amount = blocks; Height.HEIGHT.sync(p, true); }
    /** Off they go, at the wheel's {@code step}. */
    public static void cruise(ServerPlayer p, int step) { FlightService.setForwardInput(p, step > 0); for (int i = 0; i < 4; i++) FlightService.changeSpeed(p, i < step ? 1 : 0); }
    public static void moving(ServerPlayer p, Vec3 v) {
        Height.Body b = Height.HEIGHT.body(p);
        b.step = v; b.speed = v.length(); b.fall = -v.y;
        FlightService.setPlayerVelocity(p, v);
    }
    public static boolean press(ServerPlayer p, Move move, Press how) { Press.down(p, move.key); return FlightMoves.press(p, move, how); }
    public static void release(ServerPlayer p, Move move) { FlightMoves.release(p, move); }
    public static void twister(ServerPlayer p, Vec3 at, double built) { Tempests.stand(p, at, built); }
    public static void again(ServerPlayer p) { Tempests.again(p); }
    public static void surge(ServerPlayer p) { Height.HEIGHT.surge(p, true); }
    public static void out(ServerPlayer p) { Height.HEIGHT.endSurge(p); }
    public static void shoot(ServerPlayer p, LivingEntity by, Vec3 from, Vec3 way) {
        Arrow a = new Arrow(p.serverLevel(), from.x, from.y, from.z, new ItemStack(Items.ARROW), null);
        a.setOwner(by);
        a.setDeltaMovement(way);
        p.serverLevel().addFreshEntity(a);
    }
}

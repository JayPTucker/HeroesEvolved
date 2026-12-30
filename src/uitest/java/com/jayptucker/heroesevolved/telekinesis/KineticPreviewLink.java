package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.telekinesis.KineticMoves.Move;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** What Telekinesis's scenes need from inside its package. */
public final class KineticPreviewLink {
    private KineticPreviewLink() {}
    /** Both hands empty, and nothing in their pockets from the scene before. */
    public static void fresh(ServerPlayer p) { TelekinesisService.stopAll(p); p.getInventory().clearContent(); FarHands.pair(p); }
    public static boolean press(ServerPlayer p, Move move, Press how) { Press.down(p, move.key); return KineticMoves.press(p, move, how); }
    public static void release(ServerPlayer p, Move move) { KineticMoves.release(p, move); }
    /** In its next free hand, as if it had just come back with it. */
    public static void holds(ServerPlayer p, ItemStack stack) { FarHand h = FarHands.free(p); if (h != null) FarHands.give(p, h, stack, p.position().add(0, 1, 2)); }
    public static void holds(ServerPlayer p, Entity e) { FarHands.take(p, e, false); }
    public static boolean both(ServerPlayer p, Entity e) { return FarHands.take(p, e, true) != null; }
    public static void uses(ServerPlayer p, boolean first) { KineticMoves.uses(p, first); }
    public static void surge(ServerPlayer p, boolean on) { if (on) Fingers.FINGERS.surge(p, true); else Fingers.FINGERS.endSurge(p); }
    public static void spent(ServerPlayer p) { Fingers.FINGERS.surge(p, true); Fingers.FINGERS.endSurge(p); }
    public static void again(ServerPlayer p, Press how) { if (!Caught.again(p, how)) Juggling.again(p, how); }
    public static void levitate(ServerPlayer p) { KineticTravel.levitate(p); }
    public static void falls(ServerPlayer p, ServerPlayer who, float far) { KineticTravel.catchFall(who, far, java.util.List.of(p)); }
    public static Vec3 at(ServerPlayer p, int slot) { return FarHands.of(p).get(slot).at(); }
}

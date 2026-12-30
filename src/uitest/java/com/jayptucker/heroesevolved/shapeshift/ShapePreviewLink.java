package com.jayptucker.heroesevolved.shapeshift;

import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.shapeshift.PartKind.Slot;
import com.jayptucker.heroesevolved.shapeshift.ShapeMoves.Move;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;

/** What the previews need of Shapeshifting's own package: somebody else's arm on somebody. */
public final class ShapePreviewLink {
    private ShapePreviewLink() {}

    public static void reset(ServerPlayer p) {
        ShapeshiftService.forget(p);
        if (Parts.PARTS.authorized(p)) Parts.PARTS.sync(p, true);
    }
    public static boolean press(ServerPlayer p, Move move, Press how) { Press.down(p, move.key); return ShapeMoves.canUse(p, move, how) && ShapeMoves.press(p, move, how); }
    public static void release(ServerPlayer p, Move move) { ShapeMoves.release(p, move); }
    public static void on(ServerPlayer p, Slot slot, EntityType<?> type) { Bestiary.meet(p, ShapeshiftForm.of(type)); Bestiary.choose(p, slot, ShapeshiftForm.of(type).key()); }
    /** Grown, whatever their Level, for {@code ticks}. */
    public static void wear(ServerPlayer p, Slot slot, EntityType<?> type, int ticks) {
        ShapeshiftForm form = ShapeshiftForm.of(type);
        PartKind kind = PartKind.of(ShapeshiftForms.example(p.serverLevel(), type), slot);
        if (kind == null) { System.out.println("NEW_POWERS FAIL no " + slot + " from " + type); return; }
        Parts.PARTS.lend(p, form, kind, ticks);
    }
    public static void surge(ServerPlayer p) { Parts.PARTS.surge(p, true); }
    public static void surgeEnds(ServerPlayer p) { Parts.PARTS.endSurge(p); }
    public static void become(ServerPlayer p, EntityType<?> type) { ShapeshiftService.become(p, type); }
    public static void ground(ServerPlayer p, int ticks) { Parts.PARTS.blend(p, p.level().getBlockState(p.blockPosition().below()), ticks); }
    public static void wings(ServerPlayer p, int ticks) { Parts.PARTS.wings(p, ticks); }
    public static void fish(ServerPlayer p, int ticks) { Parts.PARTS.fish(p, ticks); wear(p, Slot.HEAD, EntityType.DOLPHIN, ticks); }
    /** One of theirs, on its way to {@code friend}. */
    public static void lend(ServerPlayer p, net.minecraft.world.entity.LivingEntity friend) {
        ShapeMoves.pose(p, com.jayptucker.heroesevolved.ability.ArmPose.SHIFT_LEND, 14);
        ShapeMoves.show(p, com.jayptucker.heroesevolved.styles.Piece.SHIFT_LEND, ShapeMoves.hand(p), ShapeMoves.middle(friend), 8, friend, PartKind.CLUB.ordinal());
    }
    /** With their own hand on their back. */
    public static void dragon(ServerPlayer p) { Casts.start(new Partners.Dragon(p, p)); }
}

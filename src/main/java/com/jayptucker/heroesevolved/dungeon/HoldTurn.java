package com.jayptucker.heroesevolved.dungeon;

import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.jayptucker.heroesevolved.dungeon.FreighterGeometry.*;

/**
 * The magnets turning a hold over: the deck lights run up the walls, and then everybody in it falls to the ceiling, and
 * later back. It is each body's own gravity, turned about ({@link Overturned}), so a player's client moves them as it
 * always does. The falls never hurt ({@link #caught}).
 */
final class HoldTurn {
    /** Everyone a hold has moved, and the game time until which a fall is the hold's doing and not theirs. */
    private static final java.util.Map<LivingEntity, Long> CAUGHT = new java.util.WeakHashMap<>();
    private static final int CAUGHT_FOR = 80;

    private final Run run;
    private final AABB box;
    private final int room;
    private final Set<LivingEntity> turned = new HashSet<>();
    /** Ticks into warning (counting up to {@link FreighterGeometry#TURN_WARNS}), or -1. */
    private int warning = -1;
    private int left;
    private boolean over;

    HoldTurn(Run run, int room) { this.run = run; this.room = room; this.box = run.box(room).inflate(0, .2, 0); }

    boolean over() { return over; }
    boolean busy() { return over || warning >= 0; }

    /** The lights start up the walls (or down them): in {@link FreighterGeometry#TURN_WARNS} ticks she turns, for {@code ticks}. */
    void warn(int ticks) {
        if (busy()) return;
        warning = 0;
        left = ticks;
        show(true);
    }
    private void show(boolean up) {
        Vec3 low = new Vec3(box.minX, box.minY + .2, box.minZ), high = new Vec3(box.maxX, box.maxY - .2, box.maxZ);
        SetPiecePayload.sendSeeded(run.level, Piece.HOLD_TURN, low, high, TURN_WARNS, null, 0, up ? 1 : 0);
        Vec3 c = box.getCenter();
        run.level.playSound(null, c.x, c.y, c.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 2.4F, up ? .5F : .4F);
    }

    /** One tick; returns true on the tick she turns over or comes right. */
    boolean tick() {
        if (warning >= 0) {
            if (++warning < TURN_WARNS) return false;
            warning = -1;
            over = !over;
            groan();
            if (over) return true;
            right();
            return true;
        }
        if (!over) return false;
        for (LivingEntity e : run.level.getEntitiesOfClass(LivingEntity.class, box, e -> !(e instanceof CoilEntity) && !e.isSpectator() && !e.getTags().contains(com.jayptucker.heroesevolved.story.bunker.PodSleepers.TAG))) turn(e);
        for (LivingEntity e : List.copyOf(turned)) if (e.isRemoved() || !box.intersects(e.getBoundingBox()) || e.level() != run.level) { Overturned.free(e); turned.remove(e); }
        for (ItemEntity item : run.level.getEntitiesOfClass(ItemEntity.class, box)) { item.setDeltaMovement(item.getDeltaMovement().add(0, .08, 0)); item.hasImpulse = true; }
        // Coming right is warned of the same way, so nobody is dropped without seeing it.
        if (--left == TURN_WARNS) show(false);
        if (left <= 0) { over = false; right(); groan(); return true; }
        return false;
    }

    private void groan() {
        Vec3 c = box.getCenter();
        run.level.playSound(null, c.x, c.y, c.z, SoundEvents.IRON_GOLEM_DEATH, SoundSource.BLOCKS, 2.5F, .4F);
        com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(run.level, c, 26, .5F, 12);
    }

    private void turn(LivingEntity e) {
        Overturned.turn(e);
        turned.add(e);
        e.fallDistance = 0;
        CAUGHT.put(e, run.level.getGameTime() + CAUGHT_FOR);
    }
    private void right() {
        for (LivingEntity e : turned) { Overturned.free(e); e.fallDistance = 0; CAUGHT.put(e, run.level.getGameTime() + CAUGHT_FOR); }
        turned.clear();
    }
    /** The room is over: she comes right at once. */
    void stop() { warning = -1; over = false; right(); }

    /** Whether a landing now is a turned hold's doing, which never hurts. */
    static boolean caught(Entity e) {
        Long until = e instanceof LivingEntity l ? CAUGHT.get(l) : null;
        return until != null && e.level().getGameTime() <= until;
    }
}

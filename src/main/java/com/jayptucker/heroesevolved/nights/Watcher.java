package com.jayptucker.heroesevolved.nights;

import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity.Kind;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * One of them far off on a night they don't come, standing still and looking at you (docs/volume-two-chapter-one.md,
 * "Watchers"). Walk toward it and it is gone.
 */
final class Watcher {
    /** How far off it stands, how near is too near for it, and how long it stays (ticks). */
    static final double NEAR = 34, FAR = 50, SHY = 22;
    static final int STAYS = 20 * 90;

    final EndbornEntity it;
    private final ServerLevel world;
    private final ServerPlayer watched;
    private int age;

    private Watcher(ServerLevel world, ServerPlayer watched, EndbornEntity it) { this.world = world; this.watched = watched; this.it = it; }

    /** Stands one where {@code group}'s first can see it. False if there is no such place, or they are under a town's lamps. */
    static boolean begin(ServerLevel world, List<ServerPlayer> group) {
        ServerPlayer p = group.get(world.random.nextInt(group.size()));
        if (Nights.sheltered(world, p.blockPosition()) || NightGround.deep(world, p.blockPosition())) return false;
        List<Vec3> at = NightGround.side(world, p.position(), 1, NEAR, FAR, 200, to -> NightGround.clear(world, p.getEyePosition(), to.add(0, 2.4, 0)));
        if (at.isEmpty()) return false;
        EndbornEntity e = NightHunt.one(world, at.getFirst(), Kind.STRIDER);
        if (e == null) return false;
        e.still();
        e.post(at.getFirst(), p);
        Nights.WATCHERS.add(new Watcher(world, p, e));
        world.addFreshEntity(e);
        return true;
    }

    boolean tick() {
        age++;
        if (it.isRemoved() || !it.isAlive()) return true;
        boolean near = world.players().stream().anyMatch(p -> p.isAlive() && !p.isSpectator() && p.distanceToSqr(it) < SHY * SHY);
        if (near || age > STAYS || !Nights.dark(Nights.hour(world)) || world.isRaining() || watched.isRemoved() || watched.level() != world) { leave(); return true; }
        return false;
    }
    void leave() { if (it.isAlive() && !it.isRemoved()) it.away(); }
}

package com.jayptucker.heroesevolved.forcefield;

import com.jayptucker.heroesevolved.combo.TrueBlue;
import com.jayptucker.heroesevolved.forcefield.FieldGeometry.Shape;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** For the tests of other packages: a wall of force that lets nobody by, shut from the start, until what {@link #wall} returns is run. */
public final class FieldTestSupport {
    private FieldTestSupport() {}

    public static Runnable wall(ServerLevel level, Vec3 centre, double radius) {
        ForceField wall = new ForceField(level, Shape.ball(centre, radius)) {
            @Override int skins() { return 1; }
            @Override int colour() { return 0xFFFFFF; }
            @Override boolean passes(Entity e) { return false; }
            @Override boolean stopsBodies() { return false; }
            @Override void told(ServerPlayer p) {}
            @Override void broken(TrueBlue.Run by) {}
        };
        Fields.add(wall);
        wall.stood();
        return () -> Fields.remove(wall);
    }
}

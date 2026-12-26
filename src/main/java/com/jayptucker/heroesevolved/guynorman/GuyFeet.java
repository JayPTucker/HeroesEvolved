package com.jayptucker.heroesevolved.guynorman;

import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

/** How Guynorman gets about where nobody made room for him ({@link GuyErrand}'s street, {@link GuyKite}'s hill): past whatever stands in his way, if it holds him up for long. */
final class GuyFeet {
    private final GuyFight f;
    /** How long he has got nowhere, and how much longer nothing stops him. */
    private int stuck, through;

    GuyFeet(GuyFight f) { this.f = f; }

    /** He sets off somewhere else. */
    void stands() { stuck = 0; }

    /** One step toward {@code next}. */
    void steps(Vec3 next, double step) {
        GuyEntity him = f.him;
        Vec3 was = him.position(), by = GuyFight.flat(next.subtract(was), Vec3.ZERO).scale(step);
        if (through > 0) {
            through--;
            Vec3 on = f.ground(was.add(by));
            him.setPos(was.x + by.x, Math.abs(on.y - was.y) < 1.2 ? on.y : was.y, was.z + by.z);
            return;
        }
        him.move(MoverType.SELF, by);
        stuck = GuyGeometry.flat(him.position(), was) < step * .35 ? stuck + 1 : 0;
        if (stuck > 8) { stuck = 0; through = 24; }
    }
}

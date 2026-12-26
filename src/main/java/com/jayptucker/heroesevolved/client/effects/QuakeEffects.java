package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** The ground breaking: a crack tearing across it with dust thrown up behind, and a fault erupting. */
final class QuakeEffects {
    static final int WAVE = 0xCFE6FF, CORE = 0xFFFFFF, DEEP = 0x7FA8D8, DUST = 0xA8946E, CRACK = 0x2A2622, HEART = 0xFF5A5A, CALM = 0x9FD8FF;
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private QuakeEffects() {}

    static boolean play(ClientLevel level, Kind kind, Vec3 origin, Vec3 target, float size, boolean detail) {
        RandomSource random = level.random;
        switch (kind) {
            case QUAKE_FISSURE -> fissure(origin, target, random);
            case QUAKE_ERUPT -> erupt(origin, size, random);
            default -> { return false; }
        }
        return true;
    }

    private static Vec3[] plane(Vec3 normal) {
        Vec3 n = normal.lengthSqr() < 1.0E-6 ? UP : normal.normalize();
        Vec3 a = Math.abs(n.y) > 0.9 ? new Vec3(1, 0, 0) : n.cross(UP).normalize();
        return new Vec3[] {a, a.cross(n).normalize()};
    }

    private static List<Vec3> ring(Vec3 center, Vec3[] axes, double radius, int points, double wobble, double phase) {
        List<Vec3> ring = new ArrayList<>();
        for (int s = 0; s <= points; s++) {
            double angle = s / (double) points * Math.PI * 2, r = radius * (1 + Math.sin(angle * 6 + phase) * wobble);
            ring.add(center.add(axes[0].scale(Math.cos(angle) * r)).add(axes[1].scale(Math.sin(angle) * r)));
        }
        return ring;
    }

    /** One stretch of a fault: a dark jagged crack in the ground, dust kicked up along it. */
    private static void fissure(Vec3 from, Vec3 to, RandomSource random) {
        Vec3 a = from.add(0, 0.04, 0), b = to.add(0, 0.04, 0);
        List<Vec3> path = ElectroEffects.channel(a, b, random, 0.14, 2);
        List<Vec3> flat = new ArrayList<>();
        for (Vec3 v : path) flat.add(new Vec3(v.x, a.y + (v.y - a.y) * 0.1, v.z));
        LightningRenderer.stroke(flat, 0.16F, 0.12F, CRACK, 0.8F, 50, 0);
        LightningRenderer.stroke(flat, 0.05F, 0.04F, DEEP, 0.35F, 10, 0);
        for (int i = 0; i < 3; i++) {
            Vec3 at = a.lerp(b, random.nextDouble());
            LightningRenderer.stroke(List.of(at, at.add((random.nextDouble() - 0.5) * 0.4, 0.4 + random.nextDouble() * 0.8, (random.nextDouble() - 0.5) * 0.4)),
                    0.12F, 0.02F, DUST, 0.45F, 10, random.nextInt(3));
        }
    }

    /** The ground bursting up: a ring of pressure, and dust and stone thrown up out of it. */
    private static void erupt(Vec3 at, float size, RandomSource random) {
        Vec3[] flat = {new Vec3(1, 0, 0), new Vec3(0, 0, 1)};
        for (int i = 0; i < 3; i++)
            LightningRenderer.stroke(ring(at.add(0, 0.05 + i * 0.05, 0), flat, (0.5 + i * 0.4) * size, 28, 0.06, i), 0.07F, 0.07F,
                    i == 0 ? CORE : WAVE, 0.6F - i * 0.15F, 8, i);
        for (int i = 0; i < 7; i++) {
            double angle = random.nextDouble() * Math.PI * 2, r = random.nextDouble() * 0.6 * size;
            Vec3 a = at.add(Math.cos(angle) * r, 0.05, Math.sin(angle) * r);
            LightningRenderer.stroke(List.of(a, a.add(Math.cos(angle) * 0.3, (0.8 + random.nextDouble() * 1.2) * size, Math.sin(angle) * 0.3)),
                    0.1F, 0.02F, i % 3 == 0 ? CORE : DUST, 0.5F, 10, random.nextInt(3));
        }
    }
}

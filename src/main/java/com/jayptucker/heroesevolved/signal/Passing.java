package com.jayptucker.heroesevolved.signal;

import com.jayptucker.heroesevolved.dungeon.Run;
import com.jayptucker.heroesevolved.dungeon.TunnelGeometry;
import com.jayptucker.heroesevolved.signal.PassingPayload.Phase;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashSet;
import java.util.Set;
import java.util.function.BiConsumer;

import static com.jayptucker.heroesevolved.dungeon.TunnelGeometry.*;

/**
 * The light of the 9:14, going round: the rails sing on the line it will take, and then it comes, from the crash and out to the west, through anybody
 * who is still in front of it. While somebody holds it at red it stays exactly where it is, wherever that is, and does nothing to anyone.
 */
public final class Passing {
    private final Run run;
    private final boolean hall;
    /** What it does to somebody it goes through, on line {@code n}. */
    private final BiConsumer<LivingEntity, Integer> through;
    private final Set<Integer> hit = new HashSet<>();
    private Phase phase = Phase.QUIET;
    private int age, sings = SINGS, lines, lit;
    private boolean red;

    public Passing(Run run, boolean hall, BiConsumer<LivingEntity, Integer> through) { this.run = run; this.hall = hall; this.through = through; }

    public Phase phase() { return phase; }
    public int age() { return age; }
    public int sings() { return sings; }
    public int lines() { return lines; }
    public int lit() { return lit; }
    public boolean red() { return red; }
    public double nose() { return TunnelGeometry.nose(hall, phase == Phase.RUNS ? age : 0); }

    /** The rails of {@code lines} (a bit each) sing for {@code ticks}; it stands at the end of {@code lit}, and goes there. */
    public void sings(int lines, int lit, int ticks) {
        phase = Phase.SINGS;
        this.lines = lines; this.lit = lit; sings = Math.max(1, ticks); age = 0;
        hit.clear();
        tell();
        for (int n = 0; n < 2; n++) if ((lines >> n & 1) != 0) sound(run.world(hall ? HALL_WAITS - 6 : LINE_END - 8, FEET, lineZ(n)), SoundEvents.AMETHYST_BLOCK_RESONATE, 3, .5F);
    }
    /** The points go over: whatever is coming comes down {@code line} instead. */
    public void turns(int line) { lit = lines = 1 << line; tell(); }
    /** Held at red, or let go again. */
    public void red(boolean now) { if (red != now) { red = now; tell(); } }
    public void quiet() { if (phase != Phase.QUIET || red) { phase = Phase.QUIET; red = false; age = 0; tell(); } }
    /** Straight away, however long they have been singing. */
    public void goes() {
        phase = Phase.RUNS;
        age = 0;
        hit.clear();
        tell();
        for (int n = 0; n < 2; n++) if ((lit >> n & 1) != 0) {
            Vec3 at = run.world(nose(), FEET + 2, lineZ(n));
            sound(at, SoundEvents.WARDEN_SONIC_BOOM, 3, .55F);
            sound(at, SoundEvents.ANVIL_LAND, 1.4F, .5F);
        }
    }

    /** One tick; true as it has just gone by. */
    public boolean tick() {
        if (red || phase == Phase.QUIET) return false;
        age++;
        if (phase == Phase.SINGS) {
            if (age % 10 == 0) for (int n = 0; n < 2; n++) if ((lines >> n & 1) != 0)
                sound(run.world(hall ? HALL_WAITS - 10 : LINE_END - 14, FEET, lineZ(n)), SoundEvents.AMETHYST_BLOCK_CHIME, 2.4F, .6F + .9F * age / sings);
            if (age >= sings) goes();
            return false;
        }
        double nose = nose();
        for (int n = 0; n < 2; n++) if ((lit >> n & 1) != 0) {
            // (What it is long for: whoever steps out behind the engine still steps into a train.)
            Vec3 a = run.world(Math.max(nose, hall ? HALL : MOUTH - 14), FEET - .5, MZ - 9), b = run.world(Math.min(nose + LIGHT_LONG, hall ? HALL_WAITS : LINE_END + 1), FEET + 4, MZ + 9);
            if (a.x >= b.x) continue;
            for (LivingEntity e : run.level.getEntitiesOfClass(LivingEntity.class, new AABB(a, b), LivingEntity::isAlive)) {
                if (e instanceof ServerPlayer p && (p.isCreative() || p.isSpectator()) || e instanceof SignalLever) continue;
                Vec3 at = e.position().subtract(Vec3.atLowerCornerOf(run.corner));
                if (!inTheWay(hall, n, at.x, at.z) || !hit.add(e.getId())) continue;
                through.accept(e, n);
            }
            if (age % 3 == 0) sound(run.world(nose, FEET + 1, lineZ(n)), SoundEvents.MINECART_RIDING, 2, .5F);
        }
        if (age < gone(hall)) return false;
        phase = Phase.QUIET;
        age = 0;
        tell();
        return true;
    }
    /** Thrown along by it. */
    public static void thrown(LivingEntity e) {
        e.setDeltaMovement(new Vec3(-1.05, .42, e.getDeltaMovement().z * .3));
        e.hurtMarked = true;
    }

    public PassingPayload shown() { return new PassingPayload(hall, phase, lines, lit, sings, age, red); }
    private void tell() {
        PassingPayload now = shown();
        Vec3 middle = run.world((HALL + LINE_END) / 2., FEET, MZ);
        for (ServerPlayer p : run.level.players()) if (p.distanceToSqr(middle) < 200 * 200) PacketDistributor.sendToPlayer(p, now);
    }
    private void sound(Vec3 at, net.minecraft.sounds.SoundEvent s, float volume, float pitch) { run.level.playSound(null, at.x, at.y, at.z, s, SoundSource.HOSTILE, volume, pitch); }
}

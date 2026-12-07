package com.jayptucker.heroesevolved.company;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A raid's agents fighting as one: the cover each has claimed (no two in the same spot), who may run for new cover now
 * (half of them at most; the rest stay down and keep shooting, so someone always covers the man moving), which one goes
 * round the side, and how long the one they're after has been out of everyone's sight or sitting still (a breacher's
 * flashbang answers both).
 */
public final class Squad {
    /** Seen this long without a break, they count as found again. */
    static final int FOUND = 20;
    /** Moved less than this, they count as sitting still. */
    static final double STILL = 3;

    private final List<CompanyAgentEntity> members = new ArrayList<>();
    private final Map<CompanyAgentEntity, BlockPos> claims = new HashMap<>();
    private final Set<CompanyAgentEntity> running = new HashSet<>();
    private CompanyAgentEntity flanker;
    private LivingEntity watched;
    private int unseen, seenRun, still;
    private Vec3 anchor;

    void join(CompanyAgentEntity a) {
        members.add(a);
        a.squad(this);
    }

    /** Its men still fighting. */
    public List<CompanyAgentEntity> members() {
        List<CompanyAgentEntity> out = new ArrayList<>();
        for (CompanyAgentEntity a : members) if (a.isAlive() && !a.outCold() && !a.isRemoved()) out.add(a);
        return out;
    }

    /** Whether someone else of the squad has claimed cover at (or right beside) {@code pos}. */
    boolean taken(CompanyAgentEntity a, BlockPos pos) {
        for (var e : claims.entrySet())
            if (e.getKey() != a && e.getKey().isAlive() && e.getValue().distSqr(pos) <= 2) return true;
        return false;
    }

    void claim(CompanyAgentEntity a, @Nullable BlockPos pos) {
        if (pos == null) claims.remove(a);
        else claims.put(a, pos);
    }

    /** Whether {@code a} may run for cover now: he already is, or fewer than half the squad are. */
    boolean mayRun(CompanyAgentEntity a) {
        if (running.contains(a)) return true;
        running.removeIf(m -> !m.isAlive() || m.outCold());
        return running.size() < Math.max(1, members().size() / 2);
    }

    void running(CompanyAgentEntity a, boolean on) {
        if (on) running.add(a);
        else running.remove(a);
    }

    public int running() { return running.size(); }

    /** Whether {@code a} is the one who goes round the side (one, in a squad of three or more). */
    boolean flanker(CompanyAgentEntity a) {
        List<CompanyAgentEntity> now = members();
        if (now.size() < 3) return false;
        if (flanker == null || !now.contains(flanker)) {
            flanker = null;
            for (CompanyAgentEntity m : now) if (m.kit() == CompanyAgentEntity.Kit.RIFLEMAN) { flanker = m; break; }
        }
        return flanker == a;
    }

    /** The way the rest of the squad lies from {@code threat}, flat and of length one (null if nobody else is near). */
    @Nullable Vec3 front(CompanyAgentEntity a, LivingEntity threat) {
        double x = 0, z = 0;
        for (CompanyAgentEntity m : members()) {
            if (m == a) continue;
            Vec3 d = m.position().subtract(threat.position());
            double l = Math.sqrt(d.x * d.x + d.z * d.z);
            if (l < .5) continue;
            x += d.x / l;
            z += d.z / l;
        }
        double l = Math.sqrt(x * x + z * z);
        return l < .1 ? null : new Vec3(x / l, 0, z / l);
    }

    /** Called every tick: who they're after, and whether any of them sees them now. */
    void watch(@Nullable LivingEntity target) {
        if (target != watched) {
            watched = target;
            unseen = seenRun = still = 0;
            anchor = target == null ? null : target.position();
        }
        if (target == null) return;
        boolean seen = false;
        for (CompanyAgentEntity m : members()) if (m.getSensing().hasLineOfSight(target)) { seen = true; break; }
        if (seen) {
            if (++seenRun >= FOUND) unseen = 0;
        } else {
            seenRun = 0;
            unseen++;
        }
        if (anchor == null || target.position().distanceToSqr(anchor) > STILL * STILL) {
            anchor = target.position();
            still = 0;
        } else still++;
    }

    /** How long {@code target} has been out of all their sight, if it is who they are after. */
    public int unseen(LivingEntity target) { return target == watched ? unseen : 0; }

    /** How long {@code target} has sat in one place, if it is who they are after. */
    public int still(LivingEntity target) { return target == watched ? still : 0; }
}

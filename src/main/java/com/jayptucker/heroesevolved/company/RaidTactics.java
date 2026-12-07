package com.jayptucker.heroesevolved.company;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.company.CompanyGeometry.*;

/**
 * How a raid's agent moves while he fights (his gun goal asks it every tick whether he may shoot now). With cover near:
 * run to it (only while fewer than half his squad are running, so the rest keep shooting), crouch behind it, come up or
 * step out, fire, and get down again; after a few peeks, move up to cover nearer. Hit while he's out, he gets straight
 * back down; walked round, so his cover no longer hides him, he finds another. With none: skeleton-style, he strafes side
 * to side as he shoots, backing off from anyone who comes close.
 */
public final class RaidTactics {
    public enum Phase { OPEN, RUN, DOWN, UP }

    private final CompanyAgentEntity a;
    private final Squad squad;
    Phase phase = Phase.OPEN;
    Cover.Spot spot;
    private int timer, retry, peeks, strafeTimer, runFor;
    private boolean strafeLeft, struck, pushing;

    RaidTactics(CompanyAgentEntity agent, Squad squad) {
        this.a = agent;
        this.squad = squad;
    }

    Phase phase() { return phase; }
    Cover.Spot spot() { return spot; }

    /** He was hit: if he is up, he gets down at once; if down, he stays down a while longer. */
    void struck() { struck = true; }

    /** His burst is done: back down behind his cover. */
    void fired() {
        if (phase == Phase.UP) down();
    }

    /** Out of the fight (no target, stunned, gone): cover released, standing. */
    void stop() {
        leave();
        a.crouch(false);
        a.getMoveControl().strafe(0, 0);
    }

    private void leave() {
        squad.claim(a, null);
        squad.running(a, false);
        spot = null;
        phase = Phase.OPEN;
    }

    private void down() {
        phase = Phase.DOWN;
        timer = COVER_HIDE + a.getRandom().nextInt(COVER_HIDE_SPREAD + 1);
    }

    /**
     * One tick of moving. {@code ready}: his gun is in his hand and loaded (not drawing, reloading or cooling down).
     * Returns whether he may aim and fire this tick.
     */
    boolean tick(LivingEntity target, boolean sees, double distSqr, boolean ready, double reach) {
        if (retry > 0) retry--;
        // In his face: no time for cover. The gun goal tases them, or he backs off as he shoots.
        if (distSqr < 4 * 4) {
            if (phase != Phase.OPEN) leave();
        }
        return switch (phase) {
            case OPEN -> open(target, sees, distSqr, reach);
            case RUN -> run(target);
            case DOWN -> hide(target, ready);
            case UP -> up(target, sees, distSqr, reach);
        };
    }

    private boolean open(LivingEntity target, boolean sees, double distSqr, double reach) {
        a.crouch(false);
        // A field tech still carrying his pylon fights from near enough to set it down (FieldTech's reach).
        boolean setting = a.pylons() > 0 && CompanyAgentEntity.gifted(target)
                && !com.jayptucker.heroesevolved.dampener.Dampening.dampened(target);
        double far = setting ? Math.min(reach, PYLON_REACH - 1) : reach;
        if (retry <= 0 && distSqr >= 4 * 4) {
            retry = COVER_RETRY;
            if (squad.mayRun(a)) {
                double best = setting ? PYLON_REACH - 3 : COVER_BEST;
                // Moving up: somewhere nearer than he is now.
                if (pushing) best = Math.max(COVER_NEAR + 1, Math.min(best, Math.sqrt(distSqr) - 4));
                pushing = false;
                Cover.Spot s = Cover.find(a.level(), a, target, far, best, p -> squad.taken(a, p),
                        squad.flanker(a) ? squad.front(a, target) : null);
                if (s != null) {
                    spot = s;
                    squad.claim(a, s.pos());
                    squad.running(a, true);
                    phase = Phase.RUN;
                    runFor = 0;
                    a.getMoveControl().strafe(0, 0);
                    a.getNavigation().moveTo(s.pos().getX() + .5, s.pos().getY(), s.pos().getZ() + .5, 1.25);
                    return false;
                }
            }
        }
        if (!sees || distSqr > reach * reach) {
            a.getMoveControl().strafe(0, 0);
            a.getNavigation().moveTo(target, 1.0);
            return false;
        }
        // Skeleton-style: side to side, backing off from anyone close, closing on anyone far.
        a.getNavigation().stop();
        if (--strafeTimer <= 0) {
            strafeTimer = STRAFE_SWITCH + a.getRandom().nextInt(STRAFE_SWITCH);
            strafeLeft = a.getRandom().nextBoolean();
        }
        double d = Math.sqrt(distSqr);
        float back = d < STRAFE_BACK ? -.5F : d > far * .75 ? .5F : 0;
        a.getMoveControl().strafe(back, strafeLeft ? .5F : -.5F);
        return true;
    }

    private boolean run(LivingEntity target) {
        a.crouch(false);
        if (a.blockPosition().equals(spot.pos())) {
            a.getNavigation().stop();
            squad.running(a, false);
            down();
            return false;
        }
        if (++runFor > 100 || !Cover.holds(a.level(), spot, target)) {
            // Can't get there, or it's no use now: look again.
            leave();
            retry = 0;
            return false;
        }
        walk(spot.at(), 1.25);
        return false;
    }

    /** Toward {@code to}: by path, and the last step straight (a path stops short of a block's middle). */
    private void walk(Vec3 to, double speed) {
        if (a.position().distanceToSqr(to) <= 2.5) {
            a.getNavigation().stop();
            a.getMoveControl().setWantedPosition(to.x, to.y, to.z, speed);
        } else if (a.getNavigation().isDone()) a.getNavigation().moveTo(to.x, to.y, to.z, speed);
    }

    private boolean hide(LivingEntity target, boolean ready) {
        a.getMoveControl().strafe(0, 0);
        if (!Cover.holds(a.level(), spot, target)) {
            // Walked round, or come too close: this cover is no good now.
            leave();
            retry = 0;
            return false;
        }
        Vec3 at = spot.at();
        if (!a.blockPosition().equals(spot.pos())) {
            a.crouch(false);
            walk(at, 1.1);
            return false;
        }
        // In his cover's block: down, and settled in the middle of it.
        if (a.position().distanceToSqr(at) > .01) a.getMoveControl().setWantedPosition(at.x, at.y, at.z, .6);
        a.crouch(true);
        if (struck) {
            struck = false;
            timer = Math.max(timer, COVER_HIDE);
        }
        if (--timer > 0 || !ready) return false;
        if (peeks >= COVER_PEEKS && squad.mayRun(a)) {
            peeks = 0;
            pushing = true;
            leave();
            retry = 0;
            return false;
        }
        peeks++;
        phase = Phase.UP;
        timer = COVER_PEEK;
        struck = false;
        return false;
    }

    private boolean up(LivingEntity target, boolean sees, double distSqr, double reach) {
        a.crouch(false);
        if (struck || --timer <= 0) {
            struck = false;
            down();
            return false;
        }
        if (!spot.low() && !a.blockPosition().equals(spot.peek())) {
            walk(spot.peekAt(), 1.1);
            return false;
        }
        a.getNavigation().stop();
        return sees && distSqr <= reach * reach;
    }
}

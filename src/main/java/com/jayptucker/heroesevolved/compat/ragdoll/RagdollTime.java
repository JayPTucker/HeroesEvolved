package com.jayptucker.heroesevolved.compat.ragdoll;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.time.TimeFlow;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The one place that talks to Sable (ryanhcode's physics) and Sable Ragdolls (Leonardoinc22's ragdolls on it), so a
 * ragdoll keeps time with the world. Both are optional, never on our classpath and never shipped, so they are reached by
 * name and every call is guarded: if either changes, this logs once and leaves ragdolls as they are.
 * <p>
 * Why: a ragdoll is not an entity the level ticks but a set of Sable rigid bodies (one per limb, jointed), stepped by
 * Sable's own physics a few substeps a tick. Slowed and stopped time reach what ticks, so a body thrown in Between
 * Seconds or Freeze flew and fell at full speed while everything round it crawled (Discord, December 2026). Before
 * every substep ({@code ForgeSablePrePhysicsTickEvent}) each ragdoll part inside a field is kept at the field's pace,
 * {@link TimeFlow#interval} as everything else that isn't a creature asks:
 * <ul>
 *   <li>its velocity is kept at the pace times its own (scaled by new over old whenever the pace changes), so it travels
 *       n times slower and its joints, which push in proportion, keep up;</li>
 *   <li>part of gravity's pull is taken back each substep, so it falls at the pace squared: the same arc, n times
 *       longer;</li>
 *   <li>where time is stopped it is held at the pose it had, its motion remembered and given back at the new pace when
 *       time runs again.</li>
 * </ul>
 * {@link Pace} is that arithmetic on its own, with no Sable in it, so the game tests can check it.
 */
public final class RagdollTime {
    private static final String EVENT = "dev.ryanhcode.sable.neoforge.event.ForgeSablePrePhysicsTickEvent";
    private static final String SYSTEM = "dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem";
    private static final String CONTAINER = "dev.ryanhcode.sable.api.sublevel.SubLevelContainer";
    private static final String SERVER_CONTAINER = "dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer";
    private static final String SUB_LEVEL = "dev.ryanhcode.sable.sublevel.SubLevel";
    private static final String SERVER_SUB_LEVEL = "dev.ryanhcode.sable.sublevel.ServerSubLevel";
    private static final String POSE = "dev.ryanhcode.sable.companion.math.Pose3d";
    private static final String HANDLE = "dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle";
    private static final String GRAVITY = "dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData";
    private static final String RAGDOLLS = "dev.leo.sableplayerragdoll.api.RagdollAPI";
    private static final String MOB_RAGDOLLS = "dev.leo.sableplayerragdoll.mob.MobRagdollAssembly";

    /** Each ragdoll part in or just out of a field, by its sub-level's id. */
    private static final Map<UUID, Pace> BODIES = new HashMap<>();
    private static boolean broken, warnedThread;
    private static MethodHandle system, timeStep, levelOf, container, subLevels, removed, id, pose, position, orientation,
            handle, valid, linear, angular, add, teleport, gravity, ragdoll, mobRagdoll;

    private RagdollTime() {}

    /** Called once while the mod is built: listens for Sable's physics steps if Sable and Sable Ragdolls are there. */
    public static void init() {
        Class<?> event;
        try {
            event = Class.forName(EVENT);
            Class.forName(RAGDOLLS);
        } catch (ClassNotFoundException | LinkageError notInstalled) {
            return;
        }
        try {
            var lookup = MethodHandles.publicLookup();
            Class<?> systemType = Class.forName(SYSTEM), containerType = Class.forName(CONTAINER),
                    serverContainer = Class.forName(SERVER_CONTAINER), subLevel = Class.forName(SUB_LEVEL),
                    serverSubLevel = Class.forName(SERVER_SUB_LEVEL), poseType = Class.forName(POSE),
                    handleType = Class.forName(HANDLE);
            system = lookup.findVirtual(event, "getPhysicsSystem", MethodType.methodType(systemType));
            timeStep = lookup.findVirtual(event, "getTimeStep", MethodType.methodType(double.class));
            levelOf = lookup.findVirtual(systemType, "getLevel", MethodType.methodType(ServerLevel.class));
            container = lookup.findStatic(containerType, "getContainer", MethodType.methodType(serverContainer, ServerLevel.class));
            subLevels = lookup.findVirtual(serverContainer, "getAllSubLevels", MethodType.methodType(List.class));
            removed = lookup.findVirtual(subLevel, "isRemoved", MethodType.methodType(boolean.class));
            id = lookup.findVirtual(subLevel, "getUniqueId", MethodType.methodType(UUID.class));
            pose = lookup.findVirtual(subLevel, "logicalPose", MethodType.methodType(poseType));
            position = lookup.findVirtual(poseType, "position", MethodType.methodType(Vector3d.class));
            orientation = lookup.findVirtual(poseType, "orientation", MethodType.methodType(Quaterniond.class));
            handle = lookup.findVirtual(systemType, "getPhysicsHandle", MethodType.methodType(handleType, serverSubLevel));
            valid = lookup.findVirtual(handleType, "isValid", MethodType.methodType(boolean.class));
            linear = lookup.findVirtual(handleType, "getLinearVelocity", MethodType.methodType(Vector3d.class, Vector3d.class));
            angular = lookup.findVirtual(handleType, "getAngularVelocity", MethodType.methodType(Vector3d.class, Vector3d.class));
            add = lookup.findVirtual(handleType, "addLinearAndAngularVelocity",
                    MethodType.methodType(void.class, Vector3dc.class, Vector3dc.class));
            teleport = lookup.findVirtual(handleType, "teleport",
                    MethodType.methodType(void.class, Vector3dc.class, org.joml.Quaterniondc.class));
            gravity = lookup.findStatic(Class.forName(GRAVITY), "getGravity",
                    MethodType.methodType(Vector3d.class, net.minecraft.world.level.Level.class));
            ragdoll = asks(Class.forName(RAGDOLLS), "isRagdollSubLevel", subLevel);
        } catch (Throwable t) {
            fail("find its physics steps", t);
            return;
        }
        try {
            // Mob ragdolls keep their parts in a list of their own; without it, only players' ragdolls keep time.
            mobRagdoll = asks(Class.forName(MOB_RAGDOLLS), "isRagdollPart", Class.forName(SUB_LEVEL));
        } catch (Throwable t) {
            HeroesEvolved.LOGGER.info("Sable Ragdolls has no mob part list here; only players' ragdolls keep slowed time");
        }
        @SuppressWarnings("unchecked") Class<Event> type = (Class<Event>) event;
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, type, RagdollTime::step);
        HeroesEvolved.LOGGER.info("Sable Ragdolls found: ragdolls slow and stop with time fields");
    }

    /**
     * {@code owner}'s question {@code name} about one part, always asked with the level, the part and its id: Sable Ragdolls asked it of the id alone
     * once, and since 0.8.1 at the latest of the part itself, or of the level and the id.
     */
    private static MethodHandle asks(Class<?> owner, String name, Class<?> part) throws ReflectiveOperationException {
        var lookup = MethodHandles.publicLookup();
        try {
            return MethodHandles.dropArguments(lookup.findStatic(owner, name, MethodType.methodType(boolean.class, UUID.class)), 0, ServerLevel.class, Object.class);
        } catch (NoSuchMethodException newer) { /* Asked another way. */ }
        try {
            return MethodHandles.dropArguments(lookup.findStatic(owner, name, MethodType.methodType(boolean.class, ServerLevel.class, UUID.class)), 1, Object.class);
        } catch (NoSuchMethodException newer) { /* And another. */ }
        MethodHandle one = lookup.findStatic(owner, name, MethodType.methodType(boolean.class, part)).asType(MethodType.methodType(boolean.class, Object.class));
        return MethodHandles.dropArguments(MethodHandles.dropArguments(one, 1, UUID.class), 0, ServerLevel.class);
    }

    /** Whether the link is working (for logs and checks). */
    public static boolean linked() { return system != null && !broken; }

    /** How many ragdoll parts are being kept at a field's pace right now. */
    public static int kept() { return BODIES.size(); }

    public static void clear() { BODIES.clear(); }

    private static void step(Event event) {
        if (broken) return;
        try {
            Object physics = system.invoke(event);
            ServerLevel level = (ServerLevel) levelOf.invoke(physics);
            if (level == null) return;
            if (!level.getServer().isSameThread()) {
                if (!warnedThread) HeroesEvolved.LOGGER.warn("Sable stepped physics off the server thread; ragdolls keep their own time");
                warnedThread = true;
                return;
            }
            if (BODIES.isEmpty() && !TimeFlow.anyField(level.getServer())) return;
            double dt = (double) timeStep.invoke(event);
            Object parts = container.invoke(level);
            if (parts == null) return;
            Vector3d pull = null;
            Set<UUID> seen = new HashSet<>();
            for (Object part : List.copyOf((List<?>) subLevels.invoke(parts))) {
                if ((boolean) removed.invoke(part)) continue;
                UUID key = (UUID) id.invoke(part);
                Pace pace = BODIES.get(key);
                if (pace == null && !isRagdoll(level, part, key)) continue;
                Object at = pose.invoke(part);
                Vector3d where = (Vector3d) position.invoke(at);
                int interval = TimeFlow.interval(level, where.x, where.z);
                if (pace == null && interval == 1) continue;
                Object body = handle.invoke(physics, part);
                if (body == null || !(boolean) valid.invoke(body)) continue;
                seen.add(key);
                if (pace == null) BODIES.put(key, pace = new Pace(level.dimension().location().toString()));
                if (pull == null) pull = (Vector3d) gravity.invoke(level);
                Vector3d v = (Vector3d) linear.invoke(body, new Vector3d()), w = (Vector3d) angular.invoke(body, new Vector3d());
                Vector3d dv = new Vector3d(), dw = new Vector3d();
                boolean hold = pace.step(Pace.rate(interval), v, w, pull, dt, where, (Quaterniond) orientation.invoke(at), dv, dw);
                if (hold) {
                    teleport.invoke(body, (Vector3dc) pace.heldAt, (org.joml.Quaterniondc) pace.heldTurn);
                    // Held still: whatever motion it has after the move is taken off, and gravity's next pull with it.
                    v = (Vector3d) linear.invoke(body, new Vector3d());
                    w = (Vector3d) angular.invoke(body, new Vector3d());
                    dv.set(v).negate().sub(pull.x * dt, pull.y * dt, pull.z * dt);
                    dw.set(w).negate();
                }
                if (dv.lengthSquared() > 0 || dw.lengthSquared() > 0) add.invoke(body, (Vector3dc) dv, (Vector3dc) dw);
                if (pace.free()) BODIES.remove(key);
            }
            // Parts of this world that are gone (the ragdoll got up or was cleared) are forgotten.
            String world = level.dimension().location().toString();
            BODIES.entrySet().removeIf(e -> e.getValue().world.equals(world) && !seen.contains(e.getKey()));
        } catch (Throwable t) {
            fail("keep a ragdoll at a field's pace", t);
            BODIES.clear();
        }
    }

    private static boolean isRagdoll(ServerLevel level, Object part, UUID key) throws Throwable {
        if ((boolean) ragdoll.invoke(level, part, key)) return true;
        if (mobRagdoll == null) return false;
        try {
            return (boolean) mobRagdoll.invoke(level, part, key);
        } catch (Throwable t) {
            mobRagdoll = null;
            HeroesEvolved.LOGGER.warn("Sable Ragdolls' mob part list stopped answering; only players' ragdolls keep slowed time", t);
            return false;
        }
    }

    private static void fail(String what, Throwable t) {
        if (!broken) HeroesEvolved.LOGGER.warn("Sable Ragdolls link failed ({}); ragdolls ignore slowed time", what, t);
        broken = true;
    }

    /**
     * One rigid body kept at a field's pace: the arithmetic, with no Sable in it. The body's real velocity is kept at
     * {@code rate} times the velocity it has in its own slowed time; {@link #step} returns the velocity to add before a
     * physics substep (and whether to hold the body where it is).
     */
    public static final class Pace {
        final String world;
        /** The pace this body was last kept at: 1 runs free, 0 is stopped. */
        double rate = 1;
        /** Stopped: its motion when time stopped (in its own time), and the pose it is held at. */
        final Vector3d keptLinear = new Vector3d(), keptAngular = new Vector3d(), heldAt = new Vector3d();
        final Quaterniond heldTurn = new Quaterniond();

        public Pace(String world) { this.world = world; }

        /** A field's pace from {@link TimeFlow#interval}: 1, a fraction where it is slowed, 0 where it is stopped. */
        public static double rate(int interval) { return interval <= 0 ? 0 : 1.0 / interval; }

        /** Done with: back at full pace, nothing held. */
        public boolean free() { return rate == 1; }

        public double pace() { return rate; }

        /**
         * The change to make to a body moving at {@code linear} and {@code angular} before a substep of {@code dt}
         * seconds under {@code gravity}, now that time runs at {@code to} where it is: written into {@code addLinear}
         * and {@code addAngular}. Returns true while the body is to be held at {@link #heldAt} (stopped time); the
         * caller then takes off whatever motion is left after the move.
         */
        public boolean step(double to, Vector3dc linear, Vector3dc angular, Vector3dc gravity, double dt,
                            Vector3dc at, org.joml.Quaterniondc turn, Vector3d addLinear, Vector3d addAngular) {
            double from = rate;
            rate = to;
            addLinear.zero();
            addAngular.zero();
            if (to == 0) {
                if (from > 0) {
                    // Time stops: remember how it moved, in its own time, and where it is.
                    keptLinear.set(linear).div(from);
                    keptAngular.set(angular).div(from);
                    heldAt.set(at);
                    heldTurn.set(turn);
                }
                return true;
            }
            if (from == 0) {
                // Time runs again: it picks up the motion it had, at the new pace.
                addLinear.set(keptLinear).mul(to).sub(linear);
                addAngular.set(keptAngular).mul(to).sub(angular);
            } else if (from != to) {
                addLinear.set(linear).mul(to / from - 1);
                addAngular.set(angular).mul(to / from - 1);
            }
            // Gravity pulls a full substep's worth; all but the pace squared of it is taken back.
            if (to < 1) addLinear.sub(new Vector3d(gravity).mul((1 - to * to) * dt));
            return false;
        }
    }
}

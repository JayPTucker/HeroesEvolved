package com.jayptucker.heroesevolved.forcefield;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Whose doing whatever the server is doing right now is, and where they stood when they began it.
 *
 * <p>Another mod's staff hurts by plain "magic", its spell slows somebody without saying who cast it, a drill on a turning arm
 * just changes a block: nothing in the harm itself says that it came through a wall. But all of it happens while somebody is
 * having their turn. So every turn is noted here, one inside another (a shot flies, and in its turn a blast goes off), and
 * {@link Fields} asks where the turn is being taken from. No mod has to be known by name, and none has to know of walls.</p>
 *
 * <p>Turns are noted by an entity's tick, a block's or a machine's tick, a player's own tick, their packets and their mods' key
 * presses, and an explosion ({@code mixin/ForceFieldTurns...}). What is put off for later keeps whose it was ({@link #kept}). In a
 * world where no wall stands nothing is noted, and it costs nothing.</p>
 */
public final class Act {
    /** (Only the server's own thread writes it. A client in the same game may read it, and finds a level that isn't its own.) */
    private static @Nullable Act now;

    final ServerLevel level;
    final Vec3 from;
    /** Whose turn it is, or null for a block's or a blast's. */
    final @Nullable Entity who;
    /** Whether it is a block's: a machine, a dispenser, a fire. */
    final boolean machine;
    /** The turn this one is part of. */
    final @Nullable Act outer;

    private Act(ServerLevel level, Vec3 from, @Nullable Entity who, boolean machine, @Nullable Act outer) {
        this.level = level;
        this.from = from;
        this.who = who;
        this.machine = machine;
        this.outer = outer;
    }

    static @Nullable Act now() { return now != null || OWED.isEmpty() ? now : owed(); }

    /** {@code work} is {@code who}'s own doing. */
    public static void by(Entity who, Runnable work) { during(who.level(), who.position(), who, false, work); }
    /** {@code work} is the doing of the block at {@code at}. */
    public static void machine(Level level, BlockPos at, Runnable work) { during(level, Vec3.atCenterOf(at), null, true, work); }
    /** {@code work} is what a blast round {@code centre} does. */
    public static void blast(Level level, Vec3 centre, Runnable work) { during(level, centre, null, false, work); }

    private static void during(Level level, Vec3 from, @Nullable Entity who, boolean machine, Runnable work) {
        if (!(level instanceof ServerLevel world) || !Fields.any(world) || !world.getServer().isSameThread()) { work.run(); return; }
        Act before = now;
        now = new Act(world, from, who, machine, before);
        try { work.run(); } finally { now = before; }
    }

    /** {@code work} is done for the console, and walls don't mind it. */
    public static void nobody(Runnable work) {
        Act before = now;
        if (before == null || !before.level.getServer().isSameThread()) { work.run(); return; }
        now = null;
        try { work.run(); } finally { now = before; }
    }

    /** {@code work}, to be done later, as the doing of whoever's turn it is now. */
    public static Runnable kept(Runnable work) {
        Act mine = now;
        if (mine == null || !mine.level.getServer().isSameThread()) return work;
        return () -> {
            Act before = now;
            now = mine;
            try { work.run(); } finally { now = before; }
        };
    }

    /**
     * For a method of another mod's that can't be wrapped, only met on its way in and out: {@code who}'s turn begins, until
     * {@link #ends}. (One that throws never ends: {@link #over}.)
     */
    public static void begins(Entity who) {
        if (who.level() instanceof ServerLevel world && Fields.any(world) && world.getServer().isSameThread()) now = new Act(world, who.position(), who, false, now);
    }
    public static void ends(Entity who) { if (now != null && now.who == who && !who.level().isClientSide) now = now.outer; }
    /** Between ticks it is nobody's turn. */
    static void over() {
        now = null;
        if (!OWED.isEmpty()) OWED.values().removeIf(o -> o.act.level.getGameTime() > o.until);
    }

    // ------------------------------------------------------------------
    // What a blast still owes
    // ------------------------------------------------------------------

    /**
     * A really big bomb of another mod's is over in one tick, and what it does isn't: its crater is dug over the next seconds by the
     * mod's own clock, in nobody's turn. So where a mod's things were spent is remembered a while, and what that mod's own code goes
     * on to do when it is nobody's turn is done from there.
     */
    private static final Map<String, Owed> OWED = new HashMap<>();
    private static final class Owed {
        final Act act;
        /** (Five seconds from when that mod last did anything, and a minute at most: some look about them every tick for good.) */
        final long most;
        long until;
        Owed(Act act) { this.act = act; most = act.level.getGameTime() + 1200; renew(); }
        void renew() { until = Math.min(most, act.level.getGameTime() + 100); }
    }
    private static final StackWalker WHOSE = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

    /** {@code spent}, a bomb or a shot, is gone. */
    static void spent(Entity spent) {
        String mod = BuiltInRegistries.ENTITY_TYPE.getKey(spent.getType()).getNamespace();
        if (spent.level() instanceof ServerLevel level && !mod.equals(ResourceLocation.DEFAULT_NAMESPACE) && !mod.equals(HeroesEvolved.MOD_ID)) spent(mod, level, spent.position());
    }
    static void spent(String mod, ServerLevel level, Vec3 at) { OWED.put(mod, new Owed(new Act(level, at, null, false, null))); }
    /** (A mod's classes are in a module of the mod's name. Its code is looked for only in the seconds after one of its things was spent.) */
    private static @Nullable Act owed() {
        if (!OWED.values().iterator().next().act.level.getServer().isSameThread()) return null;
        Owed owed = WHOSE.walk(frames -> frames.map(f -> OWED.get(f.getDeclaringClass().getModule().getName())).filter(Objects::nonNull).findFirst().orElse(null));
        if (owed == null) return null;
        owed.renew();
        return owed.act;
    }
    static void stopped() { now = null; OWED.clear(); }
}

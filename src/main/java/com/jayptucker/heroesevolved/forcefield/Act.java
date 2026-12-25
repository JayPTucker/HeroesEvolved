package com.jayptucker.heroesevolved.forcefield;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.ClientFields;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLEnvironment;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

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
    /** (Only the server's own thread writes it, and only there does it mean anything: {@link #now()}.) */
    private static volatile @Nullable Act now;

    final ServerLevel level;
    final Vec3 from;
    /** Whose turn it is, or null for a block's or a blast's. */
    final @Nullable Entity who;
    /** Whether it is a block's: a machine, a dispenser, a fire. */
    final boolean machine;
    /** The turn this one is part of. */
    final @Nullable Act outer;
    /** How many blocks have been taken away in it. */
    private int dug;

    private Act(ServerLevel level, Vec3 from, @Nullable Entity who, boolean machine, @Nullable Act outer) {
        this.level = level;
        this.from = from;
        this.who = who;
        this.machine = machine;
        this.outer = outer;
    }

    static @Nullable Act now() {
        // (What another mod does on a thread of its own is nobody's turn, whatever the server is at just then.)
        Act mine = now;
        if (mine != null && mine.level.getServer().isSameThread()) return mine;
        return OWED.isEmpty() ? null : owed();
    }

    /** {@code work} is {@code who}'s own doing. */
    public static void by(Entity who, Runnable work) { during(who.level(), who.position(), who, false, work); }
    /** {@code work} is the doing of the block at {@code at}. */
    public static void machine(Level level, BlockPos at, Runnable work) { during(level, Vec3.atCenterOf(at), null, true, work); }
    /** {@code work} is what a blast round {@code centre} does. */
    public static void blast(Level level, Vec3 centre, Runnable work) { during(level, centre, null, false, work); }

    /** Whether {@code level} is what a player sees: their own game moves them in it. (A server has made-up levels of other mods' that say so too.) */
    static boolean own(Level level) { return level.isClientSide && FMLEnvironment.dist.isClient(); }

    private static void during(Level level, Vec3 from, @Nullable Entity who, boolean machine, Runnable work) {
        if (own(level)) { ClientFields.during(from, work); return; }
        if (!(level instanceof ServerLevel world) || !Fields.any(world) || !world.getServer().isSameThread()) { work.run(); return; }
        Act before = now;
        now = new Act(world, from, who, machine, before);
        // (Once a second is enough for something that stands about: a bomb with its fuse lit.)
        if (who != null && !(who instanceof LivingEntity) && who.tickCount % 20 == 1) sets(now, module(who.getClass()), false);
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
     * A really big bomb of another mod's is over in one tick, and what it does isn't: its crater is dug over the next seconds, partly
     * by the mod's own clock, in nobody's turn. So where a mod's thing dug a great hole is remembered a while, and what that mod's
     * own code goes on to do when it is nobody's turn is done from there.
     */
    private static final Map<String, Owed> OWED = new HashMap<>();
    /** So many blocks gone in one turn is a bomb, not a drill. */
    private static final int BOMB = 30;
    private static final class Owed {
        final Act act;
        /** (Five seconds from when that mod last did anything, and a minute at most: some look about them every tick for good.) */
        final long most;
        long until;
        Owed(Act act) { this.act = act; most = act.level.getGameTime() + 1200; renew(); }
        void renew() { until = Math.min(most, act.level.getGameTime() + 100); }
    }
    private static final StackWalker WHOSE = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);

    /** A block is taken away, or would be if there were no wall. */
    static void digs() {
        Act act = now;
        while (act != null && act.who == null) act = act.outer;
        if (act == null || act.who instanceof LivingEntity || ++act.dug != BOMB) return;
        String mod = BuiltInRegistries.ENTITY_TYPE.getKey(act.who.getType()).getNamespace();
        if (!mod.equals(ResourceLocation.DEFAULT_NAMESPACE) && !mod.equals(HeroesEvolved.MOD_ID) && !Fields.sheltered(act)) bomb(mod, act.level, act.from);
    }
    static void bomb(String mod, ServerLevel level, Vec3 at) { OWED.put(mod, new Owed(new Act(level, at, null, false, null))); }
    /** (A mod's classes are in a module of the mod's name. Its code is looked for only in the seconds after a bomb of its.) */
    private static @Nullable Act owed() {
        if (!OWED.values().iterator().next().act.level.getServer().isSameThread()) return null;
        Owed owed = WHOSE.walk(frames -> frames.map(f -> OWED.get(f.getDeclaringClass().getModule().getName())).filter(Objects::nonNull).findFirst().orElse(null));
        if (owed == null) return null;
        owed.renew();
        return owed.act;
    }

    // ------------------------------------------------------------------
    // What somebody has set going
    // ------------------------------------------------------------------

    /**
     * A weapon of another mod's may only set something going: a sword that is swung once, or a bomb that is lit, and then the mod's
     * own clock digs up the land for half a minute, in nobody's turn. So every wall remembers whose things have lately been used or
     * have stood about outside it ({@code ForceField.going}), and what that mod's own code then does behind it was done from there
     * ({@link #setGoing}).
     */
    private static final int LASTS = 1200;
    /** So far from a wall it is nothing to do with it. */
    private static final double REACHES = 420;
    /** The game's own things, which do what they do at once, and ours, which ask {@link Fields} themselves. */
    private static final Set<String> OURS = Set.of("", "minecraft", "neoforge", "java.base", HeroesEvolved.MOD_ID);
    private static String module(Class<?> of) { String name = of.getModule().getName(); return name == null ? "" : name; }

    /** {@code p} uses whatever they hold, and a thing of the mod that {@code theirs} belongs to: a spell, or what a key of its does. */
    public static void uses(ServerPlayer p, @Nullable Object theirs) {
        if (!Fields.any(p.serverLevel()) || !p.server.isSameThread()) return;
        Act act = new Act(p.serverLevel(), p.position(), p, false, null);
        for (InteractionHand hand : InteractionHand.values()) {
            Item held = p.getItemInHand(hand).getItem();
            sets(act, BuiltInRegistries.ITEM.getKey(held).getNamespace(), true);
            sets(act, module(held.getClass()), true);
        }
        if (theirs != null) sets(act, module(theirs.getClass()), true);
    }
    private static void sets(Act act, String mod, boolean used) { if (!OURS.contains(mod)) going(act, mod, used); }
    static void going(ServerPlayer p, String mod) { going(new Act(p.serverLevel(), p.position(), p, false, null), mod, true); }
    private static void going(Act act, String mod, boolean used) {
        long until = act.level.getGameTime() + LASTS;
        for (ForceField f : Fields.ALL) if (Fields.reachesInto(f, act) && f.shape().off(act.from) < REACHES) {
            f.going.put(mod, until);
            if (used && !mod.equals("create")) f.used.put(mod, until);
        }
    }

    /** Whether it is nobody's turn, and what is running is a mod's own code that somebody outside {@code f} has set going. (On any thread: one bomb kills from its own.) */
    static boolean setGoing(ForceField f) { return running(f, f.going); }
    /**
     * The same, asked of a mod that is only looking for who is near: a spell that then holds them up in the air, or takes their life
     * itself. Here it has to have been used, not just stand about, or a mod with one cart out there would never find anybody in
     * here for those who live here. (Create's clock carries people on everybody's lifts at once, and has a question of its own:
     * {@link Fields#sweeps}.)
     */
    static boolean looks(ForceField f) { return running(f, f.used); }
    private static boolean running(ForceField f, Map<String, Long> mods) {
        if (mods.isEmpty() || now() != null) return false;
        long time = f.level.getGameTime();
        return WHOSE.walk(frames -> frames.anyMatch(frame -> mods.getOrDefault(module(frame.getDeclaringClass()), -1L) >= time));
    }

    static void stopped() { now = null; OWED.clear(); }
}

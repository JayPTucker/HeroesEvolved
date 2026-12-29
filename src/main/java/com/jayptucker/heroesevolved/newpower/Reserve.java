package com.jayptucker.heroesevolved.newpower;

import com.jayptucker.heroesevolved.network.ReserveStatePayload;
import com.jayptucker.heroesevolved.time.PlayerTimeSlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A new-world power's resource, carried where everyone can see it (Aurora's Lodes, Sunborn's Daylight), and its
 * Overcharge. Two gauges: the resource, which moves spend and the world gives back, and the <b>glow</b>, which only fills
 * while the resource is full. A full glow starts a <b>surge</b>: moves cost none of the resource and grow; after
 * {@link #safeTicks} it starts to hurt, a little more each second; and when it ends the wielder is <b>spent</b> for
 * longer the longer they held it. One subclass per power says how it fills and what a surge does to them.
 *
 * <p>Pools keep their {@code ServerPlayer} (game-test and fake players are in no list), tick on the server tick and are
 * synced on change to everyone watching, who draw it every frame.
 */
public abstract class Reserve {
    /** How long a surge runs before it starts to burn, and the longest it leaves its wielder spent. */
    public static final int SAFE_TICKS = 160, SPENT_LEAST = 60, SPENT_MOST = 200;
    /** Surge modes, synced. */
    public static final int CALM = 0, SURGE = 1, BURNING = 2, SPENT = 3;

    public static final class Pool {
        public final ServerPlayer player;
        public double amount, glow;
        /** Away from the body but not spent (on a board, in flight): the art takes them off the orbit. */
        public int away;
        public long surgeAt = -1000, spentUntil = -1000, spentAt = -1000;
        public boolean surging;
        /** Its glow was given to them whole ({@code ore/DoseItem}), so it stays until they use it. */
        public boolean given;
        /** When a capstone last started a surge for free. */
        public long freeAt = -100_000;
        private long syncedAt = -1000;
        private long synced = Long.MIN_VALUE;
        Pool(ServerPlayer player) { this.player = player; }
    }

    private final ResourceLocation power;
    private final Map<UUID, Pool> pools = new HashMap<>();
    private long ticked = -1000;
    private static final List<Reserve> ALL = new CopyOnWriteArrayList<>();

    protected Reserve(ResourceLocation power) { this.power = power; ALL.add(this); }
    /** Every one whose power has been touched since the game started. */
    public static List<Reserve> everyOne() { return List.copyOf(ALL); }
    /** Whether anything calls {@link #tick}: without it nothing comes in, the picture never changes, and an Overcharge never ends. */
    public boolean ticking(long now) { return now - ticked <= 1; }

    /** Whether something from outside can put some of it back (Lodes, Daylight, Bark, Grey: what is carried, and not a count of what is out). */
    protected boolean refills() { return false; }

    /** Puts {@code share} of whatever {@code p}'s power carries back in them ({@code ore/DoseItem}). */
    public static void refresh(ServerPlayer p, double share) {
        for (Reserve r : ALL) if (r.refills() && r.authorized(p)) { r.give(p, r.capacity(p) * share, false); r.sync(p, true); }
    }

    /** What the power awake in {@code p} runs on, or null. */
    public static @org.jetbrains.annotations.Nullable Reserve awake(ServerPlayer p) {
        for (Reserve r : ALL) if (r.authorized(p)) return r;
        return null;
    }

    /** Fills the glow at once: the Overcharge is theirs to start. Nothing during one, or straight after. */
    public void overcharge(ServerPlayer p) {
        Pool pool = pool(p);
        if (pool.surging || spent(p)) return;
        pool.glow = 1;
        pool.given = true;
        sync(p, true);
    }

    public final ResourceLocation power() { return power; }

    public static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }

    /** How much {@code p} can carry at their Level. */
    public abstract double capacity(ServerPlayer p);
    /** What comes in this tick on its own (the ground's iron, the sun). */
    protected abstract double income(ServerPlayer p, Pool pool);
    /** Ticks after spending before it refills. */
    protected int pause() { return 0; }
    /** Called each tick of a surge; {@code over} is how many ticks past the safe time it has run (0 before). */
    protected void surged(ServerPlayer p, Pool pool, int over) {}
    protected void surgeStarted(ServerPlayer p, Pool pool) {}
    /** A surge ended after {@code held} ticks. */
    protected void surgeEnded(ServerPlayer p, Pool pool, int held) {}
    protected int safeTicks(ServerPlayer p) { return SAFE_TICKS; }
    protected int spentTicks(ServerPlayer p, int held) { return Math.min(SPENT_MOST, SPENT_LEAST + held / 3); }
    /** Extra state for the art, packed in 16 bits (a power's own meaning). */
    protected int flags(ServerPlayer p) { return 0; }

    public boolean authorized(ServerPlayer p) { return NewPowers.wields(p, power); }

    public Pool pool(ServerPlayer p) {
        Pool pool = pools.get(p.getUUID());
        if (pool == null || pool.player != p) { pool = new Pool(p); pool.amount = capacity(p); pools.put(p.getUUID(), pool); }
        return pool;
    }

    /** Everyone's who has one now. */
    public List<Pool> pools() { return List.copyOf(pools.values()); }

    public double of(ServerPlayer p) { return authorized(p) ? pool(p).amount : 0; }

    public boolean has(ServerPlayer p, double amount) { return surging(p) || of(p) >= amount - 1e-6; }

    /** Spends up to {@code amount}; returns what was really spent (all of it, for nothing, during a surge). */
    public double spend(ServerPlayer p, double amount) {
        Pool pool = pool(p);
        if (pool.surging) return amount;
        double spent = Math.min(pool.amount, amount);
        pool.amount -= spent; pool.spentAt = now(p);
        return spent;
    }

    /** Puts some back. What doesn't fit goes to the glow while {@code overfills} (iron pulled in, never a moment's trickle). */
    public void give(ServerPlayer p, double amount, boolean overfills) {
        if (amount <= 0) return;
        Pool pool = pool(p);
        double room = Math.max(0, capacity(p) - pool.amount), in = Math.min(room, amount);
        pool.amount += in;
        if (overfills && !pool.surging && amount > in) glow(p, (amount - in) / (capacity(p) * GLOW_SHARE));
    }
    /** How many times over the room must be filled again for a full glow. */
    private static final double GLOW_SHARE = .75;

    public void glow(ServerPlayer p, double share) {
        Pool pool = pool(p);
        if (!pool.surging && !spent(p)) pool.glow = Math.clamp(pool.glow + share, 0, 1);
    }

    public void fill(ServerPlayer p) { pool(p).amount = capacity(p); sync(p, true); }

    // ---- The surge

    public boolean surging(ServerPlayer p) { Pool pool = pools.get(p.getUUID()); return pool != null && pool.player == p && pool.surging; }

    public boolean spent(ServerPlayer p) { Pool pool = pools.get(p.getUUID()); return pool != null && pool.player == p && now(p) < pool.spentUntil; }

    public boolean ready(ServerPlayer p) { return !surging(p) && !spent(p) && pool(p).glow >= 1 - 1e-6; }

    /** Starts a surge ({@code free}: a capstone's, without the glow). */
    public boolean surge(ServerPlayer p, boolean free) {
        Pool pool = pool(p);
        if (pool.surging || spent(p) || !free && !ready(p)) return false;
        pool.surging = true; pool.surgeAt = now(p); pool.glow = 1; pool.given = false;
        if (free) pool.freeAt = now(p);
        surgeStarted(p, pool);
        sync(p, true);
        return true;
    }

    public boolean endSurge(ServerPlayer p) {
        Pool pool = pools.get(p.getUUID());
        if (pool == null || !pool.surging) return false;
        int held = (int) (now(p) - pool.surgeAt);
        pool.surging = false; pool.glow = 0;
        pool.spentUntil = now(p) + spentTicks(p, held);
        surgeEnded(p, pool, held);
        sync(p, true);
        return true;
    }

    /** What a move's damage and width are multiplied by right now. */
    public double strength(ServerPlayer p) { return surging(p) ? 1.35 : 1; }

    // ---- Ticking and syncing

    public void tick(MinecraftServer server) {
        long time = server.overworld().getGameTime();
        ticked = time;
        if (time % 20 == 0) for (ServerPlayer p : server.getPlayerList().getPlayers()) if (authorized(p)) pool(p);
        for (Pool pool : List.copyOf(pools.values())) {
            ServerPlayer p = pool.player;
            if (p.isRemoved() && !p.isAlive() || !authorized(p)) {
                pools.remove(p.getUUID());
                send(p, new ReserveStatePayload(p.getId(), power.getPath(), 0, 0, 0, CALM, 0, 0, 0));
                continue;
            }
            double cap = capacity(p);
            if (pool.amount > cap) pool.amount = cap;
            double rate = PlayerTimeSlow.rate(p);
            if (!pool.surging && time - pool.spentAt >= pause()) {
                double in = income(p, pool) * rate;
                if (in > 0) pool.amount = Math.min(cap, pool.amount + in);
                else if (in < 0) pool.amount = Math.max(0, pool.amount + in);
            }
            if (pool.surging) {
                int age = (int) (time - pool.surgeAt), safe = safeTicks(p);
                // The gauge runs down as the surge does, so the ring on the body is its clock.
                pool.glow = Math.clamp(1 - age / (double) safe, 0, 1);
                surged(p, pool, Math.max(0, age - safe));
                if (!p.isAlive()) endSurge(p);
            }
            sync(p, false);
        }
    }

    /** On change, and every five seconds for anyone who came into view. */
    public void sync(ServerPlayer p, boolean force) {
        Pool pool = pools.get(p.getUUID());
        if (pool == null) return;
        long time = now(p);
        int mode = spent(p) ? SPENT : !pool.surging ? CALM : time - pool.surgeAt > safeTicks(p) ? BURNING : SURGE;
        int growth = NewPowers.growth(NewPowers.level(p, power)), flags = flags(p);
        // Steps of a hundredth of the room are what the art can show, and all a packet is worth.
        int amount = (int) Math.round(pool.amount * 10), cap = (int) Math.round(capacity(p) * 10), glow = (int) Math.round(pool.glow * 50);
        long key = ((((long) (cap >= 300 ? amount / 10 : amount) * 4001 + cap) * 53 + glow) * 5 + mode) * 5 + growth;
        key = key * 65537 + flags * 31L + pool.away;
        if (!force && key == pool.synced && time - pool.syncedAt < 100) return;
        pool.synced = key; pool.syncedAt = time;
        send(p, new ReserveStatePayload(p.getId(), power.getPath(), amount, cap, glow, mode, growth, pool.away, flags));
    }

    private static void send(ServerPlayer p, ReserveStatePayload payload) {
        if (p.connection == null) return;
        try {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, payload);
        } catch (RuntimeException ignored) {
            // A game-test fake player has no tracking set; the state still lives on the server.
        }
    }

    public void forget(ServerPlayer p) {
        if (pools.remove(p.getUUID()) != null) send(p, new ReserveStatePayload(p.getId(), power.getPath(), 0, 0, 0, CALM, 0, 0, 0));
    }

    public void clear() { pools.clear(); }
}

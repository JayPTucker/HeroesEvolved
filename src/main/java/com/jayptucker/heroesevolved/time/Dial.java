package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The seconds a Space-Time user has taken ({@link Seconds}), standing behind their shoulders as the marks of a clock face: a mark
 * for each. Nothing fills it but taking them, and one that isn't spent goes out ({@link Seconds#KEEPS}). Take one more than it
 * holds and a thirteenth mark lights in the middle, where there isn't an hour: that is the glow, and it is {@link ThirteenthHour}.
 */
public final class Dial extends Reserve {
    public static final Dial DIAL = new Dial();
    /** How near a clock, a bell or a sundial keeps a second twice as long. */
    private static final int BESIDE = 5;

    /** Each second's age on its owner's back, oldest first; and the thirteenth's, or -1. */
    private static final class Marks {
        final Deque<double[]> ages = new ArrayDeque<>();
        double over = -1, pace = 1;
        long paced = -1000;
    }
    private final Map<UUID, Marks> marks = new HashMap<>();

    private Dial() { super(ModAbilities.TIME_MANIPULATION_ID); }

    private Marks marks(ServerPlayer p) { return marks.computeIfAbsent(p.getUUID(), id -> new Marks()); }

    /** Four marks at Level 1, eight at 10 and all twelve at 20. */
    public static int room(int level) { return level >= 20 ? 12 : level >= 10 ? 8 : 4; }

    @Override public double capacity(ServerPlayer p) { return room(NewPowers.level(p, power())); }

    @Override public Pool pool(ServerPlayer p) {
        Pool pool = super.pool(p);
        pool.amount = marks(p).ages.size();
        return pool;
    }

    /** Seconds on the dial now. */
    public int count(ServerPlayer p) { return authorized(p) ? marks(p).ages.size() : 0; }

    /** Another second is theirs. One more than there is room for is the thirteenth. */
    void add(ServerPlayer p) {
        Marks m = marks(p);
        if (m.ages.size() < capacity(p)) m.ages.addLast(new double[1]);
        else if (!surging(p) && !spent(p)) { m.over = 0; pool(p).glow = 1; }
        else { m.ages.pollFirst(); m.ages.addLast(new double[1]); }
        pool(p);
        sync(p, true);
    }

    @Override public void give(ServerPlayer p, double amount, boolean overfills) {
        for (int i = 0; i < Math.floor(amount + 1e-6); i++) if (overfills || count(p) < capacity(p)) add(p);
    }

    /** Uses whole seconds, the oldest first; all of it for nothing while the Thirteenth Hour strikes. */
    @Override public double spend(ServerPlayer p, double amount) {
        if (surging(p)) return amount;
        Marks m = marks(p);
        int spent = 0;
        while (spent < Math.floor(amount + 1e-6) && !m.ages.isEmpty()) { m.ages.pollFirst(); spent++; }
        if (spent > 0) { pool(p).spentAt = now(p); sync(p, true); }
        return spent;
    }
    /** One second, if there is one. */
    public boolean one(ServerPlayer p) { return authorized(p) && spend(p, 1) >= 1; }

    @Override public void fill(ServerPlayer p) {
        Marks m = marks(p);
        m.ages.forEach(age -> age[0] = 0);
        while (m.ages.size() < capacity(p)) m.ages.addLast(new double[1]);
        super.fill(p);
    }

    /** Ages every mark a tick; whatever has been kept too long goes out. */
    @Override protected double income(ServerPlayer p, Pool pool) {
        Marks m = marks(p);
        while (m.ages.size() > capacity(p)) m.ages.pollFirst();
        if (!m.ages.isEmpty() || m.over >= 0) {
            if (now(p) - m.paced >= 20) { m.paced = now(p); m.pace = Seconds.KEEPS / (double) keeps(p); }
            for (double[] age : m.ages) age[0] += m.pace;
            while (!m.ages.isEmpty() && m.ages.peekFirst()[0] >= Seconds.KEEPS) m.ages.pollFirst();
            if (m.over >= 0 && (m.over += m.pace) >= Seconds.KEEPS) { m.over = -1; pool.glow = 0; }
        }
        pool.amount = m.ages.size();
        return 0;
    }

    /** How long a second keeps where they are: a minute beside something that tells the time, fifteen seconds where nothing can. */
    static int keeps(ServerPlayer p) {
        if (beside(p)) return Seconds.KEEPS * 2;
        return p.level().dimension() == Level.NETHER || p.level().dimension() == Level.END ? Seconds.KEEPS / 2 : Seconds.KEEPS;
    }

    /** A clock in the hand or on the wall, a bell, or a daylight detector (the nearest thing there is to a sundial). */
    static boolean beside(ServerPlayer p) {
        if (p.getMainHandItem().is(Items.CLOCK) || p.getOffhandItem().is(Items.CLOCK)) return true;
        BlockPos at = p.blockPosition();
        for (BlockPos pos : BlockPos.betweenClosed(at.offset(-BESIDE, -2, -BESIDE), at.offset(BESIDE, 3, BESIDE))) {
            if (!p.level().hasChunkAt(pos)) continue;
            var state = p.level().getBlockState(pos);
            if (state.is(Blocks.BELL) || state.is(Blocks.DAYLIGHT_DETECTOR)) return true;
        }
        return !p.level().getEntitiesOfClass(ItemFrame.class, new AABB(at).inflate(BESIDE), f -> f.getItem().is(Items.CLOCK)).isEmpty();
    }

    /**
     * A press costs more than they have: each second on the dial makes up {@link Seconds#WORTH} of it, and only as many as it takes.
     * They go only if together they are enough.
     */
    public static void makeUp(ServerPlayer p, double cost) {
        double short_ = cost - PlayerEnergyService.getStamina(p);
        int need = (int) Math.ceil(short_ / Seconds.WORTH - 1e-6);
        if (need <= 0 || DIAL.surging(p) || DIAL.count(p) < need) return;
        DIAL.spend(p, need);
        PlayerEnergyService.restore(p, need * (double) Seconds.WORTH);
    }

    // ---- The Thirteenth Hour

    @Override protected void surgeStarted(ServerPlayer p, Pool pool) { marks(p).over = -1; ThirteenthHour.strike(p); }
    @Override protected void surged(ServerPlayer p, Pool pool, int over) { if (!ThirteenthHour.go(p, over)) endSurge(p); }
    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) { ThirteenthHour.over(p, spentTicks(p, held)); }
    @Override protected int spentTicks(ServerPlayer p, int held) { return ThirteenthHour.owes(held); }
    @Override protected int flags(ServerPlayer p) { return TimeMoves.flags(p); }

    /** Whoever had been stopped by their own Hour is on their feet again. */
    void woken(ServerPlayer p) { pool(p).spentUntil = -1000; sync(p, true); }

    @Override public void forget(ServerPlayer p) { marks.remove(p.getUUID()); super.forget(p); }
    @Override public void clear() { super.clear(); marks.clear(); }
}

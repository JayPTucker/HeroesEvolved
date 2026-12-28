package com.jayptucker.heroesevolved.radiation;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.PowerResources;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.SuperMeter;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import com.jayptucker.heroesevolved.newpower.Reserve;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;

/**
 * It won't stop building. In a fight the Core climbs two a second by itself, and one more for every half-heart they lose; outside one
 * it settles to a warm ten. Nothing puts it down but letting it out, so it's what the moves cost ({@link #pay}). At a hundred they start
 * to go ({@link RadiationService#beginDetonation}), and getting under half stops it. Over ninety, two keys together are <b>Red
 * Line</b>: it stays at the top, every vent is free, and then there are five seconds to get rid of it.
 *
 * <p>The Core itself is the saved number it always was ({@code PLAYER_RADIATION_STRESS}), so whoever hasn't got a pool yet (somebody a
 * test or a rescue only touches) still has one to read. The pool holds the fraction.
 */
public final class Core extends Reserve {
    public static final Core CORE = new Core();
    public static final int MOST = 100, HALF = 50, LINE = 90, WARM = 10, HOT_START = 40, HOT = 40, OVER = 80;
    /** A fight is a blow given or taken this lately. */
    public static final int FIGHT = 120;
    /** Red Line: how long it's free, the longest they can stay, and how long they've got to get under half after. */
    public static final int RED_TICKS = 160, RED_MOST = 300, WINDOW = 100, BREEDS = 1200;
    /** Flags for the art. */
    public static final int FIGHTING = 0, STEADY = 1, FALLING = 2, KNEES = 3, GOING = 4, GEIGER = 5;

    static final class Body {
        final Pool pool;
        long fought = -1000, steady = -1000, window = -1;
        int held;
        /** What was in them before the last of it went out, and when that was: a move is as hot as it left them. */
        double had; long out = -1000;
        boolean cold = true, free;
        Body(Pool pool) { this.pool = pool; }
    }
    private final Map<UUID, Body> bodies = new HashMap<>();

    private Core() { super(ModAbilities.RADIATION_ID); }

    @Override public boolean authorized(ServerPlayer p) { return super.authorized(p) || PowerResources.holds(p, PowerResources.Resource.CORE) && !EclipseService.arePowersSuppressed(p); }
    @Override public Pool pool(ServerPlayer p) { return body(p).pool; }
    Body body(ServerPlayer p) {
        Pool pool = super.pool(p);
        Body b = bodies.get(p.getUUID());
        if (b == null || b.pool != pool) { pool.amount = saved(p); bodies.put(p.getUUID(), b = new Body(pool)); }
        return b;
    }
    @Override public double capacity(ServerPlayer p) { return MOST; }

    // ---- How much there is
    private static int saved(ServerPlayer p) { return p.getData(ModDataAttachments.PLAYER_RADIATION_STRESS); }
    /** What's in them, 0 to 100, whoever they are. */
    public static double in(ServerPlayer p) { return CORE.authorized(p) ? CORE.pool(p).amount : saved(p); }
    static void set(ServerPlayer p, double amount) {
        amount = Math.clamp(amount, 0, MOST);
        if (CORE.authorized(p)) CORE.pool(p).amount = amount;
        save(p, amount);
    }
    private static void save(ServerPlayer p, double amount) {
        int whole = (int) Math.round(amount);
        if (saved(p) == whole) return;
        p.setData(ModDataAttachments.PLAYER_RADIATION_STRESS, whole);
    }
    /** What's in them, counting whatever they've let out this very tick. */
    static double before(ServerPlayer p) { return CORE.authorized(p) && CORE.body(p).out == now(p) ? Math.max(in(p), CORE.body(p).had) : in(p); }
    /** What a move lets out: nothing while it can't fall. Returns what really went. */
    static int pay(ServerPlayer p, double cost) {
        if (cost <= 0 || pinned(p)) return 0;
        double had = in(p), gone = Math.min(had, cost);
        if (CORE.authorized(p)) { Body b = CORE.body(p); if (b.out != now(p)) { b.out = now(p); b.had = had; } }
        set(p, had - gone);
        CORE.sync(p, false);
        return (int) Math.round(gone);
    }
    /** Whether it's standing still at the moment, whatever they do: Red Line, or Steady Hands. */
    static boolean pinned(ServerPlayer p) { return CORE.surging(p) || steady(p); }
    static boolean steady(ServerPlayer p) { return CORE.authorized(p) && now(p) < CORE.body(p).steady; }
    static void steady(ServerPlayer p, int ticks) { CORE.body(p).steady = now(p) + ticks; CORE.sync(p, true); }

    public static boolean fighting(ServerPlayer p) { return CORE.authorized(p) && now(p) - CORE.body(p).fought < FIGHT; }
    /** A blow of theirs, or one that found them. */
    static void fought(ServerPlayer p) {
        if (!CORE.authorized(p)) return;
        Body b = CORE.body(p);
        b.fought = now(p);
        if (b.cold && RadiationMoves.has(p, RadiationSkills.HOT_START) && in(p) < HOT_START) { set(p, HOT_START); CORE.sync(p, true); }
        b.cold = false;
    }
    /** The five seconds after Red Line, when it still has to go somewhere. */
    public static boolean falling(ServerPlayer p) { return CORE.authorized(p) && CORE.body(p).window >= 0; }
    public static boolean kneeling(ServerPlayer p) { return CORE.spent(p); }

    // ---- What it does each tick
    @Override protected double income(ServerPlayer p, Pool pool) {
        Body b = body(p);
        if (!pool.given) pool.glow = Math.min(1, pool.amount / LINE);
        if (steady(p) || RadiationService.voluntary(p) || PowerIntroService.radiationChargeRemaining(p) > 0) return 0;
        if (fighting(p)) return p.isInWaterRainOrBubble() || p.isInPowderSnow || p.level().getBlockState(p.blockPosition()).is(net.minecraft.world.level.block.Blocks.SNOW) ? .05 : .1;
        b.cold = true;
        // Nobody sits and waits for a meltdown to go away.
        if (RadiationService.isDetonating(p)) return 0;
        return pool.amount > WARM ? -Math.min(.05, pool.amount - WARM) : Math.min(.05, WARM - pool.amount);
    }

    @Override public void tick(MinecraftServer server) {
        super.tick(server);
        for (Pool pool : pools()) {
            ServerPlayer p = pool.player;
            Body b = bodies.get(p.getUUID());
            if (b == null || b.pool != pool || !p.isAlive()) continue;
            save(p, pool.amount);
            if (b.window >= 0 && !pool.surging) settle(p, b);
            else if (pool.amount >= MOST && !pool.surging && !spent(p)) RadiationService.full(p);
        }
    }
    /** After Red Line. Under half by the end of it, or it goes off in their hands. */
    private void settle(ServerPlayer p, Body b) {
        long left = b.window - now(p);
        if (b.pool.amount < HALF) { b.window = -1; RadiationMoves.say(p, "radiation.heroesevolved.red_line_out"); sync(p, true); return; }
        if (left > 0) { if (left % 20 == 0) RadiationMoves.say(p, "radiation.heroesevolved.red_line_left", left / 20); return; }
        b.window = -1;
        set(p, WARM);
        RadiationMoves.inTheirHands(p);
        int down = 40 + Math.max(0, b.held - RED_TICKS);
        b.pool.spentUntil = now(p) + down;
        RadiationMoves.pose(p, ArmPose.RAD_KNEES, down);
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, down, 5, false, false));
        RadiationMoves.say(p, "radiation.heroesevolved.red_line_over");
        sync(p, true);
    }

    // ---- Red Line
    @Override public boolean ready(ServerPlayer p) { return super.ready(p) && body(p).window < 0 && !RadiationService.isDetonating(p); }
    @Override protected int safeTicks(ServerPlayer p) { return RED_TICKS; }
    /** The price isn't this: it's the five seconds after ({@link #settle}). */
    @Override protected int spentTicks(ServerPlayer p, int held) { return 0; }
    /** Breeder Reactor: past the top is only the line, once a minute, and it's on the house. */
    static boolean breed(ServerPlayer p) {
        if (!RadiationMoves.has(p, RadiationSkills.BREEDER) || now(p) - CORE.pool(p).freeAt < BREEDS || CORE.spent(p)) return false;
        CORE.body(p).free = true;
        return CORE.surge(p, true);
    }
    @Override protected void surgeStarted(ServerPlayer p, Pool pool) {
        pool.amount = MOST;
        body(p).window = -1;
        RadiationMoves.redLine(p);
        RadiationMoves.say(p, "radiation.heroesevolved.red_line");
    }
    @Override protected void surged(ServerPlayer p, Pool pool, int over) {
        Body b = body(p);
        pool.amount = MOST;
        b.fought = Math.max(b.fought, now(p) - FIGHT + 20);
        if ((now(p) - pool.surgeAt) % 20 == 10) RadiationMoves.show(p, com.jayptucker.heroesevolved.styles.Piece.RAD_RING, p.position(), p.position().add(0, 1, 0), 2.6, p);
        if (b.free && over > 0) { endSurge(p); return; }
        if (over == 1) RadiationMoves.say(p, "radiation.heroesevolved.red_line_long");
        if (over >= RED_MOST - RED_TICKS) endSurge(p);
    }
    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) {
        Body b = body(p);
        b.held = held;
        if (!p.isAlive()) return;
        if (b.free) { b.free = false; set(p, HOT_START); RadiationMoves.say(p, "radiation.heroesevolved.red_line_out"); return; }
        b.window = now(p) + WINDOW;
        RadiationMoves.sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, 1.5F, 1.5F);
        RadiationMoves.say(p, "radiation.heroesevolved.red_line_left", WINDOW / 20);
    }
    /** Somebody else has taken it off them. */
    static void relieve(ServerPlayer p) {
        if (!CORE.authorized(p)) return;
        Body b = CORE.body(p);
        if (b.pool.surging) CORE.endSurge(p);
        b.window = -1;
    }

    /** Whether a blow of theirs counts as a fight: nobody runs hot on cattle. */
    static boolean counts(ServerPlayer p, LivingEntity t) { return SuperMeter.foe(p, t); }

    @Override protected int flags(ServerPlayer p) {
        return (fighting(p) ? 1 << FIGHTING : 0) | (steady(p) ? 1 << STEADY : 0) | (body(p).window >= 0 ? 1 << FALLING : 0) | (spent(p) ? 1 << KNEES : 0) | (RadiationService.isDetonating(p) ? 1 << GOING : 0) | (RadiationSkills.has(p, RadiationSkills.GEIGER) ? 1 << GEIGER : 0);
    }
    @Override public void forget(ServerPlayer p) { super.forget(p); bodies.remove(p.getUUID()); }
    @Override public void clear() { super.clear(); bodies.clear(); }
}

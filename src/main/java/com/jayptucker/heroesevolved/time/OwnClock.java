package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.jayptucker.heroesevolved.story.sylar.SylarVoice;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Whoever keeps their own time (the user, December 24, 2026): "stopping time and slowing it won't work well" on Sylar,
 * who "can enter the time slow as he did in Wayback". Any slowed or stopped time, whoever's power it is, has him for
 * {@link #CATCH} ticks; then he steps into it and moves at its owner's pace until it ends. Nothing catches him again for
 * {@link #LOOSE} ticks after, so one stop begun straight after another never adds up to a cage. Only a Super holds him for
 * as long as it asks ({@link #superHold}).
 *
 * <p>Every hold on a creature's time asks here, so the rule is in one place: the fields ({@code TimeStopService},
 * {@code TimeSlowService}, a speedster's Perception, a Redshift's held light) by {@link #loose}, and the holds with a
 * length of their own (Selective Stasis, a Stasis Seal, Moment's Edge) by {@link #hold}. The End's Dragon is not on the
 * list: time holds it as it does any creature, or it would give away who is inside it.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class OwnClock {
    /** How long a stop or a slow has him before he steps into it, and how long after it nothing catches him again. */
    public static final int CATCH = 20, LOOSE = 160;
    /** How long an Offense Super stops him where he stands, and how long before another can. */
    public static final int PIN = 40, PIN_AGAIN = 160;
    /** He remarks on it at most this often. */
    private static final int SAYS_EVERY = 400;

    /** From when each may be caught again; from when a Super may pin each again; and whom a Super has. */
    private static final Map<UUID, Long> FREE = new HashMap<>(), PINNABLE = new HashMap<>();
    private record Hold(LivingEntity body, long from, long until) {}
    private static final Map<UUID, Hold> SUPERS = new HashMap<>();
    /** By field (its own object, gone with it): until when it has each of them. */
    private static final Map<Object, Map<UUID, Long>> CAUGHT = new WeakHashMap<>();
    /** Who is stepping into whose field, and when: done on the server tick, never inside the question that found it. */
    private record Step(LivingEntity body, UUID owner, long at) {}
    private static final List<Step> STEPS = new ArrayList<>();
    private static long said = -1000;

    private OwnClock() {}

    /** Whether {@code e} keeps their own time: Sylar, in every one of his fights, and the copies he makes of himself. */
    public static boolean keeps(Entity e) { return e instanceof SylarEntity && !e.level().isClientSide; }

    /** Whether it answers them now: a dampener's field or round, or the Haitian's necklace, takes it like any other power. */
    private static boolean answers(Entity e) { return keeps(e) && !Dampening.dampened(e); }

    private static long now(Entity e) { return e.level().getGameTime(); }

    /**
     * How long a hold of {@code ticks} on {@code body} really lasts, asked once, as it begins. Anybody else: all of it.
     * Sylar: at most {@link #CATCH}, and nothing (0: refuse it, {@link #slips}) while he is still wary of the last one.
     * In the frozen city the stopped moment is his, and nothing of anyone's holds him.
     */
    public static int hold(LivingEntity body, int ticks) {
        if (!answers(body) || superHeld(body)) return ticks;
        if (((SylarEntity) body).frozenCity()) return 0;
        long now = now(body);
        if (now < FREE.getOrDefault(body.getUUID(), Long.MIN_VALUE)) return 0;
        int got = Math.min(ticks, CATCH);
        FREE.put(body.getUUID(), now + got + LOOSE);
        return got;
    }

    /**
     * The same for a Super (Space-Time's own: Ten Past Ten, The Thirteenth Hour): it has him for all of {@code ticks},
     * his whole fight with him, whatever caught him last. {@link #superLet} ends it early.
     */
    public static int superHold(LivingEntity body, int ticks) {
        if (keeps(body) && ticks > 0) {
            Hold hold = new Hold(body, now(body), now(body) + ticks);
            SUPERS.put(body.getUUID(), hold);
            draw(hold);
        }
        return ticks;
    }
    public static void superLet(Entity body) { SUPERS.remove(body.getUUID()); }
    /** Whether a Super has {@code e} stopped now. */
    public static boolean superHeld(Entity e) {
        if (SUPERS.isEmpty()) return false;
        Hold hold = SUPERS.get(e.getUUID());
        return hold != null && now(e) < hold.until;
    }
    /** The clock shut round him. Nobody's piece: one bound to him would stand still with his own time, before it is even drawn. */
    private static void draw(Hold hold) {
        LivingEntity body = hold.body;
        if (body.level() instanceof ServerLevel level) TimeGeometry.show(level, Piece.TIME_STASIS, body.position(), body.getEyePosition(), body.getBbHeight(), null);
    }
    /** Whether a Super has anyone: the cheap question {@link TemporalMobTime#anyoneHeld} asks. */
    public static boolean anySuper() { return !SUPERS.isEmpty(); }

    /**
     * An Offense Super of any power lands on {@code body} (combat/Ultimates): it stops Sylar where he stands for
     * {@link #PIN} ticks, though not again for {@link #PIN_AGAIN}, so six people with six Supers can't keep him there.
     * False for anybody else (and while he dies, or still remembers the last one).
     */
    public static boolean pin(LivingEntity body) {
        if (!(body instanceof SylarEntity s) || !keeps(s) || s.actor() || s.is(SylarEntity.DYING) || s.again()) return false;
        long now = now(s);
        if (now < PINNABLE.getOrDefault(s.getUUID(), Long.MIN_VALUE)) return false;
        PINNABLE.put(s.getUUID(), now + PIN + PIN_AGAIN);
        superHold(s, PIN);
        return true;
    }

    /**
     * Whether {@code e} moves freely in {@code field} (any object that is one field, from its start to its end), which
     * {@code owner} holds and which reaches them. The first time it is asked, it catches them; a second later they step in.
     */
    public static boolean loose(Entity e, Object field, UUID owner) {
        if (!answers(e) || !(e instanceof LivingEntity body)) return false;
        Map<UUID, Long> caught = CAUGHT.computeIfAbsent(field, k -> new HashMap<>());
        Long until = caught.get(e.getUUID());
        if (until == null) {
            until = now(e) + hold(body, CATCH);
            caught.put(e.getUUID(), until);
            STEPS.add(new Step(body, owner, until));
        }
        return now(e) >= until;
    }

    /** What a hold that never took looks like: the clock round them cracks before it has closed. */
    public static void slips(LivingEntity body) {
        if (!(body.level() instanceof ServerLevel level)) return;
        TimeGeometry.show(level, Piece.TIME_RELEASE, body.position(), body.getEyePosition(), 1, body);
        level.playSound(null, body.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 1, .7F);
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) { tick(event.getServer()); }

    static void tick(MinecraftServer server) {
        if (!SUPERS.isEmpty()) {
            SUPERS.values().removeIf(hold -> now(hold.body) >= hold.until || hold.body.isRemoved());
            // Drawn again before it fades (TIME_STASIS lasts 12 ticks), but not for a moment that is nearly over.
            for (Hold hold : SUPERS.values()) if ((now(hold.body) - hold.from) % 10 == 0 && hold.until - now(hold.body) > 4) draw(hold);
        }
        if (STEPS.isEmpty()) return;
        for (Step step : List.copyOf(STEPS)) {
            if (step.body.isRemoved() || !step.body.isAlive()) { STEPS.remove(step); continue; }
            if (now(step.body) < step.at) continue;
            STEPS.remove(step);
            // The blows its owner landed on him in that second land now, as they would when it ended.
            TimeStopService.release(server, step.owner, step.body);
            if (step.body instanceof SylarEntity s && s.isAlive()) stepsIn(s, TimeFlow.ownerOf(server, step.owner));
        }
    }

    /** He steps into it: the clock that closed round him cracks, its hands run on, and he looks for whoever did it. */
    private static void stepsIn(SylarEntity s, ServerPlayer owner) {
        slips(s);
        MobTimeSync.refresh(s);
        if (owner == null || !TimeFlow.holds(owner) || s.copy() || s.decoy() || s.again()) return;
        long now = now(s);
        s.unbound().after(owner, 100);
        if (Math.abs(now - said) < SAYS_EVERY) return;
        said = now;
        boolean stopped = TimeStopService.hasActiveField(owner);
        for (ServerPlayer p : s.unbound().audience()) {
            SylarVoice.say(p, "story.heroesevolved.sylar.say." + (stopped ? "clock.stopped" : "clock.slowed"));
            if (p == owner) SylarVoice.warn(p, "story.heroesevolved.sylar.warn.clock");
        }
    }

    /**
     * Those a friend's stopped time holds can't step out of a mark, and he can walk up to them in it: he lets them be, and
     * goes for whoever still moves ({@code Unbound.prefers}). Slowed time leaves them their feet, and him his blows.
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void spares(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer p && event.getSource().getEntity() instanceof SylarEntity && helpless(p)) event.setCanceled(true);
    }
    /** Whether somebody's stopped time holds {@code p}. */
    public static boolean helpless(ServerPlayer p) { return TimeStopService.anyField() && TimeStopService.isStopped(p); }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { clear(); }

    /** Forgets everyone (the server stops, a test resets). */
    public static void clear() { FREE.clear(); SUPERS.clear(); PINNABLE.clear(); CAUGHT.clear(); STEPS.clear(); said = -1000; }

    /** The admin console's line about {@code s}: what has him now, or how long until a stop can catch him again. */
    public static String status(SylarEntity s) {
        if (superHeld(s)) return "a Super has him stopped";
        if (Dampening.dampened(s)) return "dampened: time holds him like anyone";
        long left = FREE.getOrDefault(s.getUUID(), 0L) - now(s);
        return left > 0 ? "stopped time can't catch him for " + (left + 19) / 20 + " s" : "stopped time would catch him for " + CATCH / 20 + " s";
    }
}

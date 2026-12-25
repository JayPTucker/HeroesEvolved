package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.electro.Circuit;
import com.jayptucker.heroesevolved.network.BeatPayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.SpaceTimeService;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.NoteBlockEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The beat every body keeps, and the rule the whole power is made of. A viber who touches a foe finds its beat: from then on
 * a ring closes on it once every {@link #period}, and a blow thrown as the ring lands <b>counts</b>. {@link #NEEDED} of them
 * and it opens: for {@link #OPEN} ticks it takes half as much again, its own blows come late ({@link Late}), and the next
 * move sends it through a door ({@link #through}). A blow out of time still lands and still hurts; it only doesn't count.
 *
 * <p>One {@link Beat} for a body, whoever is hitting it. Two bodies shaken within {@link #STEP} blocks of each other fall into
 * step: they share one {@link Tempo}, drawn together over {@link #DRAWN} ticks, and one blow in time counts on both. Every
 * move, strike and skill asks {@link #strike}; nothing else in the power keeps time.
 *
 * <p>Judged by what the striker <em>saw</em>: their client draws the ring from the tempo it was sent and says which tick it was
 * showing when the key went down ({@link #saw}). That is believed within {@link #TRUST} ticks of the server's own clock.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Beats {
    /** Ticks either side of the ring landing that a blow still counts. */
    public static final double WINDOW = 5;
    /** Blows in time that open a foe, and a boss; how long each stays open. */
    public static final int NEEDED = 3, BOSS_NEEDED = 6, OPEN = 80, BOSS_OPEN = 40;
    /** A beat nobody has touched for this long is lost again; how long falling into step takes; how far off a client's word may be. */
    static final int KEPT = 240, DRAWN = 20, TRUST = 6, SHAKEN_OFF = 60;
    /** What a client is told is the wait to the next ring of a body held in stopped time. */
    private static final float STOPPED = 1_000_000;
    /** How near two shaken bodies fall into step, and how near where a beat carries (caves, halls, under water). */
    public static final double STEP = 4, FAR_STEP = 8;

    /** A beat that one body keeps, or several in step: the tick a ring lands on, and how many ticks to the next. */
    static final class Tempo {
        double base, period;
        Tempo(double base, double period) { this.base = base; this.period = period; }
    }

    static final class Beat {
        final LivingEntity body;
        /** Whoever touched it last: their doors take it, and their friends may see it. */
        ServerPlayer owner;
        Tempo tempo;
        /** How far off the shared tempo it still is, and since when it is being drawn in. */
        double shift;
        long joined;
        int count;
        double counted = -1000;
        long openUntil = -1, until;
        /** The first blow in time counts twice (brushed past, {@link Listening}). */
        boolean primed;
        /** A boss's beat changes as the fight does. */
        private int act;
        private boolean dirty = true;
        private long sent = -1000;
        /** Its body is held in stopped time, so its ring rests closed ({@link #stopped}). */
        private boolean still;
        Beat(LivingEntity body, ServerPlayer owner) { this.body = body; this.owner = owner; }

        /** Ticks from the nearest landing, negative before it. */
        double off(double t) {
            double x = (t - tempo.base - shift * Math.max(0, 1 - (t - joined) / DRAWN)) / tempo.period;
            return (x - Math.rint(x)) * tempo.period;
        }
        boolean open(long now) { return now < openUntil; }
        int need() { return boss(body) ? BOSS_NEEDED : NEEDED; }
    }

    /** When a blow was thrown, by the ring its thrower was looking at. {@code sure}: it is in time whatever the ring says. */
    public record Moment(double at, boolean sure, double wider) {
        public Moment certain() { return new Moment(at, true, wider); }
    }
    /** What a blow did. */
    public record Blow(boolean landed, boolean inTime, boolean opened, boolean through) { static final Blow NONE = new Blow(false, false, false, false); }

    private record Seen(double at, long heard, double wider) {}

    private static final Map<UUID, Beat> BEATS = new HashMap<>();
    private static final Map<UUID, Seen> SEEN = new HashMap<>();
    /** Whoever has just shaken a beat off can't be given another at once. */
    private static final Map<UUID, Long> SHOOK = new HashMap<>();

    private Beats() {}

    private static long now(LivingEntity t) { return t.level().getGameTime(); }
    static boolean boss(LivingEntity t) { return Casts.boss(t); }
    static Beat of(LivingEntity t) { Beat b = BEATS.get(t.getUUID()); return b != null && b.body == t ? b : null; }

    // ---- Asking

    public static boolean has(LivingEntity t) { return of(t) != null; }
    public static int count(LivingEntity t) { Beat b = of(t); return b == null ? 0 : b.count; }
    public static boolean open(LivingEntity t) { Beat b = of(t); return b != null && b.open(now(t)); }
    /** Whoever this body's beat was found by, if they are still there. */
    static ServerPlayer owner(LivingEntity t) { Beat b = of(t); return b == null ? null : b.owner; }
    static boolean together(LivingEntity a, LivingEntity b) { Beat x = of(a), y = of(b); return x != null && y != null && x.tempo == y.tempo; }
    /** Ticks from the nearest landing of its ring, negative before it; NaN with no beat. For tests, previews and the moves that wait for it. */
    public static double off(LivingEntity t) { Beat b = of(t); return b == null ? Double.NaN : b.off(now(t)); }
    /** Every body whose beat this viber has. */
    static List<LivingEntity> known(ServerPlayer p) {
        List<LivingEntity> out = new ArrayList<>();
        for (Beat b : BEATS.values()) if (b.owner == p && b.body.level() == p.level()) out.add(b.body);
        return out;
    }

    /** How long a body of this size takes: a second for something your own, quicker for small things, slower for big ones and under water. */
    public static double period(LivingEntity t) {
        double size = Math.cbrt(Math.max(.05, t.getBbHeight() * t.getBbWidth() * t.getBbWidth()) / (1.8 * .6 * .6));
        return Math.clamp(20 * Math.sqrt(size), 13, 36) * (t.isInWater() ? 1.5 : 1);
    }

    /** How long either side of the landing still counts, for this blow on this body here. */
    static double window(ServerPlayer p, Beat b, double wider) {
        double w = WINDOW + wider;
        if (VibeMoves.has(p, "perfect_pitch")) w *= 1.5;
        if (Tunes.playing(b.body.level(), b.body.position())) w *= 1.5;
        BlockState under = b.body.level().getBlockState(b.body.getOnPos());
        if (muffles(under)) w *= .8;
        if (b.body.level().isThundering() && b.body.level().canSeeSky(b.body.blockPosition())) w *= .8;
        return Math.min(w, b.tempo.period * .4);
    }
    static boolean muffles(BlockState s) { return s.is(BlockTags.WOOL) || s.is(BlockTags.WOOL_CARPETS) || s.is(BlockTags.SNOW) || s.is(net.minecraft.world.level.block.Blocks.MOSS_BLOCK) || s.is(net.minecraft.world.level.block.Blocks.MOSS_CARPET); }
    /** Glass, ice and amethyst go on shaking for you: a body standing on them is easier to keep. */
    static boolean rings(BlockState s) { return s.is(BlockTags.ICE) || s.is(net.neoforged.neoforge.common.Tags.Blocks.GLASS_BLOCKS) || s.is(net.minecraft.world.level.block.Blocks.AMETHYST_BLOCK) || s.is(net.minecraft.world.level.block.Blocks.BUDDING_AMETHYST); }

    // ---- Judging

    /** Their client's word for which tick it was showing when they struck. */
    public static void saw(ServerPlayer p, double shown, boolean wide) { SEEN.put(p.getUUID(), new Seen(shown, now(p), wide ? 2.5 : 0)); }

    /** The moment of a blow thrown now. */
    public static Moment moment(ServerPlayer p) {
        long now = now(p);
        Seen seen = SEEN.get(p.getUUID());
        if (seen == null || now - seen.heard > 1) return new Moment(now, false, 0);
        return new Moment(Math.clamp(seen.at, now - TRUST, now + 1), false, seen.wider);
    }
    public static Moment sure(ServerPlayer p) { return new Moment(now(p), true, 0); }

    public static boolean inTime(ServerPlayer p, LivingEntity t, Moment m) {
        if (m.sure || Bands.BANDS.surging(p)) return true;
        Beat b = of(t);
        // The first touch finds the beat: it starts from there.
        if (b == null) return !shook(t);
        return hums(p, t) || stopped(t) || Math.abs(b.off(m.at)) <= window(p, b, m.wider);
    }
    /** Missed Beat: somebody with Space-Time has taken this body's second, so its ring has stopped too, closed, and can't be missed. */
    private static boolean stopped(LivingEntity t) { return SpaceTimeService.holder(t) != null; }
    /** Mains Hum: whoever is on the line of a friend with Electrokinesis (or of the viber's own) keeps one steady beat, and can't be missed. */
    private static boolean hums(ServerPlayer p, LivingEntity t) {
        for (ServerPlayer line : Circuit.holding(t)) if (line == p || Allies.allied(p, line)) return true;
        return false;
    }
    private static boolean shook(LivingEntity t) { Long until = SHOOK.get(t.getUUID()); return until != null && now(t) < until; }

    // ---- Finding it

    /** They have its beat from here on: the first ring lands in one period. Nothing is counted. */
    static Beat feel(ServerPlayer p, LivingEntity t) {
        if (t == p || !t.isAlive() || Bands.BANDS.spent(p) || !StyleHits.hostile(p, t) || shook(t)) return null;
        Beat b = of(t);
        long now = now(t);
        if (b == null) {
            b = new Beat(t, p);
            b.tempo = new Tempo(now, period(t));
            b.act = act(t);
            if (Bands.BANDS.surging(p)) join(b, Bands.BANDS.tempo(p));
            else { Tempo house = Tunes.tempo(t.level(), t.position()); if (house != null) join(b, house); }
            BEATS.put(t.getUUID(), b);
            VibeMoves.show(p, Piece.VIBE_FOUND, Casts.centre(t), Casts.centre(t).add(0, 1, 0), t.getBbHeight(), t);
        }
        if (b.owner != p) { b.owner = p; b.dirty = true; }
        b.until = now + (rings(t.level().getBlockState(t.getOnPos())) ? KEPT * 2L : KEPT);
        return b;
    }

    /** Sets a body to keep the same time as others. */
    static void join(Beat b, Tempo to) {
        if (b.tempo == to) return;
        long now = now(b.body);
        double was = b.off(now);
        b.tempo = to; b.shift = 0;
        double x = b.off(now) - was;
        b.shift = x - Math.rint(x / to.period) * to.period;
        b.joined = now; b.dirty = true;
    }
    /** Everything in {@code bodies} falls into one beat, from now: its first ring lands in one period of the slowest. */
    static void share(ServerPlayer p, List<LivingEntity> bodies) {
        Tempo one = new Tempo(now(p), bodies.stream().filter(t -> !boss(t)).mapToDouble(Beats::period).max().orElse(20));
        for (LivingEntity t : bodies) { if (boss(t)) { feel(p, t); continue; } Beat b = feel(p, t); if (b != null) join(b, one); }
    }

    // ---- Striking

    /**
     * A blow of the viber's own: hurts, and if it was in time counts. {@code move}: a core move or a skill, which takes an open
     * foe through a door; a strike of the fists only hurts it more.
     */
    public static Blow strike(ServerPlayer p, LivingEntity t, double damage, Moment m, boolean move) {
        if (!StyleHits.hostile(p, t) || !t.isAlive()) return Blow.NONE;
        boolean open = open(t), in = !Bands.BANDS.spent(p) && inTime(p, t, m);
        double worth = damage * (in ? 1.25 + .05 * Bands.BANDS.worn(p) : 1);
        if (worth > 0) StyleHits.hurt(p, t, (float) worth);
        if (Bands.BANDS.spent(p)) return new Blow(true, false, false, false);
        if (in) VibeBeast.strikesToo(p, t);
        if (!t.isAlive()) { if (in) Bands.BANDS.matched(p); return new Blow(true, in, false, false); }
        if (open) {
            if (move && !boss(t) && through(p, t)) return new Blow(true, in, false, true);
            if (in) Bands.BANDS.matched(p);
            return new Blow(true, in, false, false);
        }
        if (!in) { feel(p, t); return new Blow(true, false, false, false); }
        return new Blow(true, true, count(p, t, m), false);
    }

    /** One more in time, on it and on everyone in step beside it. True if that opened it. */
    static boolean count(ServerPlayer p, LivingEntity t, Moment m) {
        Beat b = feel(p, t);
        if (b == null) return false;
        // One ring, one count: hammering at it as it lands is still one blow in time.
        if (Math.abs(m.at - b.counted) < b.tempo.period * .55 && b.count > 0) return false;
        Bands.BANDS.matched(p);
        boolean opened = one(p, b, m);
        for (LivingEntity other : beside(b)) { Beat o = of(other); o.owner = p; o.until = Math.max(o.until, b.until); one(p, o, m); }
        return opened;
    }
    private static boolean one(ServerPlayer p, Beat b, Moment m) {
        if (b.open(now(b.body))) return false;
        b.counted = m.at;
        b.count += b.primed ? 2 : 1; b.primed = false; b.dirty = true;
        Vec3 c = Casts.centre(b.body);
        if (b.count >= b.need()) { opened(p, b); return true; }
        VibeMoves.show(p, Piece.VIBE_SHAKE, c, c.add(b.body.position().subtract(p.position()).multiply(1, 0, 1)), b.count, b.body);
        VibeMoves.sound(p, c, SoundEvents.AMETHYST_BLOCK_RESONATE, .9F, .8F + .25F * b.count);
        if (b.count >= b.need() - 1 && !boss(b.body)) stagger(b.body);
        return false;
    }
    private static void stagger(LivingEntity t) {
        StyleOps.effect(t, MobEffects.MOVEMENT_SLOWDOWN, 24, 2);
        if (t instanceof Mob mob) mob.getNavigation().stop();
    }

    /** It is out of step with the world. */
    private static void opened(ServerPlayer p, Beat b) {
        LivingEntity t = b.body;
        b.count = b.need(); b.openUntil = now(t) + (boss(t) ? BOSS_OPEN : OPEN); b.until = b.openUntil + KEPT; b.dirty = true;
        if (!boss(t)) stagger(t);
        Vec3 c = Casts.centre(t);
        VibeMoves.show(p, Piece.VIBE_OPENED, c, c.add(0, 1, 0), t.getBbHeight(), t);
        VibeMoves.sound(p, c, ModSounds.VIBE_BREACH.get(), .9F, 1.5F);
        VibeMoves.sound(p, c, SoundEvents.AMETHYST_CLUSTER_BREAK, 1, .7F);
        // All in Time: whoever was keeping that beat goes with it.
        if (VibeMoves.has(p, "all_in_time")) for (Beat o : List.copyOf(BEATS.values()))
            if (o != b && o.tempo == b.tempo && !o.open(now(o.body)) && o.body.isAlive() && !boss(o.body) && o.body.distanceToSqr(t) < 24 * 24) { o.owner = p; opened(p, o); }
    }
    /** Opens it here and now, whatever its count (Prism Lock's last ring). A boss is never opened so. */
    static void force(ServerPlayer p, LivingEntity t) { Beat b = feel(p, t); if (b != null && !b.open(now(t)) && !boss(t)) opened(p, b); }

    /**
     * An open foe goes through a door: out at the viber's marker, or where they look, or, looked straight at, out of the air
     * above where it stood. False when there is nowhere for it to come out, and it stays open.
     */
    static boolean through(ServerPlayer p, LivingEntity t) {
        Vec3 out = Doors.away(p, t);
        if (out == null || WrongDoor.immovable(t)) return false;
        closed(t);
        Doors.send(p, t, out);
        return true;
    }
    /** It is back in step. */
    static void closed(LivingEntity t) { Beat b = of(t); if (b != null) { b.openUntil = -1; b.count = 0; b.counted = -1000; b.dirty = true; } }

    /** The others keeping its beat close enough that a blow on it counts on them. */
    static List<LivingEntity> beside(Beat b) {
        List<LivingEntity> out = new ArrayList<>();
        double near = carries(b.body) ? FAR_STEP : STEP;
        for (Beat o : BEATS.values()) if (o != b && o.tempo == b.tempo && o.body.isAlive() && o.body.level() == b.body.level() && o.body.distanceTo(b.body) <= near + (b.body.getBbWidth() + o.body.getBbWidth()) * .5) out.add(o.body);
        return out;
    }
    /** Whether a beat carries here: under a roof with room below it, or under water. */
    static boolean carries(LivingEntity t) {
        if (t.isInWater()) return true;
        BlockPos at = t.blockPosition();
        if (t.level().canSeeSky(at)) return false;
        for (int y = 2; y < 5; y++) if (!t.level().getBlockState(at.above(y)).isAir()) return false;
        return true;
    }

    /** Everything that has a beat near a bell or a note block takes its time from that. */
    static void keepTime(ServerLevel level, Vec3 at, double radius) {
        Tempo struck = null;
        for (Beat b : BEATS.values()) if (b.body.level() == level && !boss(b.body) && b.body.position().distanceToSqr(at) < radius * radius) {
            if (struck == null) struck = new Tempo(level.getGameTime(), 20);
            join(b, struck);
        }
    }
    @SubscribeEvent public static void note(NoteBlockEvent.Play event) {
        if (!BEATS.isEmpty() && event.getLevel() instanceof ServerLevel level) keepTime(level, Vec3.atCenterOf(event.getPos()), 16);
    }

    // ---- Being hit by it

    /** A dodge at the very moment the ring lands shakes the beat off. */
    public static void dodged(ServerPlayer victim) {
        Beat b = of(victim);
        if (b == null || Math.abs(b.off(moment(victim).at)) > 4) return;
        drop(b);
        SHOOK.put(victim.getUUID(), now(victim) + SHAKEN_OFF);
        victim.displayClientMessage(net.minecraft.network.chat.Component.translatable("vibe.heroesevolved.shook_off"), true);
        victim.playNotifySound(SoundEvents.AMETHYST_BLOCK_BREAK, net.minecraft.sounds.SoundSource.PLAYERS, .8F, 1.4F);
    }

    /** Whoever is open takes half as much again, from anybody. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void hurt(LivingIncomingDamageEvent event) {
        if (event.getAmount() <= 0) return;
        if (event.getSource().getEntity() instanceof ServerPlayer near) Bands.friendStruck(near, event.getEntity().position());
        if (BEATS.isEmpty() || event.getSource().getEntity() == null) return;
        LivingEntity t = event.getEntity();
        if (open(t)) event.setAmount(event.getAmount() * 1.5F);
        // Say When: a friend who sees the ring and strikes on it counts for the viber.
        Beat b = of(t);
        if (b != null && event.getSource().getEntity() instanceof ServerPlayer friend && friend != b.owner && event.getSource().getDirectEntity() == friend
                && !b.open(now(t)) && Allies.allied(b.owner, friend) && VibeMoves.has(b.owner, "say_when")) {
            Moment m = moment(friend);
            if (stopped(t) || Math.abs(b.off(m.at)) <= window(b.owner, b, m.wider)) count(b.owner, t, m);
        }
    }

    // ---- The world ticking

    /** A boss's beat changes with every quarter of its health. */
    private static int act(LivingEntity t) { return boss(t) ? (int) Math.ceil(t.getHealth() / Math.max(1, t.getMaxHealth()) * 4) : 0; }

    static void tick(MinecraftServer server) {
        SHOOK.values().removeIf(until -> server.overworld().getGameTime() >= until);
        if (BEATS.isEmpty()) return;
        for (Beat b : List.copyOf(BEATS.values())) {
            if (b.body.level().getServer() != server) continue;
            long now = now(b.body);
            if (!b.body.isAlive() || b.body.isRemoved() || now >= b.until || !b.owner.isAlive() || b.owner.isRemoved() || b.owner.level() != b.body.level()) { drop(b); continue; }
            if (b.openUntil >= 0 && now >= b.openUntil) closed(b.body);
            if (stopped(b.body) != b.still) {
                b.still = !b.still; b.dirty = true;
                // It goes on from where it stopped: closed, with a whole wait to the next.
                if (!b.still) { b.tempo = new Tempo(now, b.tempo.period); b.shift = 0; }
            }
            int act = act(b.body);
            if (act != b.act) { b.act = act; join(b, new Tempo(now, period(b.body) * (act % 2 == 0 ? .8 : 1.15))); }
        }
        if (server.overworld().getGameTime() % 5 == 0) step();
        for (Beat b : BEATS.values()) if (b.dirty || now(b.body) - b.sent >= 40) send(b, false);
    }

    /** Two clocks on one wall: shaken bodies near each other keep one beat, and one left on its own goes its own way at that pace. */
    private static void step() {
        List<Beat> all = new ArrayList<>(BEATS.values());
        for (int i = 0; i < all.size(); i++) {
            Beat a = all.get(i);
            if (boss(a.body)) continue;
            double near = carries(a.body) ? FAR_STEP : STEP;
            for (int j = i + 1; j < all.size(); j++) {
                Beat b = all.get(j);
                if (boss(b.body) || a.tempo == b.tempo || a.body.level() != b.body.level() || a.body.distanceTo(b.body) > near) continue;
                Beat keeps = a.count >= b.count ? a : b, falls = keeps == a ? b : a;
                Tempo left = falls.tempo;
                for (Beat o : all) if (o.tempo == left && o.body.distanceTo(falls.body) <= near) join(o, keeps.tempo);
            }
        }
        for (Beat b : all) {
            if (Tunes.keeps(b.tempo) || Bands.BANDS.keeps(b.tempo)) continue;
            boolean shared = false, close = false;
            for (Beat o : all) if (o != b && o.tempo == b.tempo) { shared = true; close |= o.body.level() == b.body.level() && o.body.distanceTo(b.body) < 12; }
            if (shared && !close) { b.tempo = new Tempo(b.tempo.base, b.tempo.period); b.dirty = true; }
        }
    }

    private static void drop(Beat b) { BEATS.remove(b.body.getUUID(), b); send(b, true); }

    /** Those who may see its ring: whoever's hands are on it, itself, others with the power, and (Say When) the viber's friends. */
    private static void send(Beat b, boolean over) {
        long now = now(b.body);
        b.dirty = false; b.sent = now;
        if (!(b.body.level() instanceof ServerLevel level)) return;
        // Stopped, it has just landed and the next is years off: the ring every client draws from that rests closed.
        BeatPayload payload = new BeatPayload(b.body.getId(), b.still ? now : b.tempo.base, b.still ? STOPPED : (float) b.tempo.period, b.still ? 0 : (float) b.shift, b.joined,
                b.count, b.need(), over ? -1 : (int) Math.max(0, b.openUntil - now), over ? 0 : (int) Math.max(1, b.until - now), b.owner.getId(), b.still ? STOPPED / 1000 : (float) window(b.owner, b, 0));
        List<ServerPlayer> to = new ArrayList<>(level.players());
        if (!to.contains(b.owner)) to.add(b.owner);
        boolean friends = VibeMoves.has(b.owner, "say_when");
        for (ServerPlayer viewer : to) {
            if (viewer.level() != level || viewer.distanceToSqr(b.body) > 80 * 80) continue;
            if (viewer != b.owner && viewer != b.body && !VibeMoves.wields(viewer) && !(friends && Allies.allied(b.owner, viewer))) continue;
            try { PacketDistributor.sendToPlayer(viewer, payload); } catch (RuntimeException ignored) { /* A game-test fake player has no connection. */ }
        }
    }

    static void forget(ServerPlayer p) {
        SEEN.remove(p.getUUID()); SHOOK.remove(p.getUUID());
        for (Beat b : List.copyOf(BEATS.values())) if (b.owner == p || b.body == p) drop(b);
    }
    /** How many are felt now, how many of those are open, and all of them forgotten, for the console. */
    static int felt() { return BEATS.size(); }
    static int opened() { return (int) BEATS.values().stream().filter(b -> b.open(now(b.body))).count(); }
    static void dropAll() { for (Beat b : List.copyOf(BEATS.values())) drop(b); }
    static void clear() { BEATS.clear(); SEEN.clear(); SHOOK.clear(); }
}

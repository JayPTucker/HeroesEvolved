package com.jayptucker.heroesevolved.telepathy;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.network.MindsPayload;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.SpellcasterIllager;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Who has read whom. You've read it, or you haven't: there's no counting any more. A look lasts thirty seconds; going deeper is worth
 * more than that (their power, who hurt them, what's in their pockets) and lasts as long again.
 *
 * <p>This is also who's told what's in which head: the telepath, the friends linked to them (Common Knowledge), and, for a mind that
 * somebody on their side has emptied or put something in, everybody on that side who's near, so nobody wakes it by mistake.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Reads {
    /** A look; how much of one it takes to be deep, and to be all the way; what's most at once. */
    public static final int LASTS = 600, DEEP_AFTER = 40, ALL_AFTER = 80, MOST = 32;
    public static final int NOT = 0, READ = 1, DEEP = 2, ALL_THE_WAY = 3;
    /** How early a blow shows, and how near a friend has to be to see what's been done to somebody. */
    public static final int EARLY = 10;
    public static final double NEAR = 48;

    private static final class Read {
        final LivingEntity body; long until; int depth;
        Read(LivingEntity body) { this.body = body; }
    }
    private static final class Reader {
        final ServerPlayer p; final Map<UUID, Read> minds = new LinkedHashMap<>();
        /** Until when every blow shows before it comes. */
        long knows = -1000;
        Reader(ServerPlayer p) { this.p = p; }
    }
    private static final Map<UUID, Reader> ALL = new HashMap<>();
    /** When each of them last threw something. */
    private static final Map<UUID, Long> THREW = new HashMap<>();
    /** What each player was last told, so nothing is sent twice. */
    private static final Map<UUID, List<MindsPayload.One>> TOLD = new HashMap<>();
    private Reads() {}

    private static Reader reader(ServerPlayer p) {
        Reader r = ALL.get(p.getUUID());
        if (r == null || r.p != p) ALL.put(p.getUUID(), r = new Reader(p));
        return r;
    }
    /** {@code t}, read to {@code depth} for the next thirty seconds (or longer, if it was). False if there's no reading it. */
    public static boolean read(ServerPlayer p, LivingEntity t, int depth) {
        if (t == null || t == p || !TelepathySkills.mind(t) || t.level() != p.level()) return false;
        Reader r = reader(p);
        Read was = r.minds.remove(t.getUUID());
        if (was == null || was.body != t) was = new Read(t);
        was.until = Math.max(was.until, Minds.now(p) + LASTS); was.depth = Math.max(was.depth, depth);
        r.minds.put(t.getUUID(), was);
        while (r.minds.size() > MOST) r.minds.remove(r.minds.keySet().iterator().next());
        return true;
    }
    public static int depth(ServerPlayer p, LivingEntity t) {
        Reader r = ALL.get(p.getUUID());
        Read read = r == null || r.p != p || t == null ? null : r.minds.get(t.getUUID());
        return read == null || read.body != t || Minds.now(p) > read.until ? NOT : read.depth;
    }
    public static boolean has(ServerPlayer p, LivingEntity t) { return depth(p, t) > NOT; }
    /** Every mind read at least this deep, oldest first. */
    public static List<LivingEntity> of(ServerPlayer p, int depth) {
        Reader r = ALL.get(p.getUUID());
        if (r == null || r.p != p) return List.of();
        long now = Minds.now(p);
        return r.minds.values().stream().filter(x -> now <= x.until && x.depth >= depth && x.body.isAlive() && !x.body.isRemoved() && x.body.level() == p.level()).map(x -> x.body).toList();
    }
    /** For this long, every blow anybody near is about to throw shows before it comes. */
    static void knows(ServerPlayer p, int ticks) { reader(p).knows = Minds.now(p) + ticks; }
    public static boolean knowing(ServerPlayer p) { Reader r = ALL.get(p.getUUID()); return r != null && r.p == p && Minds.now(p) < r.knows; }

    /** Whether it's half a second off throwing something. */
    static boolean soon(LivingEntity t) {
        if (!(t instanceof Mob m)) return t.swinging && t.swingTime == 0;
        LivingEntity foe = Minds.after(m);
        if (foe == null || !foe.isAlive() || Minds.blank(m)) return false;
        if (m instanceof Creeper c) return c.getSwellDir() > 0;
        if (m.isUsingItem() || m instanceof SpellcasterIllager caster && caster.isCastingSpell()) return true;
        if (Minds.now(m) - THREW.getOrDefault(m.getUUID(), -1000L) < EARLY) return false;
        double reach = m.getBbWidth() * .5 + foe.getBbWidth() * .5 + 1.1, far = Math.sqrt(m.distanceToSqr(foe));
        Vec3 v = m.getDeltaMovement();
        return far <= reach + Math.min(2.2, Math.max(.4, v.horizontalDistance() * EARLY)) && Math.abs(m.getY() - foe.getY()) < 2.5 && m.hasLineOfSight(foe);
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void threw(LivingIncomingDamageEvent event) {
        if (!ALL.isEmpty() && event.getSource().getDirectEntity() instanceof Mob m && !m.level().isClientSide) THREW.put(m.getUUID(), Minds.now(m));
    }

    public static void tick(MinecraftServer server) {
        long time = server.overworld().getGameTime();
        for (Reader r : List.copyOf(ALL.values())) {
            long now = Minds.now(r.p);
            r.minds.values().removeIf(x -> now > x.until || !x.body.isAlive() || x.body.isRemoved() || x.body.level() != r.p.level());
            if (r.minds.isEmpty() && now >= r.knows) ALL.remove(r.p.getUUID(), r);
        }
        if (time % 1200 == 0) THREW.values().removeIf(at -> time - at > 200);
        if (time % 3 != 0) return;
        if (ALL.isEmpty() && Minds.all().isEmpty() && TOLD.isEmpty()) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) tell(p, time);
        TOLD.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
    }
    private static void tell(ServerPlayer p, long time) {
        List<MindsPayload.One> now = seen(p), was = TOLD.get(p.getUUID());
        if (now.isEmpty() && was == null) return;
        // How long is left runs down by itself: it's only worth saying again when something else is new, or twice a second.
        if (was != null && time % 12 != 0 && same(now, was)) return;
        MindsPayload.send(p, now);
        if (now.isEmpty()) TOLD.remove(p.getUUID()); else TOLD.put(p.getUUID(), now);
    }
    private static boolean same(List<MindsPayload.One> a, List<MindsPayload.One> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) { var x = a.get(i); var y = b.get(i); if (x.id() != y.id() || x.kind() != y.kind() || x.about() != y.about() || x.flags() != y.flags()) return false; }
        return true;
    }
    /** What {@code p} can see over people's heads. */
    static List<MindsPayload.One> seen(ServerPlayer p) {
        Map<Integer, MindsPayload.One> out = new LinkedHashMap<>();
        Reader mine = ALL.get(p.getUUID());
        if (mine != null && mine.p == p) add(out, mine, p, 0);
        for (Reader r : ALL.values()) if (r.p != p && TelepathySkills.has(r.p, TelepathySkills.COMMON_KNOWLEDGE) && TelepathySkills.linkedWith(r.p, p)) add(out, r, p, MindsPayload.SHARED);
        for (Minds.Mind m : Minds.all()) {
            long now = Minds.now(m.body);
            ServerPlayer by = m.blank(now) ? m.emptied : m.thinks(now) ? m.by : null;
            if (by == null || out.containsKey(m.body.getId()) || m.body.level() != p.level() || m.body.distanceToSqr(p) > NEAR * NEAR || by != p && !Allies.allied(by, p)) continue;
            out.put(m.body.getId(), one(m.body, READ, false, by == p ? 0 : MindsPayload.SHARED));
        }
        return out.values().stream().limit(MindsPayload.MOST).toList();
    }
    private static void add(Map<Integer, MindsPayload.One> out, Reader r, ServerPlayer viewer, int flags) {
        long now = Minds.now(r.p);
        boolean soon = now < r.knows || TelepathySkills.has(r.p, TelepathySkills.BETWEEN_THE_LINES);
        for (Read x : r.minds.values()) if (x.body != viewer && x.body.level() == viewer.level() && now <= x.until) out.putIfAbsent(x.body.getId(), one(x.body, x.depth, soon, flags));
    }
    private static MindsPayload.One one(LivingEntity t, int depth, boolean soon, int flags) {
        Thought th = Minds.of(t);
        boolean given = Minds.given(t) != null;
        if (Minds.blank(t)) flags |= MindsPayload.EMPTY;
        if (given) flags |= MindsPayload.GIVEN;
        if (Minds.fixed(t)) flags |= MindsPayload.FIXED;
        if (depth >= DEEP) flags |= MindsPayload.DEEP;
        if (soon && soon(t)) flags |= MindsPayload.SOON;
        return new MindsPayload.One(t.getId(), th.kind().ordinal(), th.aboutId(), flags, Minds.left(t));
    }
    static void forget(ServerPlayer p) { ALL.remove(p.getUUID()); if (TOLD.remove(p.getUUID()) != null) MindsPayload.send(p, new ArrayList<>()); }
    static void clear() { ALL.clear(); THREW.clear(); TOLD.clear(); }
}

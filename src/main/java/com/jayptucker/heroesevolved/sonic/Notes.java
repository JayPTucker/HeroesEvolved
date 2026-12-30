package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.effects.PrivateGlow;
import com.jayptucker.heroesevolved.network.NotePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.sonic.Note.Kind;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Every note that's sounding, and what happens where their rings are. One ring is a nudge. Where two are in the same place at the
 * same moment, that's a crossing, and it breaks. It's found for each body and not for each pair of rings: how many rings are on
 * them now? What a singer has is how many notes they can leave (two, three, then four), and what fills the ring is crossings:
 * full, everything they've sung in this fight sounds again (Encore).
 */
public final class Notes extends Reserve {
    public static final Notes NOTES = new Notes();
    /** Encore: how long it's free, the longest it lasts, and how long they've no voice after. */
    public static final int ENCORE = 160, ENCORE_MOST = 320, HOARSE = 40;
    /** The least there is between two of Crescendo's rings striking the same body, and between a friend mending twice, however many there are. */
    private static final int STRIKES = 12, MENDS = 15;
    /** How many crossings fill it. */
    private static final double FILLS = 16;

    private record Sung(ServerLevel level, Vec3 at, long when) {}
    static final class Throat {
        final Pool pool;
        /** When each body was last in a crossing of theirs. */
        final Map<UUID, Long> crossed = new HashMap<>();
        /** When one of Crescendo's rings last struck each, and when each friend last mended off a chord. */
        final Map<UUID, Long> struck = new HashMap<>(), mended = new HashMap<>();
        final ArrayDeque<Sung> sung = new ArrayDeque<>();
        long stoppedUntil = -1000, carriedAt = -1000;
        Throat(Pool pool) { this.pool = pool; }
    }
    private final Map<UUID, Throat> throats = new HashMap<>();
    private static final List<Note> ALL = new ArrayList<>();
    /** Who's walking to a hum. */
    private static final Map<UUID, Note> LURED = new HashMap<>();
    private Notes() { super(ModAbilities.SONIC_RESONANCE_ID); }

    // ---- How many
    @Override public double capacity(ServerPlayer p) { int l = SonicMoves.level(p); return l >= 20 ? 4 : l >= 10 ? 3 : 2; }
    @Override protected double income(ServerPlayer p, Pool pool) { pool.amount = Math.max(0, capacity(p) - out(p)); return 0; }
    /** What the drawing on their own body wants to know. */
    public static final int SOFT = 0, READY = 1, LISTENING = 2;
    @Override protected int flags(ServerPlayer p) { return (Listening.soft(p) ? 1 << SOFT : 0) | (Listening.ready(p) ? 1 << READY : 0) | (Listening.showing(p) ? 1 << LISTENING : 0); }
    public static int out(ServerPlayer p) { int n = 0; for (Note q : ALL) if (q.owner == p && q.kind.counts && q.sounding()) n++; return n; }
    public static List<Note> theirs(ServerPlayer p) { return ALL.stream().filter(q -> q.owner == p && !q.gone).toList(); }
    /** The ones they've left and can still do something with. */
    public static List<Note> left(ServerPlayer p) { return ALL.stream().filter(q -> q.owner == p && !q.gone && q.kind.counts && q.sounding()).toList(); }
    static int sounding() { return (int) ALL.stream().filter(Note::sounding).count(); }
    /** Every note there is, stopped. */
    static int silence() { int n = 0; for (Note q : List.copyOf(ALL)) { end(q, false); n++; } return n; }
    public static boolean any() { return !ALL.isEmpty(); }
    /** Everybody with something sounding. */
    static List<ServerPlayer> singers() { return ALL.stream().map(n -> n.owner).distinct().toList(); }
    /** It's been a second since the last one got them. */
    static boolean canCross(ServerPlayer p, LivingEntity t) { return now(p) - NOTES.throat(p).crossed.getOrDefault(t.getUUID(), -1000L) >= 20; }
    Throat throat(ServerPlayer p) {
        Pool pool = pool(p);
        Throat t = throats.get(p.getUUID());
        if (t == null || t.pool != pool) throats.put(p.getUUID(), t = new Throat(pool));
        return t;
    }

    // ---- Singing one
    /** A note left at {@code at}, as this singer's go (a Bell Jar's come back). */
    static Note sing(ServerPlayer p, Vec3 at) {
        Note n = new Note(p, Kind.SUNG, at, SonicGeometry.SUNG);
        if (SonicMoves.has(p, SonicSkills.BELL_JAR)) { n.way = SonicGeometry.BACK; n.reach = SonicGeometry.JAR; n.period = SonicGeometry.JAR_PERIOD; }
        put(n);
        SonicPartners.stones(p, at);
        return n;
    }
    /** The singer's own ring: whatever they do that makes a noise. */
    static Note voice(ServerPlayer p) {
        if (SonicHidden.goats(p)) for (Entity goat : SonicHidden.choir(p)) put(Note.once(p, Kind.ECHO, goat.position().add(0, 1, 0)));
        return put(Note.once(p, Kind.SELF, p.position().add(0, 1.2, 0)).on(p));
    }
    static Note put(Note n) {
        ServerPlayer p = n.owner;
        if (n.kind.counts) {
            Throat me = NOTES.throat(p);
            if (n.on == null || n.kind == Kind.STUCK) {
                me.sung.addLast(new Sung(n.level, n.at, now(p)));
                while (me.sung.size() > SonicGeometry.ENCORE) me.sung.removeFirst();
            }
            float pin = SonicHidden.pinDrop(p);
            if (pin > 1) n.loud *= pin;
        }
        ALL.add(n);
        if (n.kind.counts) room(p, n);
        tell(n);
        NOTES.sync(p, false);
        return n;
    }
    /** One too many, and the oldest stops with a small sigh. */
    private static void room(ServerPlayer p, Note but) {
        while (out(p) > NOTES.capacity(p)) {
            Note old = ALL.stream().filter(q -> q.owner == p && q != but && q.kind.counts && q.sounding()).min(Comparator.comparingInt(q -> q.id)).orElse(null);
            if (old == null) return;
            end(old, false);
        }
    }
    static void end(Note n, boolean broken) {
        if (n.gone) return;
        n.gone = true;
        ALL.remove(n);
        LURED.values().removeIf(q -> q == n);
        if (n.kind.counts && n.sounding()) StyleHits.sound(n.owner, n.at, broken ? SoundEvents.AMETHYST_CLUSTER_BREAK : SoundEvents.AMETHYST_BLOCK_FALL, .7F, broken ? 1.4F : .6F);
        for (ServerPlayer v : n.level.players()) if (v.position().distanceToSqr(n.at) < 128 * 128) send(v, NotePayload.gone(n.id, broken));
        NOTES.sync(n.owner, false);
    }
    private static void send(ServerPlayer to, NotePayload what) {
        if (to.connection == null) return;
        try { PacketDistributor.sendToPlayer(to, what); } catch (RuntimeException ignored) { /* A game test's fake player hears nothing. */ }
    }
    static void tell(Note n) {
        n.told = now(n.owner);
        int wire = (n.way == SonicGeometry.IN ? NotePayload.IN : n.way == SonicGeometry.BACK ? NotePayload.BACK : 0) | (n.hard ? NotePayload.HARD : 0);
        NotePayload what = new NotePayload(n.id, wire, n.owner.getId(), n.kind.ordinal(), n.at, n.base, n.on == null ? -1 : n.on.getId(),
                (float) n.phase, (float) n.rate, (float) n.stops, n.period, (float) n.reach, n.loud);
        for (ServerPlayer v : n.level.players()) if (v.position().distanceToSqr(n.at) < 96 * 96) send(v, what);
    }
    /** How it goes has changed: everybody's told at once. */
    static void turn(Note n, int way, double reach, int period, double stops) {
        n.way = way; n.reach = reach; n.period = period; n.stops = stops; n.phase = 0; n.met.clear();
        tell(n);
    }

    // ---- Every tick
    @Override public void tick(MinecraftServer server) {
        super.tick(server);
        if (ALL.isEmpty()) { LURED.clear(); return; }
        Map<ServerPlayer, List<Note>> by = new LinkedHashMap<>();
        for (Note n : List.copyOf(ALL)) {
            if (n.gone) continue;
            if (!lives(n)) { end(n, false); continue; }
            by.computeIfAbsent(n.owner, q -> new ArrayList<>()).add(n);
        }
        by.forEach(this::rings);
        LURED.entrySet().removeIf(e -> e.getValue().gone || !e.getValue().sounding());
    }
    private boolean lives(Note n) {
        ServerPlayer p = n.owner;
        if (p.isRemoved() || !p.isAlive() || p.level() != n.level || !SonicMoves.mine(p)) return false;
        if (n.on != null && (!n.on.isAlive() || n.on.level() != n.level)) {
            if (n.kind != Kind.STUCK) return false;
            // It stays where they fell.
            n.on = null; n.kind = Kind.SUNG; tell(n);
        }
        n.follow();
        long now = now(p);
        double rate = now < throat(p).stoppedUntil && n.kind.counts ? 0 : (n.hard ? SonicGeometry.CRESCENDO_RATE : 1) * Cries.faster(p, n);
        if (Math.abs(rate - n.rate) > .01) { n.rate = rate; tell(n); }
        boolean was = n.sounding();
        n.phase += n.rate;
        if (was && !n.sounding() && n.kind.counts) {
            if (!n.kept && n.on == null && n.stops == SonicGeometry.SUNG && SonicMoves.has(p, SonicSkills.SUSTAIN) && !Casts.friends(p, n.at, 12, false).isEmpty()) {
                n.kept = true; n.stops = SonicGeometry.SUSTAINED; tell(n);
            } else if (!n.again && n.kind == Kind.SUNG && SonicMoves.has(p, SonicSkills.ROUND)) {
                Note next = new Note(p, Kind.SUNG, n.at, SonicGeometry.SUNG);
                next.again = true; next.phase = -40; next.way = n.way; next.loud = n.loud;
                ALL.add(next); room(p, next); tell(next);
            }
            NOTES.sync(p, false);
        }
        if (n.done()) return false;
        if (n.kind.counts && n.sounding()) {
            if (struck(n)) { end(n, true); return true; }
            if (n.kind == Kind.HUM && now % 5 == 0) lure(n);
            if (now % 20 == n.id % 20) SonicHidden.beside(n);
            if (n.rate > 0 && (int) (n.phase / n.period) != (int) ((n.phase - n.rate) / n.period)) chime(n);
        }
        if (n.kind == Kind.GHOST && n.sounding() && now % 4 == 0) fooled(n);
        if (now - n.told >= 60) tell(n);
        return true;
    }
    /** It sounds each time a ring leaves it. */
    private static void chime(Note n) {
        float pitch = n.kind == Kind.HUM ? .6F : n.kind == Kind.CHORD ? 1.2F : .84F + .12F * (n.id % 4);
        StyleHits.sound(n.owner, n.at, n.kind == Kind.HUM ? SoundEvents.NOTE_BLOCK_BASS.value() : n.kind == Kind.BELL ? SoundEvents.BELL_BLOCK : SoundEvents.NOTE_BLOCK_CHIME.value(),
                Math.min(1.4F, .55F * n.loud), pitch);
    }
    /** Somebody's hit it, or shot it, or there's a block there now. */
    private static boolean struck(Note n) {
        if (n.on != null) return false;
        BlockPos at = BlockPos.containing(n.at);
        if (n.level.hasChunkAt(at) && n.level.getBlockState(at).isCollisionShapeFullBlock(n.level, at)) return true;
        for (ServerPlayer v : n.level.players()) {
            if (!v.swinging || v.swingTime != 1 || !SonicService.canHit(n.owner, v)) continue;
            Vec3 eye = v.getEyePosition(), to = n.at.subtract(eye);
            double on = to.dot(v.getLookAngle());
            if (on > 0 && on < 4 && to.subtract(v.getLookAngle().scale(on)).length() < .7) return true;
        }
        for (Projectile s : n.level.getEntitiesOfClass(Projectile.class, new AABB(n.at, n.at).inflate(3), s -> s.getOwner() != n.owner && !friendly(n.owner, s))) {
            Vec3 way = s.getDeltaMovement(), to = n.at.subtract(s.position());
            double on = way.lengthSqr() < .01 ? 0 : Math.clamp(to.dot(way) / way.lengthSqr(), 0, 1);
            if (to.subtract(way.scale(on)).length() < .5) return true;
        }
        return false;
    }
    static boolean friendly(ServerPlayer p, Projectile s) { return s.getOwner() == p || s.getOwner() instanceof LivingEntity by && Allies.allied(p, by); }

    private void rings(ServerPlayer p, List<Note> mine) {
        AABB all = null;
        for (Note n : mine) {
            n.rings();
            if (n.gone || n.out == 0) { n.out = 0; continue; }
            AABB b = new AABB(n.base, n.kind == Kind.BELL ? n.at : n.base).inflate(n.reach + 1, 5, n.reach + 1);
            all = all == null ? b : all.minmax(b);
        }
        if (all == null) return;
        Throat me = throat(p);
        long now = now(p);
        for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, all, t -> t != p && t.isAlive() && !t.isSpectator())) body(p, me, mine, t, now);
        shots(p, mine, all);
        // Where two are just touching is over in a tick: it's only looked at less often when there's a crowd of them.
        if (mine.size() <= 8 || now % 3 == 0) things(p, mine);
        SonicPartners.rings(p, mine);
        ride(p, me, mine, now);
        if (now % 200 == 0) { me.crossed.values().removeIf(when -> now - when > 100); me.struck.values().removeIf(when -> now - when > 100); me.mended.values().removeIf(when -> now - when > 100); }
    }

    /** How many of their rings are on somebody, and what that does. */
    private void body(ServerPlayer p, Throat me, List<Note> mine, LivingEntity t, long now) {
        boolean foe = SonicService.canHit(p, t), friend = !foe && Allies.allied(p, t);
        if (!foe && !friend) return;
        int on = 0;
        boolean ring = false;
        List<Note> fresh = null;
        for (Note n : mine) {
            if (n.kind == Kind.SHOWN || n.kind == Kind.GHOST) continue;
            for (int i = 0; i < n.out; i++) {
                double far = t.position().subtract(n.base).horizontalDistance();
                if (Math.abs(far - n.radii[i]) > SonicGeometry.HALF + t.getBbWidth() / 2 || !reaches(n, t, far)) continue;
                on++;
                if (n.which[i] > n.met.getOrDefault(t.getId(), -1)) {
                    n.met.put(t.getId(), n.which[i]);
                    if (fresh == null) fresh = new ArrayList<>(2);
                    fresh.add(n);
                }
                ring |= n.kind != Kind.THEIRS;
            }
        }
        if (on == 0) return;
        if (friend) {
            if (fresh != null && now - me.mended.getOrDefault(t.getUUID(), -1000L) >= MENDS) for (Note n : fresh) if (n.kind == Kind.CHORD) {
                me.mended.put(t.getUUID(), now);
                t.heal(1);
                SonicGeometry.show(n.level, Piece.NOTE_MEND, t.position(), t.position(), t.getBbHeight(), t);
                break;
            }
            return;
        }
        if (fresh != null && ring) {
            if (Listening.showing(p) || SonicMoves.has(p, SonicSkills.PERFECT_PITCH)) Listening.shows(p, t, 40);
            for (Note n : fresh) if (n.hard && now - me.struck.getOrDefault(t.getUUID(), -1000L) >= STRIKES) { me.struck.put(t.getUUID(), now); strike(p, n, t); break; }
        }
        if (on >= 2 && ring && now - me.crossed.getOrDefault(t.getUUID(), -1000L) >= 20) { cross(p, t, on); return; }
        if (fresh != null && on < 2) for (Note n : fresh) if (!n.hard) nudge(p, n, t);
    }
    /** Its rings aren't a singer's: one of them alone does nothing to a thing or a shot. */
    private static boolean quiet(Note n) { return n.kind == Kind.THEIRS || n.kind == Kind.SHOWN || n.kind == Kind.GHOST; }
    /** Whether a ring gets as far as somebody, over the ground between them. */
    private static boolean reaches(Note n, LivingEntity t, double far) {
        double high;
        if (far < 1) high = n.base.y;
        else {
            double dx = (t.getX() - n.base.x) / far, dz = (t.getZ() - n.base.z) / far;
            high = SonicGeometry.height(SonicGeometry.walk(n.level, n.base, dx, dz, (int) Math.ceil(n.reach), n.over()), far);
            if (Double.isNaN(high)) return false;
        }
        return t.getY() <= high + SonicGeometry.TALL && t.getBoundingBox().maxY >= high - SonicGeometry.UNDER;
    }
    /** One ring: half a block, and it hardly hurts. */
    private static void nudge(ServerPlayer p, Note n, LivingEntity t) {
        if (!n.kind.nudges || n.on == t) return;
        Vec3 out = t.position().subtract(n.base).multiply(1, 0, 1);
        if (out.lengthSqr() < .01) return;
        SonicService.graze(p, t, .5F * n.loud);
        if (!Casts.boss(t)) StyleHits.shove(t, t.getDeltaMovement().multiply(.4, 1, .4).add(out.normalize().scale(n.way == SonicGeometry.IN ? -.4 : .24 * Math.min(2, n.loud))));
        StyleHits.sound(p, t.position(), SoundEvents.AMETHYST_BLOCK_STEP, .5F, 1.5F);
    }
    /** One of Crescendo's: every ring of it's a blow. */
    private static void strike(ServerPlayer p, Note n, LivingEntity t) {
        SonicService.hit(p, t, (2 + SonicMoves.tier(p)) * n.loud);
        Vec3 out = t.position().subtract(n.base).multiply(1, 0, 1);
        if (out.lengthSqr() > .01) Casts.move(t, out.normalize().scale(.7).add(0, .25, 0));
    }
    /** Two of them, or three, or four, all here now. */
    static void cross(ServerPlayer p, LivingEntity t, int rings) {
        Throat me = NOTES.throat(p);
        me.crossed.put(t.getUUID(), now(p));
        boolean breaker = SonicMoves.has(p, SonicSkills.RESONANT_BREAKER);
        double hurt = SonicGeometry.crossing(SonicMoves.tier(p), rings) * NOTES.strength(p) * (Listening.known(p, t) ? 1.5 : 1);
        // Armour's worth half: half of it goes round.
        SonicService.hit(p, t, (float) (breaker ? hurt * .5 : hurt));
        if (breaker) SonicService.through(p, t, (float) (hurt * .5));
        if (breaker && rings >= 3 && !Casts.boss(t)) SonicMoves.hold(t, 20);
        SonicGeometry.show(p.serverLevel(), Piece.NOTE_CRACK, t.position(), t.position().add(0, t.getBbHeight(), 0), rings, t);
        StyleHits.sound(p, t.position(), SoundEvents.AMETHYST_CLUSTER_BREAK, 1.1F, .8F + .15F * rings);
        StyleHits.sound(p, t.position(), SoundEvents.NOTE_BLOCK_BELL.value(), .9F, .9F + .2F * rings);
        NOTES.glow(p, rings / 2.0 / FILLS);
        com.jayptucker.heroesevolved.progression.EvolutionTrials.advance(p, ModAbilities.SONIC_RESONANCE_ID);
        if (SonicMoves.has(p, SonicSkills.HARMONIST)) Casts.friends(p, t.position(), 24, true).stream().filter(f -> f.getHealth() < f.getMaxHealth())
                .min(Comparator.comparingDouble(f -> f.distanceToSqr(t))).ifPresent(f -> f.heal(1));
    }
    /** Whether any ring of theirs is on {@code t}, or as near as makes no odds. */
    public static boolean inRing(ServerPlayer p, LivingEntity t) {
        for (Note n : ALL) {
            if (n.owner != p || n.gone || n.level != t.level() || quiet(n)) continue;
            n.rings();
            double far = t.position().subtract(n.base).horizontalDistance();
            for (int i = 0; i < n.out; i++) if (Math.abs(far - n.radii[i]) <= 1 + t.getBbWidth() / 2 && reaches(n, t, far)) return true;
        }
        return false;
    }

    // ---- What isn't alive
    /** Shots wobble in one ring. Where two cross, they stop. */
    private static void shots(ServerPlayer p, List<Note> mine, AABB all) {
        for (Projectile s : p.serverLevel().getEntitiesOfClass(Projectile.class, all.inflate(0, 2, 0), s -> !friendly(p, s))) {
            Vec3 way = s.getDeltaMovement();
            if (way.lengthSqr() < .02 || s instanceof com.jayptucker.heroesevolved.mixin.ArrowAccess arrow && arrow.heroes$inGround()) continue;
            int most = 0;
            Vec3 where = s.position();
            for (int k = 0; k < 4; k++) {
                Vec3 at = s.position().add(way.scale(k / 4.0));
                int on = 0;
                for (Note n : mine) for (int i = 0; i < n.out; i++)
                    if (!quiet(n) && Math.abs(at.subtract(n.base).horizontalDistance() - n.radii[i]) < .8 && at.y > n.base.y - 1 && at.y < Math.max(n.base.y + 4, n.kind == Kind.BELL ? n.at.y : 0)) on++;
                if (on > most) { most = on; where = at; }
            }
            if (most >= 2 && StyleHits.exposed(p, s.position(), where)) stop(p, s, where);
            else if (most == 1 && s.tickCount % 2 == 0) {
                var r = p.getRandom();
                double off = way.length() * .07;
                s.setDeltaMovement(way.add((r.nextDouble() - .5) * off * 2, (r.nextDouble() - .5) * off, (r.nextDouble() - .5) * off * 2));
                s.hurtMarked = true;
            }
        }
    }
    private static void stop(ServerPlayer p, Projectile s, Vec3 where) {
        s.setPos(where);
        SonicGeometry.show(p.serverLevel(), Piece.NOTE_STOPS, where, where.add(s.getDeltaMovement().normalize()), 1, null);
        StyleHits.sound(p, where, SoundEvents.AMETHYST_BLOCK_HIT, 1, 1.6F);
        if (SonicMoves.has(p, SonicSkills.SHAKE_TO_DUST) || !(s instanceof AbstractArrow)) {
            p.serverLevel().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GRAVEL.defaultBlockState()), where.x, where.y, where.z, 8, .1, .1, .1, .02);
            s.discard();
            return;
        }
        s.setDeltaMovement(s.getDeltaMovement().scale(.02).add(0, -.05, 0));
        s.hurtMarked = true;
    }
    /** Glass, ice and leaves break where two cross; stone, dirt and wood too, if they've got that far. Never what they're standing on. */
    private static void things(ServerPlayer p, List<Note> mine) {
        ServerLevel level = p.serverLevel();
        boolean breaker = SonicMoves.has(p, SonicSkills.RESONANT_BREAKER);
        double[] at = new double[4];
        int broken = 0;
        for (int a = 0; a < mine.size(); a++) for (int b = a + 1; b < mine.size(); b++) {
            Note n = mine.get(a), m = mine.get(b);
            if (n.out == 0 || m.out == 0 || quiet(n) || quiet(m)) continue;
            for (int i = 0; i < n.out; i++) for (int j = 0; j < m.out; j++) {
                if (!SonicGeometry.meet(n.base.x, n.base.z, n.radii[i], m.base.x, m.base.z, m.radii[j], at)) continue;
                for (int k = 0; k < 4; k += 2) {
                    BlockPos mid = BlockPos.containing(at[k], n.base.y + .5, at[k + 1]);
                    if (!level.hasChunkAt(mid)) continue;
                    for (BlockPos q : BlockPos.betweenClosed(mid.offset(-1, 0, -1), mid.offset(1, 2, 1))) {
                        if (level.getBlockState(q).isAir()) continue;
                        if (SonicService.shatter(p, level, q.immutable(), true, breaker) && ++broken >= 6) return;
                    }
                }
            }
        }
    }
    /** Stepped on one of their own as it went by: it takes them to the end of it. */
    private static void ride(ServerPlayer p, Throat me, List<Note> mine, long now) {
        if (now - me.carriedAt < 30 || !p.isSprinting() || !p.onGround() || SonicMoves.level(p) < 6 || Casts.running(p, SonicMoves.Hands.class) != null) return;
        Vec3 going = StyleHits.level(p);
        for (Note n : mine) {
            if (n.on == p || n.way == SonicGeometry.IN || !n.kind.counts && n.kind != Kind.ECHO) continue;
            Vec3 out = p.position().subtract(n.base).multiply(1, 0, 1);
            double far = out.length();
            if (far < 1.5 || out.scale(1 / far).dot(going) < .7) continue;
            for (int i = 0; i < n.out; i++) {
                double left = n.reach - n.radii[i];
                if (left < 3 || Math.abs(far - n.radii[i]) > .7) continue;
                me.carriedAt = now;
                int ticks = (int) Math.min(12, left / .9);
                com.jayptucker.heroesevolved.combat.StyleMotion.dash(p, out.scale(.92 / far), .05, ticks, ticks + 4, false, false);
                SonicMoves.pose(p, com.jayptucker.heroesevolved.ability.ArmPose.SONIC_RIDE, ticks + 6);
                SonicGeometry.show(p.serverLevel(), Piece.NOTE_RIDE, p.position(), p.position().add(out.scale(left / far)), ticks, p);
                SonicMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1, 1.5F);
                return;
            }
        }
    }

    // ---- The hum
    /** Off the Beat: whoever was close on them goes for where they were, for as long as it hums. */
    private static void fooled(Note n) {
        for (Mob m : n.level.getEntitiesOfClass(Mob.class, new AABB(n.at, n.at).inflate(SonicStyle.BELIEVES), m -> m.isAlive() && m.getTarget() == n.owner && !Casts.boss(m)).stream().limit(3).toList())
            m.getNavigation().moveTo(n.base.x, n.base.y, n.base.z, 1.1);
    }
    private static void lure(Note n) {
        int drawn = 0;
        for (Mob m : n.level.getEntitiesOfClass(Mob.class, new AABB(n.at, n.at).inflate(16), m -> m.isAlive() && SonicService.canHit(n.owner, m) && m instanceof Enemy && !Casts.boss(m) && m.getMaxHealth() <= 100)) {
            if (++drawn > 24) break;
            LURED.put(m.getUUID(), n);
            m.setTarget(null);
            if (m.distanceToSqr(n.base) > 2.5 * 2.5) m.getNavigation().moveTo(n.base.x, n.base.y, n.base.z, 1.15); else m.getNavigation().stop();
        }
    }
    /** Walking to somebody's hum: they've forgotten about everybody else. */
    public static boolean lured(Entity e) { return LURED.containsKey(e.getUUID()); }
    static List<LivingEntity> luredTo(ServerPlayer p) {
        List<LivingEntity> out = new ArrayList<>();
        LURED.forEach((id, n) -> { if (n.owner == p && n.level.getEntity(id) instanceof LivingEntity t && t.isAlive()) out.add(t); });
        return out;
    }

    /** A loud noise beside a note, and the note sends one more ring. */
    static void loud(ServerLevel level, Vec3 at) {
        for (Note n : List.copyOf(ALL)) if (n.level == level && n.kind.counts && n.sounding() && n.at.distanceToSqr(at) < 16 * 16) {
            put(Note.once(n.owner, Kind.ECHO, n.at));
            NOTES.glow(n.owner, .04);
        }
    }
    /** Every note stops where it is, for as long as this. */
    static void stop(ServerPlayer p, int ticks) { NOTES.throat(p).stoppedUntil = now(p) + ticks; }

    // ---- Encore
    @Override protected int safeTicks(ServerPlayer p) { return ENCORE; }
    @Override protected int spentTicks(ServerPlayer p, int held) { return HOARSE + Math.max(0, held - ENCORE); }
    @Override protected void surgeStarted(ServerPlayer p, Pool pool) {
        Throat me = throat(p);
        int n = 0;
        for (Sung s : List.copyOf(me.sung)) {
            if (s.level != p.level() || now(p) - s.when > SonicGeometry.THIS_FIGHT) continue;
            if (left(p).stream().anyMatch(q -> q.at.distanceToSqr(s.at) < 1)) continue;
            Note q = new Note(p, Kind.ECHO, s.at, 100_000);
            q.phase = -(n++ % 5) * 2;
            put(q);
        }
        SonicMoves.pose(p, com.jayptucker.heroesevolved.ability.ArmPose.SONIC_ENCORE, 20);
        SonicGeometry.show(p.serverLevel(), Piece.NOTE_ENCORE, p.position(), p.position(), 3, p);
        SonicMoves.sound(p, p.position(), SoundEvents.BELL_RESONATE, 1.6F, .8F);
        SonicMoves.say(p, "sonic.heroesevolved.encore");
    }
    @Override protected void surged(ServerPlayer p, Pool pool, int over) {
        if (over == 1) SonicMoves.say(p, "sonic.heroesevolved.encore_long");
        if (over >= ENCORE_MOST - ENCORE) endSurge(p);
    }
    /** And then there's nothing: no voice, and nothing to hear. */
    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) {
        for (Note n : theirs(p)) if (n.kind == Kind.ECHO) end(n, false);
        if (!p.isAlive()) return;
        SonicDaze.deafen(p, spentTicks(p, held));
        SonicMoves.pose(p, com.jayptucker.heroesevolved.ability.ArmPose.SONIC_HOARSE, 30);
        SonicMoves.say(p, "sonic.heroesevolved.hoarse", spentTicks(p, held) / 20);
    }

    @Override public void forget(ServerPlayer p) { for (Note n : theirs(p)) end(n, false); throats.remove(p.getUUID()); super.forget(p); }
    @Override public void clear() { for (Note n : List.copyOf(ALL)) end(n, false); ALL.clear(); LURED.clear(); throats.clear(); super.clear(); }
}

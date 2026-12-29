package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.combat.Telegraphs;
import com.jayptucker.heroesevolved.combat.BossScaling;
import com.jayptucker.heroesevolved.endgame.SealGeometry.Move;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.sylar.SylarVoice;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import java.util.function.BiConsumer;

/**
 * The Living Seal's fight: the native Dragon's body, every move it makes in five beats, and the locks each phase is built
 * from (combat/BossLocks): the Seal and its knots, Starfall's shards, reach, the feeding knot, Riftbrand, The Unmaking
 * and the open star. EndBattle owns the encounter (stages, party, scenery, Sylar); this owns the Dragon stage.
 *
 * <p>Its body hunts on vanilla's steering (a lead point circling the party) and follows exact cubic {@link Leg}s for
 * everything committed, so the native neck and tail trail behind from its position history. Every mark is fixed when
 * its windup starts and fills exactly as its hit lands ({@link SealGeometry#travel}).
 */
public final class SealFight {
    /** A stretch of exact flight: a cubic curve the body follows tick by tick. */
    static final class Leg {
        final Vec3 a, b, c, d; final int len; final boolean committed, face, accelerate; int age;
        BiConsumer<Vec3, Vec3> step; Runnable end;
        Leg(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int len, boolean committed, boolean face, boolean accelerate) {
            this.a = a; this.b = b; this.c = c; this.d = d; this.len = Math.max(1, len); this.committed = committed; this.face = face; this.accelerate = accelerate;
        }
        Vec3 at(double t) { double u = 1 - t; return a.scale(u * u * u).add(b.scale(3 * u * u * t)).add(c.scale(3 * u * t * t)).add(d.scale(t * t * t)); }
    }
    /** A lingering cloud of breath on the ground. */
    static final class Pool { final Vec3 at; final int life; int age; Pool(Vec3 at, int life) { this.at = at; this.life = life; } }
    /** A blow fixed to land on a spot at a set tick (Breath Maelstrom's burst): its warning fills to it. */
    static final class Burst { final Vec3 at; final float radius, damage; final int due; Burst(Vec3 at, float radius, float damage, int due) { this.at = at; this.radius = radius; this.damage = damage; this.due = due; } }
    /** A lane of the ground fixed to split at a set tick (Undertow). */
    record Fissure(Vec3 from, Vec3 to, float damage, int due) {}
    /** A low ring of pressure rolling out over the ground (Wing Buffet, Rift Leap's shock): a jump clears it. */
    static final class Ring {
        final Vec3 at; final float damage; final double reach; int age; final Set<UUID> hit = new HashSet<>();
        Ring(Vec3 at, float damage, double reach) { this.at = at; this.damage = damage; this.reach = reach; }
    }

    public static final ResourceKey<DamageType> FRACTURE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath("heroesevolved", "seal_fracture"));

    final EndBattle.Encounter e;
    private final ArrayDeque<Leg> legs = new ArrayDeque<>();
    private final ArrayDeque<float[]> twists = new ArrayDeque<>();
    final List<Pool> pools = new ArrayList<>();
    final List<Ring> rings = new ArrayList<>();
    final List<Burst> bursts = new ArrayList<>();
    final List<Fissure> fissures = new ArrayList<>();
    /** The strike it is in the middle of, for the three that go on for seconds: Chain Sweep, Undertow, The Unmaking. */
    Move playing;
    /** Undertow: whether it is down inside the island, where nothing reaches it, whom it is after, and where the ground lights up over it. */
    boolean under;
    private ServerPlayer chased;
    Vec3 lure = Vec3.ZERO;
    /** Chain Sweep and The Unmaking: the angle it starts from and which way it goes round; and the altar the chain is torn off. */
    double laid;
    int way = 1, torn;
    /** When The Unmaking last touched each fighter: once a pass. */
    private final Map<UUID, Integer> burned = new HashMap<>();
    /** Its Riftwings (December 2026). */
    public final SealBrood brood = new SealBrood(this);
    /** The chains it has put between them (SealShackles). */
    public final SealShackles shackles = new SealShackles(this);
    /** The tower crystals, and the two linked pillars among them. */
    public final SealSpires spires = new SealSpires(this);
    private final Set<UUID> struck = new HashSet<>();
    final Map<UUID, Float> strengths = new HashMap<>();
    private double orbit;

    // The move in play: what, its windup left and in all, when it began (for the poses), and whether it is a feint.
    public Move casting, action;
    public int windup, castTotal, actionStart = -1000;
    boolean feint;
    private final EnumMap<Move, Integer> casts = new EnumMap<>(Move.class);
    public final ArrayDeque<Move> chain = new ArrayDeque<>();
    public int turn, airChains, rest = 80, slump, crash, stagger, stance, quiet, lastStance = -1000, lastInterrupt = -1000, lastWardFlash = -1000;
    boolean falling, exhausted, chainOpen;
    /** The shape a move fixed at its windup's start. */
    public Vec3 dir = new Vec3(1, 0, 0), spot = Vec3.ZERO, runA = Vec3.ZERO, runB = Vec3.ZERO, laneEnd;
    private ServerPlayer harpooned;
    private int runPools;
    /** Talon Snatch: whom it dives for, and whom its talons hold. */
    private ServerPlayer snatchTarget, snatched;
    /**
     * The seat the caught fighter rides under the Dragon (Flight's carry seat, its TALONS hold), so each client places
     * them under the Dragon it draws; and the throw, which lands the tick after they leave the seat (a rider's velocity
     * is cleared every tick, so a throw sent with the dismount could arrive first and be lost).
     */
    private com.jayptucker.heroesevolved.entity.CarryAnchorEntity talons;
    private long caught;
    private ServerPlayer flung;
    private Vec3 fling;
    /** What Wing Gale pushed each fighter this gale, added up: their own clients carry it (network/ImpulsePayload). */
    final java.util.Map<java.util.UUID, Vec3> blown = new java.util.HashMap<>();
    /** Breath Maelstrom: the seat its gap starts at, the angle its ring starts from, and the next seat to breathe into. */
    private int maelGap, maelSeat;
    private double maelStart;

    // The locks.
    public final SealKnot[] knots = new SealKnot[4];
    final int[] mend = new int[4];
    public boolean shattered;
    public int feeding = -1, feedTicks;
    public float drag;
    final Map<UUID, Integer> unseen = new HashMap<>();
    private final ArrayDeque<Integer> starHits = new ArrayDeque<>();
    private final Set<String> told = new HashSet<>();
    private boolean scaled;

    SealFight(EndBattle.Encounter e) {
        this.e = e;
        orbit = e.dragon == null ? 0 : Math.atan2(e.dragon.getZ(), e.dragon.getX());
    }

    // =========================================================================== state

    EnderDragon dragon() { return e.dragon; }
    int phase() { return Math.clamp(e.phase, 1, 3); }
    boolean fighting() { return e.stage == EndBattle.DRAGON && dragon() != null && dragon().isAlive(); }
    /** Before it, while the Dragon speaks (Greeting), its knots already hang over the altars. */
    private boolean standing() { return fighting() || e.stage == EndBattle.GREETING && dragon() != null && dragon().isAlive(); }
    public boolean airborne() { return e.grounded <= 0 && !falling; }
    public boolean busy() { return !legs.isEmpty(); }
    boolean owns(SealKnot knot) { return standing() && knots[knot.index()] == knot; }
    public int warding() { int n = 0; for (SealKnot k : knots) if (k != null && !k.isRemoved() && k.state() == SealView.WARDING) n++; return n; }
    public boolean warded() { return phase() == 1 && !shattered && warding() > 0; }
    public int casts(Move move) { return casts.getOrDefault(move, 0); }
    List<ServerPlayer> fighters() { return e.fighters(); }
    /** Whom its own moves are for: everyone who isn't up on a linked pillar, while there is anyone else. Those up there have the Sealbound, and Spire Swoop. */
    List<ServerPlayer> below() {
        List<ServerPlayer> all = fighters(), low = all.stream().filter(p -> !spires.on(p)).toList();
        return low.isEmpty() ? all : low;
    }

    /** Where altar {@code index}'s knot floats: just over its focus. */
    Vec3 knotAt(int index) {
        List<Vec3> anchors = e.data.anchors;
        Vec3 focus = index < anchors.size() ? anchors.get(index) : EndGeometry.center(e.data.floor).add(EndGeometry.ALTAR_OFFSETS.get(index)).add(0, 3.5, 0);
        return focus.add(0, SealGeometry.KNOT_LIFT, 0);
    }

    // ---- who it fights ----
    void join(ServerPlayer p) {
        strengths.merge(p.getUUID(), BossScaling.strength(p, SealGeometry.BASELINE_LEVEL), Math::max);
        // Peter or Claire with them counts a third of a fighter (BossScaling.COMPANION).
        BossScaling.companions(List.of(p), strengths);
        rescale();
    }
    public float partyWeight() { float sum = 0; for (float s : strengths.values()) sum += s; return Math.max(.5F, sum); }
    public float fightersAverage() {
        var people = fighters();
        if (people.isEmpty()) return 1;
        float sum = 0;
        for (ServerPlayer p : people) sum += BossScaling.strength(p, SealGeometry.BASELINE_LEVEL);
        return sum / people.size();
    }
    /** Health for the party: set by the first fighter, then only raised (more join, levels rise), keeping the share left. */
    void rescale() {
        if (dragon() == null) return;
        float wanted = SealGeometry.BASE_HEALTH * Crowd.health(partyWeight()) * com.jayptucker.heroesevolved.combat.BossRematch.health(rematch());
        if (scaled && wanted <= e.damage.effective() + .01F) return;
        e.damage.scaleTo(dragon(), wanted);
        scaled = true;
        for (SealKnot knot : knots) if (knot != null && !knot.isRemoved()) {
            float share = knot.getHealth() / knot.getMaxHealth(), health = knotHealth();
            knot.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(health);
            knot.setHealth(health * share);
        }
    }
    float knotHealth() { return SealGeometry.KNOT_HEALTH * BossScaling.lockScale(partyWeight()); }
    /** Its rematch tier ({@code combat/BossRematch}): the most any fighter has beaten the End, only raised in a fight. */
    int rematch() { return e.rematch(); }
    /** Its blows against these fighters: the party's rule, how many of them there are, then the rematch's. */
    float blows() { return BossScaling.blowScale(fightersAverage()) * Crowd.blows(fighters().size()) * com.jayptucker.heroesevolved.combat.BossRematch.blows(rematch()); }

    // =========================================================================== flight

    /** Where vanilla steering flies the body while it hunts; null while an exact path, the ground or a hold has it. */
    Vec3 flyTarget() {
        if (e.still || !legs.isEmpty() || !airborne() || casting != null && casting.air) return null;
        Vec3 center = EndGeometry.center(e.data.floor), focus = center;
        double top = e.data.floor;
        var people = below();
        if (!people.isEmpty()) {
            Vec3 sum = Vec3.ZERO;
            for (ServerPlayer p : people) { sum = sum.add(p.position()); top = Math.max(top, p.getY()); }
            focus = sum.scale(1D / people.size());
        }
        focus = island(focus);
        double height = Math.clamp(Math.max(e.data.floor + 20, top + SealGeometry.ORBIT_LIFT), e.data.floor + 20, e.data.floor + 70);
        double lead = orbit + .7;
        return new Vec3(focus.x + Math.cos(lead) * SealGeometry.ORBIT_RADIUS, height, focus.z + Math.sin(lead) * SealGeometry.ORBIT_RADIUS);
    }
    private void place(Vec3 to, boolean face) {
        EnderDragon d = dragon();
        Vec3 delta = to.subtract(d.position());
        d.setPos(to);
        d.setDeltaMovement(delta);
        // Sent to every client each tick it moves, not vanilla's every third: a client eases toward each position over
        // three ticks, and when one arrived late its Dragon stood still a tick, then leapt (the multiplayer check).
        d.hasImpulse = true;
        if (face && delta.horizontalDistanceSqr() > .0025) turn(SealGeometry.yaw(delta), 14);
    }
    private void turn(float yaw, float most) {
        EnderDragon d = dragon();
        float now = d.getYRot(), step = Mth.clamp(Mth.wrapDegrees(yaw - now), -most, most);
        d.setYRot(now + step); d.setYHeadRot(now + step); d.yBodyRot = now + step;
    }
    /** A path from where the body is, leaving along its heading, arriving travelling along {@code arrive}. */
    private Leg toward(Vec3 target, Vec3 arrive, int len, boolean committed) {
        EnderDragon d = dragon();
        Vec3 from = d.position(), v = d.getDeltaMovement();
        double reach = Math.min(18, from.distanceTo(target) / 3);
        Vec3 out = v.lengthSqr() < .01 ? SealGeometry.forward(d.getYRot()) : v.normalize();
        return new Leg(from, from.add(out.scale(reach)), target.subtract(arrive.scale(reach)), target, len, committed, true, false);
    }
    private void hold(Vec3 at, int len) { legs.add(new Leg(at, at, at, at, len, false, false, false)); }
    private void twist(float yaw, int ticks) { twists.clear(); twists.add(new float[]{yaw, Math.max(1, ticks)}); }
    /** Clear queued flight a cancelled move no longer needs; committed paths (dives, drops, falls, climbs) always finish. */
    void cancelLegs() {
        Leg leg = legs.peekFirst();
        if (leg != null && leg.committed) return;
        legs.clear(); twists.clear();
    }
    public void cancelAll() { legs.clear(); twists.clear(); falling = false; under = false; playing = null; }

    // ---- the ground ----
    /** The standing height of the ground at x, z (the island's floor where it isn't loaded). */
    public double ground(double x, double z) { return EndGeometry.waveHeight(e.level, x, z, e.data.floor + .1) - .1; }
    Vec3 groundAt(Vec3 at) { return new Vec3(at.x, ground(at.x, at.z), at.z); }
    private Vec3 island(Vec3 at) {
        Vec3 center = EndGeometry.center(e.data.floor), flat = new Vec3(at.x - center.x, 0, at.z - center.z);
        return flat.length() <= SealGeometry.ISLAND_RADIUS ? at : new Vec3(center.x, at.y, center.z).add(flat.normalize().scale(SealGeometry.ISLAND_RADIUS));
    }
    /** The spot a move marks under a fighter: the ground, or the fighter where they fly well above it. */
    Vec3 under(ServerPlayer p) { double g = ground(p.getX(), p.getZ()); return p.getY() > g + 5 ? p.position() : new Vec3(p.getX(), g, p.getZ()); }
    private Vec3 approach(Vec3 at) {
        Vec3 d = at.subtract(dragon().position()).multiply(1, 0, 1);
        return d.lengthSqr() < 1 ? SealGeometry.forward(dragon().getYRot()) : d.normalize();
    }
    /** Turn a lane until the whole flight along it is clear of the towers, so the body never passes through stone. */
    private Vec3 clear(Vec3 at, Vec3 heading, double run, double rise, double exit) {
        for (double degrees : new double[]{0, 35, -35, 70, -70, 110, -110, 150}) {
            Vec3 d = heading.yRot((float) Math.toRadians(degrees));
            Vec3 in = at.subtract(d.scale(run)).add(0, rise, 0), out = at.add(d.scale(run)).add(0, exit, 0), low = at.add(0, 1.5, 0);
            if (EndMoves.seen(e.level, in, low) && EndMoves.seen(e.level, low, out)) return d;
        }
        return heading;
    }
    /** Real island under x, z: loaded, and neither void nor a tower top. */
    private boolean solid(double x, double z) {
        BlockPos at = BlockPos.containing(x, 64, z);
        if (!e.level.hasChunkAt(at)) return false;
        int height = e.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ());
        return height > e.level.getMinBuildHeight() && height <= e.data.floor + 12;
    }
    /** Someone on a tower or far above the island, where the floor moves can't reach. */
    boolean outOfReach(ServerPlayer p) { return p.getY() > ground(p.getX(), p.getZ()) + 10 || p.getY() > e.data.floor + 24; }
    private ServerPlayer nearest(double range) {
        EnderDragon d = dragon(); ServerPlayer best = null; double most = range * range;
        for (ServerPlayer p : fighters()) { double s = p.distanceToSqr(d); if (s < most) { most = s; best = p; } }
        return best;
    }
    /** Of those within {@code range} of it, the one it has left alone longest (the nearest of them, if it is the same). */
    private ServerPlayer next(double range) {
        ServerPlayer best = null;
        for (ServerPlayer p : fighters()) {
            if (p.distanceTo(dragon()) > range) continue;
            int over = best == null ? 1 : spared(p) - spared(best);
            if (over > 0 || over == 0 && p.distanceToSqr(dragon()) < best.distanceToSqr(dragon())) best = p;
        }
        return best;
    }
    /** Whom a move that reaches {@code reach} from its body is for: whose turn it is of those in reach, or whoever is nearest just past it. */
    private ServerPlayer preyWithin(double reach) { ServerPlayer p = next(reach); return prey = p != null ? p : nearest(reach + 4); }
    private ServerPlayer farthest() {
        EnderDragon d = dragon(); ServerPlayer best = null; double most = -1;
        for (ServerPlayer p : below()) { double s = p.distanceToSqr(d); if (s > most) { most = s; best = p; } }
        return best;
    }
    private double flat(ServerPlayer p) { return Math.sqrt(p.position().subtract(dragon().position()).horizontalDistanceSqr()); }

    // =========================================================================== the tick

    void tick() {
        EnderDragon d = dragon();
        if (d == null || !d.isAlive()) return;
        if (d.getPhaseManager().getCurrentPhase().getPhase() != EnderDragonPhase.HOVERING) d.getPhaseManager().setPhase(EnderDragonPhase.HOVERING);
        if (!e.still) orbit += SealGeometry.ORBIT_SPEED;
        if (e.clock % 100 == 0) { for (ServerPlayer p : fighters()) strengths.merge(p.getUUID(), BossScaling.strength(p, SealGeometry.BASELINE_LEVEL), Math::max); BossScaling.companions(fighters(), strengths); rescale(); }
        Leg leg = legs.peekFirst();
        if (leg != null) {
            leg.age++;
            double t = Math.min(1, leg.age / (double) leg.len);
            if (leg.accelerate) t = t * t;
            Vec3 from = d.position(), to = leg.at(t);
            place(to, leg.face);
            if (leg.step != null) leg.step.accept(from, to);
            if (leg.age >= leg.len && legs.peekFirst() == leg) { legs.removeFirst(); if (leg.end != null) leg.end.run(); }
        } else if (!airborne()) {
            d.setDeltaMovement(Vec3.ZERO);
            float[] twist = twists.peekFirst();
            if (twist != null) {
                turn(twist[0], Math.max(1, Math.abs(Mth.wrapDegrees(twist[0] - d.getYRot())) / Math.max(1, twist[1])));
                if (--twist[1] <= 0) twists.removeFirst();
            } else if (casting == null && !e.still && stagger == 0 && crash == 0) {
                ServerPlayer p = nearest(48);
                if (p != null) turn(SealGeometry.yaw(p.position().subtract(d.position())), 5);
            }
        }
        if (e.grounded > 0) {
            // Its time on the ground pauses while a move winds up or plays out, so none outlasts the landing.
            if (casting == null && legs.isEmpty() && crash == 0) e.grounded--;
            quiet = nearest(SealGeometry.IDLE_REACH) == null ? quiet + 1 : 0;
        }
        drag = Math.max(0, drag - SealGeometry.DRAG_FADE);
        if (flung != null) {
            if (flung.isAlive() && !flung.isPassenger()) { flung.setDeltaMovement(fling); flung.hurtMarked = true; }
            flung = null; fling = null;
        }
        tickKnots();
        ground();
        tickBursts();
        tickFissures();
        brood.tick();
        shackles.tick();
        spires.tick();
        tickBrand();
        if (stance > 0 && e.clock - lastStance > 45 && e.clock % 20 == 0) stance--;

        if (e.transition > 0) { e.transition--; return; }
        if (crash > 0) { if (--crash == 0) recover(); return; }
        if (stagger > 0) { stagger--; return; }
        if (casting != null) {
            if (--windup <= 0) { Move move = casting; casting = null; playing = move == Move.SWEEP || move == Move.UNDERTOW || move == Move.UNMAKING ? move : null; land(move); landed(move); }
            return;
        }
        if (!legs.isEmpty()) return;
        if (slump > 0) { slump--; return; }
        if (e.still || fighters().isEmpty()) return;
        if (--rest > 0) return;
        if (chain.isEmpty()) {
            if (chainOpen) {
                // After a chain it slumps with its guard open.
                chainOpen = false;
                slump = Crowd.breath(SealGeometry.slump(phase()), fighters().size());
                e.broadcast();
                return;
            }
            choose();
        }
        while (!chain.isEmpty()) { if (start(chain.poll())) return; }
        rest = 6;
    }

    /** Picks the next chain by where its focus stands: never dice. */
    void choose() {
        var people = fighters();
        if (people.isEmpty()) return;
        boolean high = below().stream().anyMatch(this::outOfReach);
        int phase = phase();
        Move[] next;
        // Enough of whoever is up on a pillar while nobody below troubles it: that comes before anything else it would do.
        if (spires.swoops()) {
            spires.swooped();
            chain.clear();
            if (!airborne()) chain.add(Move.TAKEOFF);
            chain.add(Move.SWOOP);
            chainOpen = true;
            return;
        }
        if (phase >= 3) {
            if (airborne()) next = new Move[]{Move.DESCENT};
            else if (Math.floorMod(turn, 4) == 3) next = new Move[]{Move.UNMAKING};
            else next = groundFor(phase, high);
        } else if (!airborne()) {
            if (e.grounded <= Move.TAKEOFF.windup + 4 || quiet >= SealGeometry.IDLE_TAKEOFF) next = new Move[]{Move.TAKEOFF};
            else next = groundFor(phase, high);
        } else if (airChains >= SealGeometry.AIR_CHAINS[phase - 1]) next = new Move[]{Move.DESCENT};
        else { next = SealGeometry.airChain(phase, turn, high); airChains++; }
        turn++;
        chain.clear();
        // Its brood comes first whenever it may spew again (never before a landing, a take-off or The Unmaking).
        if (brood.ready() && next[0] != Move.TAKEOFF && next[0] != Move.DESCENT && next[0] != Move.UNMAKING) chain.add(Move.BROOD);
        chain.addAll(Arrays.asList(next));
        chainOpen = next.length > 1 || next[0] != Move.TAKEOFF && next[0] != Move.DESCENT && next[0] != Move.UNMAKING;
    }
    private Move[] groundFor(int phase, boolean high) {
        ServerPlayer focus = nearest(200);
        double distance = focus == null ? 99 : flat(focus);
        Move[] next = SealGeometry.groundChain(phase, turn, distance, high);
        // Hugging its back meets the tail first.
        EnderDragon d = dragon();
        Vec3 back = SealGeometry.forward(d.getYRot()).scale(-1);
        boolean behind = fighters().stream().anyMatch(p -> Math.abs(p.getY() - d.getY()) < 5
                && EndGeometry.inSector(d.position(), back, SealGeometry.TAIL_RADIUS * .8, SealGeometry.TAIL_HALF * .8, p.position()));
        if (behind && next[0] != Move.TAIL && action != Move.TAIL) {
            Move[] withTail = new Move[next.length + 1];
            withTail[0] = Move.TAIL;
            System.arraycopy(next, 0, withTail, 1, next.length);
            return withTail;
        }
        return next;
    }

    // =========================================================================== moves

    /** Starts a move: fixes its shape, lines the body up, marks it; false if it can't be done now (no lane, nobody there). */
    public boolean start(Move move) {
        EnderDragon d = dragon();
        if (d == null || !fighting()) return false;
        if (move.air && !airborne() && move != Move.HARPOON && move != Move.BROOD) return false;
        if (!move.air && move != Move.UNMAKING && move != Move.HARPOON && airborne()) return false;
        int cast = casts(move);
        e.marks.clear();
        struck.clear();
        windup = SealGeometry.castWindup(move, phase(), cast, fightersAverage());
        if (move == Move.UNMAKING) windup = SealGeometry.UNMAKING_WINDUP;
        prey = null;
        if (!warn(move)) { e.marks.clear(); return false; }
        casts.put(move, cast + 1);
        feint = SealGeometry.feint(move, phase(), cast) && move != Move.UNMAKING;
        casting = move; action = move; castTotal = windup; actionStart = e.clock;
        if (SealGeometry.feeds(move, phase())) feed(Math.max(SealGeometry.FEED_TICKS, windup + SealGeometry.strike(move) + 20));
        scatter(move);
        e.broadcast();
        return true;
    }
    /** Whom the move in hand is for, if it is for one of them, and when each of them last had anything come at them. */
    private ServerPlayer prey;
    private final Map<UUID, Integer> hunted = new HashMap<>();
    private int spared(ServerPlayer p) { return e.clock - hunted.getOrDefault(p.getUUID(), -1000); }
    /** Whoever {@code move} isn't for has a shard thrown at them as it begins: it has already left, so breaking the move off doesn't stop it. */
    private void scatter(Move move) {
        if (prey != null) hunted.put(prey.getUUID(), e.clock);
        if (move == Move.STARFALL || move == Move.UNMAKING) for (ServerPlayer p : fighters()) hunted.put(p.getUUID(), e.clock);
        if (!SealGeometry.scatters(move) || fighters().size() < 2) return;
        Vec3 from = SealGeometry.chest(dragon());
        boolean any = false;
        for (ServerPlayer p : below()) {
            if (p == prey || spared(p) < Crowd.rest(SealGeometry.looseEvery(phase()), fighters().size()) || flat(p) < SealGeometry.reaches(move)) continue;
            hunted.put(p.getUUID(), e.clock);
            // From the second phase, where they are running to (as The Unmaking's are).
            Vec3 step = phase() < 2 ? Vec3.ZERO : p.getKnownMovement().multiply(1, 0, 1), at = under(p);
            if (step.length() > .4) step = step.normalize().scale(.4);
            if (step.lengthSqr() > 1e-4 && at.y <= ground(at.x, at.z) + 1) at = groundAt(island(at.add(step.scale(SealGeometry.LOOSE_FLIGHT * .8))));
            mark(Move.STARFALL, from, at, SealGeometry.SHARD_RADIUS, SealGeometry.LOOSE_FLIGHT);
            EndBolt bolt = shard(from, at.add(0, .3, 0), SealGeometry.LOOSE_FLIGHT, SealGeometry.LOOSE_SHARE);
            if (bolt != null) bolt.loose = true;
            any = true;
        }
        if (!any) return;
        sound(from, SoundEvents.AMETHYST_CLUSTER_BREAK, 5, .7F);
        tell("scatter");
    }

    /** Marks the move and lines the body up for it. */
    private boolean warn(Move move) {
        EnderDragon d = dragon();
        int phase = phase();
        switch (move) {
            case RIFTDIVE -> {
                ServerPlayer p = pick(); if (p == null) return false;
                spot = under(p);
                dir = clear(spot, approach(spot), SealGeometry.DIVE_RUN, SealGeometry.DIVE_HEIGHT, SealGeometry.DIVE_EXIT);
                Vec3 start = spot.subtract(dir.scale(SealGeometry.DIVE_RUN)).add(0, SealGeometry.DIVE_HEIGHT, 0);
                legs.clear(); legs.add(toward(start, dir, windup, false));
                e.marks.add(spot.add(0, .9, 0)); e.target = spot; e.castFrom = start;
                warning(move, spot.subtract(dir.scale(SealGeometry.DIVE_STRIP)), spot.add(dir.scale(SealGeometry.DIVE_STRIP)), 1, 0);
                sound(d.position(), SoundEvents.ENDER_DRAGON_GROWL, 6, .75F);
            }
            case SWOOP -> {
                ServerPlayer p = prey = spires.climber(); if (p == null) return false;
                Vec3 top = spires.topUnder(p);
                spot = new Vec3(p.getX(), Math.max(top.y, p.getY() - 2.5), p.getZ());
                dir = clear(spot, approach(spot), SpireGeometry.SWOOP_RUN, SpireGeometry.SWOOP_RISE, SpireGeometry.SWOOP_EXIT);
                Vec3 start = spot.subtract(dir.scale(SpireGeometry.SWOOP_RUN)).add(0, SpireGeometry.SWOOP_RISE, 0);
                Vec3[] lane = SpireGeometry.chord(top, spires.on(p) ? SpireGeometry.CROWN : 6, spot, dir);
                runA = lane[0]; runB = lane[1];
                legs.clear(); legs.add(toward(start, dir, windup, false));
                e.marks.add(spot.add(0, .9, 0)); e.target = spot; e.castFrom = start;
                warning(move, runA, runB, 1, 0);
                sound(d.position(), SoundEvents.ENDER_DRAGON_GROWL, 7, 1.2F); sound(spot, SoundEvents.PHANTOM_SWOOP, 4, .5F);
                tell("spire.swoop");
            }
            case BREATH -> {
                ServerPlayer p = pick(); if (p == null) return false;
                Vec3 mid = groundAt(p.position());
                dir = clear(mid, approach(mid), SealGeometry.RUN_HALF + SealGeometry.RUN_LEAD, SealGeometry.RUN_ALT, SealGeometry.RUN_ALT + 4);
                runA = mid.subtract(dir.scale(SealGeometry.RUN_HALF)); runB = mid.add(dir.scale(SealGeometry.RUN_HALF));
                for (int i = 0; i < SealGeometry.RUN_POOLS; i++) e.marks.add(groundAt(runA.lerp(runB, i / (SealGeometry.RUN_POOLS - 1D))).add(0, .9, 0));
                Vec3 start = runA.subtract(dir.scale(SealGeometry.RUN_LEAD)).add(0, SealGeometry.RUN_ALT, 0);
                legs.clear(); legs.add(toward(start, dir, windup, false)); e.target = mid; e.castFrom = start;
                warning(move, runA, runB, 1, 0);
                sound(d.position(), SoundEvents.ENDER_DRAGON_GROWL, 6, 1F);
            }
            case STARFALL -> {
                // A ring under every fighter; from the second phase more fall round each of them.
                int extra = phase - 1;
                for (ServerPlayer p : below()) {
                    e.marks.add(under(p).add(0, .9, 0));
                    for (int i = 0; i < extra; i++) { double angle = e.clock * .37 + i * Math.PI; e.marks.add(groundAt(p.position().add(Math.cos(angle) * 5.5, 0, Math.sin(angle) * 5.5)).add(0, .9, 0)); }
                }
                if (e.marks.isEmpty()) return false;
                legs.clear(); hold(d.position(), windup + SealGeometry.SHARD_FLIGHT);
                e.castFrom = SealGeometry.chest(d);
                for (Vec3 mark : e.marks) warning(move, e.castFrom, mark.add(0, -.9, 0), SealGeometry.SHARD_RADIUS, 0);
                sound(d.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 6, .6F);
                sound(d.position(), SoundEvents.ENDER_DRAGON_GROWL, 5, 1.25F);
            }
            case HARPOON -> {
                ServerPlayer p = below().stream().filter(this::outOfReach).min(Comparator.comparingDouble(q -> q.distanceToSqr(d))).orElse(null);
                if (p == null) p = farthest();
                if (p == null || p.distanceTo(d) > SealGeometry.HARPOON_REACH) return false;
                Vec3 head = d.head.getBoundingBox().getCenter(), end = p.getEyePosition().add(p.getEyePosition().subtract(head).normalize().scale(3));
                if (!EndMoves.seen(e.level, head, p.getEyePosition())) return false;
                prey = harpooned = p; e.castFrom = head; e.target = end; e.marks.add(end);
                if (airborne()) { legs.clear(); hold(d.position(), windup + 6); }
                else twist(SealGeometry.yaw(p.position().subtract(d.position())), windup / 2);
                warning(move, head, end, SealGeometry.HARPOON_RADIUS, 0);
                sound(d.position(), SoundEvents.TRIDENT_RETURN, 5, .5F);
            }
            case DESCENT -> {
                ServerPlayer p = pick(); if (p == null) return false;
                spot = groundAt(island(p.position())); dir = approach(spot);
                Vec3 over = spot.subtract(dir.scale(10)).add(0, 14, 0);
                legs.clear(); legs.add(toward(over, dir, windup, true));
                e.marks.add(spot.add(0, .9, 0)); e.target = spot; e.castFrom = over;
                warning(move, spot, spot, SealGeometry.LAND_RADIUS, 0);
                sound(d.position(), SoundEvents.ENDER_DRAGON_GROWL, 6, .6F);
            }
            case BITE -> {
                Vec3 body = d.position(); dir = SealGeometry.forward(d.getYRot());
                ServerPlayer p = preyWithin(SealGeometry.BITE_REACH);
                if (p != null) { dir = approach(p.position()); twist(SealGeometry.yaw(dir), Math.min(windup / 2, 6)); }
                Vec3 a = body.add(dir.scale(SealGeometry.BITE_FROM)), b = body.add(dir.scale(SealGeometry.BITE_REACH));
                e.marks.add(b.add(0, .9, 0)); e.castFrom = a; e.target = b; spot = body;
                warning(move, a, b, 1, 0);
                sound(body, SoundEvents.ENDER_DRAGON_GROWL, 3, 1.5F);
            }
            case TAIL -> {
                Vec3 body = d.position(); dir = SealGeometry.forward(d.getYRot()).scale(-1); spot = body;
                e.marks.add(body.add(dir.scale(SealGeometry.TAIL_RADIUS * .6)).add(0, .9, 0)); e.castFrom = body; e.target = body.add(dir.scale(SealGeometry.TAIL_RADIUS));
                warning(move, body, e.target, 1, 0); twist(d.getYRot() - 24, windup);
                sound(body, SoundEvents.ENDER_DRAGON_FLAP, 4, .55F);
            }
            case BUFFET -> {
                Vec3 body = d.position(); spot = body; e.castFrom = groundAt(body); e.target = e.castFrom; e.marks.add(body.add(0, .9, 0));
                warning(move, e.castFrom, e.castFrom, 1, 0); twist(d.getYRot(), windup);
                sound(body, SoundEvents.ENDER_DRAGON_FLAP, 5, .65F);
            }
            case SCORCH -> {
                Vec3 body = d.position(); dir = SealGeometry.forward(d.getYRot());
                ServerPlayer p = preyWithin(SealGeometry.SCORCH_RADIUS);
                if (p != null) { dir = approach(p.position()); twist(SealGeometry.yaw(dir), Math.min(windup / 2, 8)); }
                spot = body;
                e.marks.add(body.add(dir.scale(SealGeometry.SCORCH_RADIUS * .6)).add(0, .9, 0)); e.castFrom = d.head.getBoundingBox().getCenter(); e.target = body.add(dir.scale(SealGeometry.SCORCH_RADIUS));
                warning(move, body, e.target, 1, 0);
                sound(body, SoundEvents.ENDER_DRAGON_GROWL, 5, 1.1F);
            }
            case RUSH -> {
                Vec3 body = d.position();
                ServerPlayer p = prey = rushTarget(); laneEnd = p == null ? null : lane(p);
                if (laneEnd == null) return false;
                dir = laneEnd.subtract(body).multiply(1, 0, 1).normalize(); spot = body; e.castFrom = body.add(dir.scale(2)); e.target = laneEnd; e.marks.add(laneEnd.add(0, .9, 0));
                warning(move, e.castFrom, laneEnd, 1, 0); twist(SealGeometry.yaw(dir), Math.max(1, windup - 8));
                sound(body, SoundEvents.ENDER_DRAGON_GROWL, 6, .8F); sound(body, SoundEvents.RAVAGER_ROAR, 4, .6F);
            }
            case ROAR, TAKEOFF -> {
                Vec3 body = d.position(); spot = body; e.castFrom = body; e.target = body; e.marks.add(body.add(0, .9, 0));
                warning(move, groundAt(body), groundAt(body), move == Move.ROAR ? SealGeometry.ROAR_RADIUS : SealGeometry.TAKEOFF_RADIUS, 0); twist(d.getYRot(), windup);
                sound(body, move == Move.ROAR ? SoundEvents.ENDER_DRAGON_AMBIENT : SoundEvents.ENDER_DRAGON_FLAP, 5, move == Move.ROAR ? .5F : .8F);
            }
            case LEAP -> {
                ServerPlayer p = prey = farthest();
                if (p == null || flat(p) < SealGeometry.LEAP_MIN || outOfReach(p)) return false;
                Vec3 body = d.position(), toward = p.position().subtract(body).multiply(1, 0, 1).normalize();
                Vec3 at = groundAt(p.position().subtract(toward.scale(SealGeometry.LEAP_SHORT)));
                if (!solid(at.x, at.z)) return false;
                spot = at; dir = toward; e.castFrom = body; e.target = at; e.marks.add(at.add(0, .9, 0));
                warning(move, at, at, SealGeometry.LEAP_RADIUS, 0); twist(SealGeometry.yaw(toward), windup);
                sound(body, SoundEvents.RAVAGER_ROAR, 5, .5F);
            }
            case BROOD -> {
                Vec3 mouth = d.head.getBoundingBox().getCenter();
                if (!brood.ready() || !brood.plan(mouth, windup)) return false;
                spot = d.position(); e.castFrom = mouth; e.target = mouth;
                if (airborne()) { legs.clear(); hold(d.position(), windup + SealGeometry.SPEW_TICKS); }
                else { ServerPlayer p = nearest(64); if (p != null) twist(SealGeometry.yaw(p.position().subtract(d.position())), Math.max(1, windup / 2)); }
                sound(d.position(), SoundEvents.PHANTOM_AMBIENT, 6, .45F); sound(d.position(), SoundEvents.ENDER_DRAGON_GROWL, 6, 1.35F);
            }
            case GALE -> {
                Vec3 body = d.position(); dir = SealGeometry.forward(d.getYRot());
                ServerPlayer p = preyWithin(SealGeometry.GALE_RADIUS);
                if (p != null) { dir = approach(p.position()); twist(SealGeometry.yaw(dir), Math.min(windup / 2, 8)); }
                spot = body; e.castFrom = body; e.target = body.add(dir.scale(SealGeometry.GALE_RADIUS));
                e.marks.add(body.add(dir.scale(SealGeometry.GALE_RADIUS * .5)).add(0, .9, 0));
                warning(move, body, e.target, 1, 0);
                sound(body, SoundEvents.BREEZE_WHIRL, 6, .5F); sound(body, SoundEvents.ENDER_DRAGON_FLAP, 5, .5F);
            }
            case SNATCH -> {
                ServerPlayer p = pick(); if (p == null || outOfReach(p)) return false;
                spot = groundAt(p.position());
                dir = clear(spot, approach(spot), SealGeometry.SNATCH_RUN, SealGeometry.SNATCH_RISE, SealGeometry.SNATCH_CLIMB);
                Vec3 start = spot.subtract(dir.scale(SealGeometry.SNATCH_RUN)).add(0, SealGeometry.SNATCH_RISE, 0);
                legs.clear(); legs.add(toward(start, dir, windup, false));
                snatchTarget = p; e.marks.add(spot.add(0, .9, 0)); e.target = spot; e.castFrom = start;
                warning(move, spot.subtract(dir.scale(SealGeometry.SNATCH_STRIP)), spot.add(dir.scale(2)), 1, 0);
                sound(d.position(), SoundEvents.PHANTOM_SWOOP, 6, .5F); sound(d.position(), SoundEvents.ENDER_DRAGON_GROWL, 5, 1.6F);
            }
            case MAELSTROM -> {
                var people = fighters(); if (people.isEmpty()) return false;
                Vec3 sum = Vec3.ZERO; for (ServerPlayer p : people) sum = sum.add(p.position());
                Vec3 centre = groundAt(island(sum.scale(1D / people.size())));
                spot = centre; e.castFrom = centre; e.target = centre;
                maelGap = Math.floorMod(turn * 5 + e.clock / 7, SealGeometry.MAEL_SEATS);
                maelStart = Math.atan2(d.getZ() - centre.z, d.getX() - centre.x);
                for (int k = 0; k < SealGeometry.MAEL_SEATS; k++) {
                    if (maelGap(k)) continue;
                    Vec3 seat = maelSeat(k);
                    e.marks.add(seat.add(0, .9, 0));
                    mark(move, seat, seat, SealGeometry.POOL_RADIUS, windup + Math.round(SealGeometry.MAEL_CIRCLE * (k + .5F) / SealGeometry.MAEL_SEATS));
                }
                mark(move, centre, centre, SealGeometry.MAEL_INNER, windup + SealGeometry.MAEL_CIRCLE + SealGeometry.MAEL_BURST);
                legs.clear(); legs.add(toward(maelRing(maelStart), maelTangent(maelStart), windup, true));
                sound(d.position(), SoundEvents.ENDER_DRAGON_GROWL, 7, .7F); sound(d.position(), SoundEvents.BREEZE_CHARGE, 6, .5F);
            }
            case UNMAKING -> {
                if (fighters().isEmpty()) return false;
                Vec3 centre = EndGeometry.center(e.data.floor), high = centre.add(0, SealGeometry.UNMAKING_HEIGHT, 0);
                e.grounded = 0;
                way = Math.floorMod(casts(move), 2) == 0 ? 1 : -1;
                laid = farthestRound(centre);
                Vec3 toward = around(laid);
                legs.clear(); legs.add(toward(high, approach(high), 30, true));
                Leg draws = new Leg(high, high, high, high, Math.max(1, windup - 30) + 2, true, false, false);
                draws.step = (prev, now) -> turn(SealGeometry.yaw(toward), 9);
                legs.add(draws);
                burned.clear(); spot = centre;
                e.castFrom = high.add(toward.scale(5)).add(0, 1, 0); e.target = groundAt(centre.add(toward.scale(20)));
                SetPiecePayload.sendSeeded(e.level, Piece.END_SEAL_CURTAIN, e.castFrom, e.target, way > 0 ? 1 : 2, d, 0, windup);
                sound(d.position(), SoundEvents.ENDER_DRAGON_GROWL, 8, .45F);
                sound(d.position(), SoundEvents.BEACON_POWER_SELECT, 6, .5F);
                tell("unmaking");
            }
            case SWEEP -> {
                Vec3 body = d.position();
                ServerPlayer p = nearest(SealGeometry.SWEEP_REACH + 6);
                if (p == null) return false;
                // The chain it tears off is the one that lies furthest round from whoever is nearest: the first pass takes its time to reach them.
                Vec3 to = approach(p.position());
                torn = -1;
                double most = -2;
                for (int i = 0; i < 4; i++) {
                    if (knots[i] == null || knots[i].isRemoved() || knots[i].state() != SealView.WARDING) continue;
                    Vec3 at = knotAt(i).subtract(body).multiply(1, 0, 1);
                    double away = at.length() < 6 ? -1.5 : -at.normalize().dot(to);
                    if (away > most) { most = away; torn = i; laid = Math.atan2(at.z, at.x); }
                }
                if (torn < 0) return false;
                way = Math.floorMod(casts(move), 2) == 0 ? 1 : -1;
                spot = body; e.castFrom = body; e.target = knotAt(torn); e.marks.add(body.add(0, .9, 0));
                twist(SealGeometry.yaw(around(laid)), Math.max(1, windup * 2 / 3));
                SetPiecePayload.sendSeeded(e.level, Piece.END_SEAL_SWEEP, body, e.target, way > 0 ? 1 : 2, d, 0, windup | torn << 10);
                sound(body, SoundEvents.CHAIN_BREAK, 6, .45F); sound(body, SoundEvents.ENDER_DRAGON_GROWL, 6, .65F);
                tell("sweep");
            }
            case UNDERTOW -> {
                ServerPlayer p = pick(); if (p == null) return false;
                Vec3 away = approach(p.position()).scale(-1), at = null;
                for (double turn : new double[]{0, .6, -.6, 1.2, -1.2, 2, -2, 3}) {
                    Vec3 there = groundAt(island(p.position().add(away.yRot((float) turn).scale(17))));
                    if (solid(there.x, there.z) && there.distanceTo(p.position()) > 9 && EndMoves.seen(e.level, there.add(0, 20, 0), there.add(0, 1, 0))) { at = there; break; }
                }
                if (at == null) return false;
                chased = p; spot = at; dir = approach(at); lure = at;
                Vec3 over = at.subtract(dir.scale(7)).add(0, 21, 0);
                legs.clear(); legs.add(toward(over, dir, windup, true));
                e.marks.add(at.add(0, .9, 0)); e.target = at; e.castFrom = over;
                warning(move, at, at, SealGeometry.UNDER_ENTRY, 0);
                sound(d.position(), SoundEvents.ENDER_DRAGON_GROWL, 7, .5F);
                tell("undertow");
            }
        }
        return true;
    }
    /** The way {@code angle} points along the ground. */
    static Vec3 around(double angle) { return new Vec3(Math.cos(angle), 0, Math.sin(angle)); }
    /** Where round {@code centre} The Unmaking starts: just behind a fighter, so that whoever it comes to first has the longest wait there is. */
    private double farthestRound(Vec3 centre) {
        double best = 0, most = -1;
        for (ServerPlayer p : fighters()) {
            double from = Math.atan2(p.getZ() - centre.z, p.getX() - centre.x) + way * .45, wait = Mth.TWO_PI;
            for (ServerPlayer q : fighters()) wait = Math.min(wait, round(from, Math.atan2(q.getZ() - centre.z, q.getX() - centre.x)));
            if (wait > most) { most = wait; best = from; }
        }
        return best;
    }
    /** How far it is from angle {@code from} to {@code to}, going round {@link #way}: 0 to a whole turn. */
    private double round(double from, double to) { double turn = (to - from) * way % Mth.TWO_PI; return turn < 0 ? turn + Mth.TWO_PI : turn; }
    /** A warning on the ground or in the air, filling over this cast's windup plus the move's travel. */
    private void warning(Move move, Vec3 origin, Vec3 target, float scale, int role) {
        if (role == 0) mark(move, origin, target, scale, windup + SealGeometry.travel(move));
        else SetPiecePayload.sendSeeded(e.level, Piece.END_SEAL_WARNING, origin, target, scale, dragon(), 0, seed(move, role, windup + SealGeometry.travel(move)));
    }
    /** The ground {@code move} will take, {@code ticks} from now: drawn for the players, and told to whoever fights beside them (combat/Telegraphs: Peter and Claire step out of it). */
    private void mark(Move move, Vec3 origin, Vec3 target, float scale, int ticks) {
        SetPiecePayload.sendSeeded(e.level, Piece.END_SEAL_WARNING, origin, target, scale, dragon(), 0, seed(move, 0, ticks));
        switch (move) {
            case RIFTDIVE -> { Telegraphs.lane(e.level, origin, target, SealGeometry.DIVE_RADIUS, ticks); Telegraphs.circle(e.level, spot, SealGeometry.DIVE_IMPACT, ticks); }
            case BREATH -> Telegraphs.lane(e.level, origin, target, SealGeometry.RUN_RADIUS, ticks);
            case RUSH -> Telegraphs.lane(e.level, origin, target, SealGeometry.RUSH_RADIUS, ticks);
            case BITE -> Telegraphs.lane(e.level, origin, target, SealGeometry.BITE_RADIUS, ticks);
            case SWOOP -> Telegraphs.lane(e.level, origin, target, SpireGeometry.SWOOP_RADIUS, ticks);
            case SNATCH -> Telegraphs.lane(e.level, origin, target, SealGeometry.SNATCH_RADIUS, ticks);
            case HARPOON -> Telegraphs.lane(e.level, origin, target, SealGeometry.HARPOON_RADIUS, ticks);
            case TAIL -> sector(origin, SealGeometry.TAIL_RADIUS, SealGeometry.TAIL_HALF, ticks);
            case SCORCH -> sector(origin, SealGeometry.SCORCH_RADIUS, SealGeometry.SCORCH_HALF, ticks);
            case GALE -> sector(origin, SealGeometry.GALE_RADIUS, SealGeometry.GALE_HALF, ticks);
            // Its wave goes under a jump, and out as far as anyone could step.
            case BUFFET -> {}
            default -> { if (move == Move.UNDERTOW && !origin.equals(target)) Telegraphs.lane(e.level, origin, target, scale, ticks); else Telegraphs.circle(e.level, target, scale, ticks); }
        }
    }
    private void sector(Vec3 body, double reach, float half, int ticks) {
        Vec3 way = dir;
        Telegraphs.area(e.level, body, reach, p -> Math.abs(p.y - body.y) < 5 && EndGeometry.inSector(body, way, reach + 1, half, p), ticks);
    }
    // ---- Breath Maelstrom's ring ----
    boolean maelGap(int seat) { return Math.floorMod(seat - maelGap, SealGeometry.MAEL_SEATS) < SealGeometry.MAEL_GAP; }
    private double maelAngle(int seat) { return maelStart + seat * Mth.TWO_PI / SealGeometry.MAEL_SEATS; }
    Vec3 maelSeat(int seat) { double a = maelAngle(seat); return groundAt(spot.add(Math.cos(a) * SealGeometry.MAEL_RADIUS, 0, Math.sin(a) * SealGeometry.MAEL_RADIUS)); }
    private Vec3 maelRing(double a) { return spot.add(Math.cos(a) * SealGeometry.MAEL_RADIUS, SealGeometry.MAEL_ALT, Math.sin(a) * SealGeometry.MAEL_RADIUS); }
    private static Vec3 maelTangent(double a) { return new Vec3(-Math.sin(a), 0, Math.cos(a)); }

    /** A seal warning's seed: the move, a role (0 the warning, 1 the landing flash) and the ticks its fill runs. */
    public static int seed(Move move, int role, int fill) { return move.ordinal() | (role & 1) << 5 | Math.clamp(fill, 0, 1023) << 6; }
    public static Move seedMove(int seed) { return Move.byId(seed & 31); }
    public static int seedRole(int seed) { return (seed >>> 5) & 1; }
    public static int seedFill(int seed) { return seed >>> 6; }
    private int picks;
    private ServerPlayer pick() { var people = below(); return prey = people.isEmpty() ? null : people.get(Math.floorMod(picks++, people.size())); }

    /** Lands each move: the strike, then its end pose and window. */
    private void land(Move move) {
        EnderDragon d = dragon();
        int phase = phase();
        switch (move) {
            case RIFTDIVE -> dive();
            case SWOOP -> swoop();
            case BREATH -> run();
            case STARFALL -> {
                Vec3 from = SealGeometry.chest(d);
                for (Vec3 mark : e.marks) shard(from, mark.add(0, -.6, 0), SealGeometry.SHARD_FLIGHT);
                sound(from, SoundEvents.ENDER_DRAGON_SHOOT, 6, .8F); sound(from, SoundEvents.AMETHYST_CLUSTER_BREAK, 6, .6F);
            }
            case HARPOON -> {
                ServerPlayer p = harpooned; harpooned = null;
                if (p != null && fighters().contains(p) && EndGeometry.segmentDistance(e.castFrom, e.target, p.position().add(0, .9, 0)) < SealGeometry.HARPOON_RADIUS + .6
                        && EndMoves.seen(e.level, e.castFrom, p.getEyePosition()) && hit(p, move, damage(move))) {
                    Vec3 down = groundAt(p.position().lerp(d.position(), .35)).subtract(p.position());
                    p.setDeltaMovement(down.normalize().scale(1.6).add(0, -.4, 0)); p.hurtMarked = true;
                }
                SetPiecePayload.sendSeeded(e.level, Piece.END_SEAL_WARNING, e.castFrom, e.target, SealGeometry.HARPOON_RADIUS, d, 0, seed(move, 1, 0));
                sound(d.position(), SoundEvents.TRIDENT_THROW.value(), 5, .5F);
            }
            case DESCENT -> {
                Vec3 from = d.position();
                Leg drop = new Leg(from, from.add(dir.scale(4)), spot.add(0, 6, 0), spot, SealGeometry.LAND_DROP, true, false, false);
                drop.end = this::touchdown; legs.clear(); legs.add(drop);
            }
            case BITE -> {
                Vec3 body = d.position(); Vec3 a = e.castFrom, b = e.target;
                for (ServerPlayer p : fighters())
                    if (EndGeometry.stripDistance(a, b, p.position()) < SealGeometry.BITE_RADIUS && p.getY() > body.y - 1.5 && p.getY() < body.y + 4 && hit(p, move, damage(move)))
                        push(p, dir.scale(1.1).add(0, .4, 0));
                Leg lunge = new Leg(body, body, body.add(dir.scale(3)), body.add(dir.scale(3)), 3, true, false, false),
                        back = new Leg(body.add(dir.scale(3)), body.add(dir.scale(3)), body, body, 6, true, false, false);
                legs.add(lunge); legs.add(back);
                sound(body, SoundEvents.EVOKER_FANGS_ATTACK, 3, .5F); sound(body, SoundEvents.ENDER_DRAGON_HURT, 3, 1.4F);
                CameraShakePayload.sendAround(e.level, body, 40, .12F, 8);
            }
            case TAIL -> {
                Vec3 body = spot;
                for (ServerPlayer p : fighters())
                    if (Math.abs(p.getY() - body.y) < 5 && EndGeometry.inSector(body, dir, SealGeometry.TAIL_RADIUS, SealGeometry.TAIL_HALF, p.position()) && hit(p, move, damage(move)))
                        push(p, p.position().subtract(body).multiply(1, 0, 1).normalize().scale(1.6).add(0, .5, 0));
                twists.clear(); float yaw = SealGeometry.yaw(dir.scale(-1)); twists.add(new float[]{yaw + 70, 4}); twists.add(new float[]{yaw, 10});
 sound(body, SoundEvents.PLAYER_ATTACK_SWEEP, 4, .45F); sound(body, SoundEvents.ENDER_DRAGON_FLAP, 4, 1.3F);
                CameraShakePayload.sendAround(e.level, body, 48, .18F, 10);
            }
            case BUFFET -> {
                rings.add(new Ring(e.castFrom, damage(move), SealGeometry.BUFFET_REACH));
                SetPiecePayload.sendSeeded(e.level, Piece.END_BATTLE_WAVE, e.castFrom, e.castFrom, 1, null, 0, 0);

                sound(d.position(), SoundEvents.ENDER_DRAGON_FLAP, 6, .5F); CameraShakePayload.sendAround(e.level, d.position(), 60, .22F, 12);
            }
            case SCORCH -> {
                Vec3 body = spot, mouth = d.head.getBoundingBox().getCenter();
                for (ServerPlayer p : fighters())
                    if (Math.abs(p.getY() - body.y) < 6 && EndGeometry.inSector(body, dir, SealGeometry.SCORCH_RADIUS, SealGeometry.SCORCH_HALF, p.position()) && hit(p, move, damage(move)))
                        brand(p);
                for (double r : new double[]{6.5, 12}) for (int s = -1; s <= 1; s += 2) pool(groundAt(body.add(dir.yRot((float) (s * SealGeometry.SCORCH_HALF * .5)).scale(r))), false);
 sound(body, SoundEvents.ENDER_DRAGON_SHOOT, 5, .7F);
            }
            case RUSH -> { if (laneEnd != null) rush(laneEnd); laneEnd = null; }
            case ROAR -> {
                Vec3 body = spot;
                for (ServerPlayer p : fighters())
                    if (Math.abs(p.getY() - body.y) < 8 && p.position().multiply(1, 0, 1).distanceTo(body.multiply(1, 0, 1)) < SealGeometry.ROAR_RADIUS && hit(p, move, damage(move))) {
                        push(p, away(p, body).scale(1.8).add(0, .55, 0)); p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1));
                    }
 sound(body, SoundEvents.ENDER_DRAGON_GROWL, 8, .5F);
                CameraShakePayload.sendAround(e.level, body, 120, .4F, 24);
            }
            case LEAP -> leap();
            case TAKEOFF -> {
                Vec3 body = spot;
                for (ServerPlayer p : fighters())
                    if (Math.abs(p.getY() - body.y) < 5 && p.position().multiply(1, 0, 1).distanceTo(body.multiply(1, 0, 1)) < SealGeometry.TAKEOFF_RADIUS && hit(p, move, damage(move)))
                        push(p, away(p, body).scale(1.4).add(0, .7, 0));

                e.grounded = 0; quiet = 0; airChains = 0; exhausted = false;
                Vec3 f = SealGeometry.forward(d.getYRot());
                legs.add(new Leg(body, body.add(0, 8, 0), body.add(f.scale(6)).add(0, 18, 0), body.add(f.scale(16)).add(0, 24, 0), 24, true, true, false));
                sound(body, SoundEvents.ENDER_DRAGON_FLAP, 6, .6F); CameraShakePayload.sendAround(e.level, body, 60, .2F, 12);
            }
            case UNMAKING -> unmaking();
            case SWEEP -> sweep();
            case UNDERTOW -> undertow();
            case BROOD -> brood.spew(d.head.getBoundingBox().getCenter());
            case GALE -> {
                Vec3 body = spot, chest = SealGeometry.chest(d);
                blown.clear();
                Leg gust = new Leg(body, body, body, body, SealGeometry.GALE_TICKS, true, false, false);
                gust.step = (prev, now) -> gale(gust.age, body, chest);
                legs.clear(); legs.add(gust);
            }
            case SNATCH -> snatch();
            case MAELSTROM -> maelstrom();
        }
    }
    /** One of its shards, to land {@code flight} ticks from now; a power that turns shots can send it back. */
    private void shard(Vec3 from, Vec3 to, int flight) { shard(from, to, flight, 1); }
    private EndBolt shard(Vec3 from, Vec3 to, int flight, float share) {
        EndBolt bolt = com.jayptucker.heroesevolved.registry.ModEntities.END_BOLT.get().create(e.level);
        if (bolt == null) return null;
        bolt.setOwner(dragon()); bolt.setPos(from); bolt.setDeltaMovement(to.subtract(from).scale(1D / flight)); bolt.accelerationPower = 0;
        bolt.shard(damage(Move.STARFALL) * share); e.level.addFreshEntity(bolt); e.bolts.add(bolt);
        return bolt;
    }

    // ---- Chain Sweep ----
    /** Swings the chain in its jaws all the way round, low; then, after a wait, all the way back at the height of a head. */
    private void sweep() {
        EnderDragon d = dragon();
        Vec3 body = spot;
        Leg swing = new Leg(body, body, body, body, SealGeometry.SWEEP_ALL, true, false, false);
        int back = SealGeometry.SWEEP_TURN + SealGeometry.SWEEP_LAG;
        swing.step = (prev, now) -> {
            int t = swing.age;
            float yaw = SealGeometry.yaw(around(SealGeometry.chain(laid, way, t, 0)));
            d.setYRot(yaw); d.setYHeadRot(yaw); d.yBodyRot = yaw;
            if (t == 1 || t == SealGeometry.SWEEP_TURN + SealGeometry.SWEEP_PAUSE) {
                sound(body, SoundEvents.PLAYER_ATTACK_SWEEP, 6, t == 1 ? .35F : .5F); sound(body, SoundEvents.CHAIN_FALL, 6, .5F);
                CameraShakePayload.sendAround(e.level, body, 60, .15F, 20);
            }
            if (t == back + 1) struck.clear();
            if (t % 5 == 0) { Vec3 end = body.add(around(SealGeometry.chain(laid, way, t, SealGeometry.SWEEP_REACH)).scale(SealGeometry.SWEEP_REACH * .8)); sound(end, SoundEvents.CHAIN_STEP, 3, .4F); }
            for (ServerPlayer p : fighters()) {
                if (struck.contains(p.getUUID()) || !swept(p, body, t)) continue;
                struck.add(p.getUUID());
                if (!hit(p, Move.SWEEP, damage(Move.SWEEP))) continue;
                int going = t <= back ? way : -way;
                Vec3 out = away(p, body);
                push(p, new Vec3(-out.z, 0, out.x).scale(1.15 * going).add(out.scale(.25)).add(0, .38, 0));
                sound(p.position(), SoundEvents.CHAIN_HIT, 3, .6F);
            }
        };
        swing.end = () -> playing = null;
        legs.clear(); twists.clear(); legs.add(swing);
    }
    /** Whether the chain goes through where {@code p} is in the tick up to {@code t}. */
    boolean swept(ServerPlayer p, Vec3 body, int t) {
        Vec3 to = p.position().subtract(body);
        double r = to.horizontalDistance();
        if (r < SealGeometry.SWEEP_HOLE || r > SealGeometry.SWEEP_REACH + .5 || Math.abs(to.y) > 6) return false;
        double from = SealGeometry.chain(laid, way, t - 1, r), now = SealGeometry.chain(laid, way, t, r), moved = now - from;
        if (moved == 0) return false;
        double ahead = (Math.atan2(to.z, to.x) - from) * Math.signum(moved) % Mth.TWO_PI, wide = .35 / r;
        if (ahead < 0) ahead += Mth.TWO_PI;
        if (ahead > Math.abs(moved) + wide && ahead < Mth.TWO_PI - wide) return false;
        double feet = p.getY() - ground(p.getX(), p.getZ());
        if (t <= SealGeometry.SWEEP_TURN + SealGeometry.SWEEP_LAG) return feet < SealGeometry.SWEEP_LOW;
        return feet + p.getBbHeight() > SealGeometry.SWEEP_HIGH && feet < SealGeometry.SWEEP_TOP;
    }

    // ---- Undertow ----
    /** Head first into the ground, along under it after someone, and up through it where it was fixed to come. */
    private void undertow() {
        EnderDragon d = dragon();
        Vec3 from = d.position(), entry = spot, deep = entry.add(0, -SealGeometry.UNDER_DEPTH, 0);
        Leg in = new Leg(from, from.add(dir.scale(5)).add(0, 1, 0), entry.add(0, 9, 0), entry, SealGeometry.UNDER_PLUNGE, true, true, true);
        in.end = () -> {
            under = true;
            for (ServerPlayer p : fighters())
                if (p.position().subtract(entry).horizontalDistance() < SealGeometry.UNDER_ENTRY && Math.abs(p.getY() - entry.y) < 4 && hit(p, Move.UNDERTOW, damage(Move.UNDERTOW) * .8F))
                    push(p, away(p, entry).scale(1.3).add(0, .5, 0));
            impact(entry, SealGeometry.UNDER_ENTRY);
        };
        Leg sink = new Leg(entry, entry, deep, deep, SealGeometry.UNDER_SINK, true, false, false);
        Leg run = new Leg(deep, deep, deep, deep, SealGeometry.UNDER_RUN, true, false, false);
        run.step = (prev, now) -> {
            Vec3 was = lure;
            int left = SealGeometry.UNDER_RUN - run.age;
            if (left > SealGeometry.UNDER_FIX) {
                ServerPlayer p = chased != null && fighters().contains(chased) ? chased : nearest(80);
                if (p != null) {
                    Vec3 to = p.position().subtract(lure).multiply(1, 0, 1);
                    double far = to.length(), step = Math.min(far, SealGeometry.UNDER_SPEED);
                    Vec3 next = far < .01 ? lure : groundAt(island(lure.add(to.scale(step / far))));
                    if (solid(next.x, next.z)) lure = next;
                }
            } else if (left == SealGeometry.UNDER_FIX) fixed();
            d.setPos(lure.add(0, -SealGeometry.UNDER_DEPTH, 0));
            if (run.age % 3 == 1) SetPiecePayload.sendSeeded(e.level, Piece.END_SEAL_UNDER, was, lure, 1, d, 0, run.age);
            if (run.age % 6 == 0) { sound(lure, SoundEvents.WARDEN_DIG, 3, .5F); CameraShakePayload.sendAround(e.level, lure, 24, .12F, 6); }
        };
        run.end = () -> {
            Vec3 at = lure, low = at.add(0, -SealGeometry.UNDER_DEPTH, 0), high = at.add(0, SealGeometry.UNDER_RISE, 0);
            Leg up = new Leg(low, low.add(0, 12, 0), at.add(0, 8, 0), high, SealGeometry.UNDER_UP, true, false, false);
            up.step = (prev, now) -> {
                if (!under || up.age < SealGeometry.UNDER_BREAKS) return;
                under = false;
                for (ServerPlayer p : fighters())
                    if (p.position().subtract(at).horizontalDistance() < SealGeometry.UNDER_RADIUS && Math.abs(p.getY() - at.y) < 8 && hit(p, Move.UNDERTOW, damage(Move.UNDERTOW) * 1.15F))
                        push(p, away(p, at).scale(.7).add(0, 1.15, 0));
                impact(at, SealGeometry.UNDER_RADIUS + 1);
                sound(at, SoundEvents.ENDER_DRAGON_GROWL, 8, .8F);
            };
            Vec3 out = SealGeometry.forward(d.getYRot());
            Leg off = new Leg(high, high.add(0, 7, 0), high.add(out.scale(9)).add(0, 8, 0), high.add(out.scale(20)).add(0, 5, 0), SealGeometry.UNDER_OUT, true, true, false);
            off.end = () -> { playing = null; endFeed(); };
            legs.addFirst(off); legs.addFirst(up);
        };
        legs.clear(); legs.add(in); legs.add(sink); legs.add(run);
        sound(from, SoundEvents.PHANTOM_SWOOP, 7, .4F);
    }
    /** Where it comes up, and the lanes that open out from there: nothing about them changes after this. */
    private void fixed() {
        Vec3 at = lure;
        e.marks.clear(); e.marks.add(at.add(0, .9, 0)); e.target = at;
        int breaks = SealGeometry.UNDER_FIX + SealGeometry.UNDER_BREAKS;
        mark(Move.UNDERTOW, at, at, SealGeometry.UNDER_RADIUS, breaks);
        ServerPlayer near = chased != null && fighters().contains(chased) ? chased : nearest(80);
        Vec3 first = near == null || near.position().subtract(at).horizontalDistance() < 1 ? dir : near.position().subtract(at).multiply(1, 0, 1).normalize();
        for (int i = 0; i < SealGeometry.FISSURES; i++) {
            Vec3 way = first.yRot((float) (i * Math.PI * 2 / SealGeometry.FISSURES)), a = groundAt(at.add(way.scale(SealGeometry.UNDER_RADIUS - .5))), b = a;
            for (double r = SealGeometry.UNDER_RADIUS + 1; r <= SealGeometry.FISSURE_LONG; r++) {
                Vec3 next = at.add(way.scale(r));
                if (!solid(next.x, next.z) || Math.abs(ground(next.x, next.z) - b.y) > 2.5) break;
                b = groundAt(next);
            }
            if (b.distanceTo(a) < 3) continue;
            fissures.add(new Fissure(a, b, damage(Move.UNDERTOW) * .8F, e.clock + breaks + SealGeometry.FISSURE_LATE));
            mark(Move.UNDERTOW, a, b, SealGeometry.FISSURE_HALF, breaks + SealGeometry.FISSURE_LATE);
        }
        sound(at, SoundEvents.WARDEN_SONIC_CHARGE, 6, .6F);
    }
    private void tickFissures() {
        for (var it = fissures.iterator(); it.hasNext(); ) {
            Fissure f = it.next();
            if (e.clock < f.due) continue;
            it.remove();
            for (ServerPlayer p : fighters())
                if (EndGeometry.stripDistance(f.from, f.to, p.position()) < SealGeometry.FISSURE_HALF + .3 && p.getY() - ground(p.getX(), p.getZ()) < 3 && hit(p, Move.UNDERTOW, f.damage))
                    push(p, new Vec3(0, .85, 0));
            SetPiecePayload.sendSeeded(e.level, Piece.END_SEAL_FISSURE, f.from, f.to, SealGeometry.FISSURE_HALF, null, 0, 0);
            sound(f.from.lerp(f.to, .5), SoundEvents.GENERIC_EXPLODE.value(), 3, .8F);
        }
    }

    /** Wing Gale: three great beats into its cone; out of sight of its chest the wind misses you, and crouching halves it. */
    private void gale(int age, Vec3 body, Vec3 chest) {
        boolean beat = (age - 1) % SealGeometry.GALE_BEAT == 0;
        for (ServerPlayer p : fighters()) {
            if (Math.abs(p.getY() - body.y) > 8 || !EndGeometry.inSector(body, dir, SealGeometry.GALE_RADIUS, SealGeometry.GALE_HALF, p.position())) continue;
            if (!EndMoves.seen(e.level, chest, p.getEyePosition())) continue;
            double scale = p.isShiftKeyDown() ? .5 : 1;
            double steady = SealGeometry.GALE_PUSH * (p.onGround() ? 1 : SealGeometry.GALE_AIR);
            Vec3 out = away(p, body).scale((steady + (beat ? SealGeometry.GALE_SHOVE : 0)) * scale).add(0, beat ? .12 : 0, 0);
            // A push their own client adds to their steps, so they can lean into it: a velocity packet a tick would
            // replace their steps, and added to the server's stale copy of their velocity it piled up into a launch.
            com.jayptucker.heroesevolved.network.ImpulsePayload.push(p, out);
            blown.merge(p.getUUID(), out, Vec3::add);
            if (age == 1) hit(p, Move.GALE, damage(Move.GALE));
        }
        if (beat) {
            sound(body, SoundEvents.ENDER_DRAGON_FLAP, 7, .45F + .1F * (age / SealGeometry.GALE_BEAT));
            sound(body, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 5, .55F);
            CameraShakePayload.sendAround(e.level, body, 60, .2F, 8);
        }
    }
    /** Talon Snatch: a low skim along the lane; the first fighter its talons meet is carried up, then flung. */
    private void snatch() {
        EnderDragon d = dragon();
        Vec3 from = d.position(), past = spot.add(dir.scale(3)).add(0, SealGeometry.SNATCH_LOW, 0), up = spot.add(dir.scale(16)).add(0, SealGeometry.SNATCH_CLIMB, 0);
        Leg in = new Leg(from, from.add(dir.scale(8)).add(0, -4, 0), spot.subtract(dir.scale(10)).add(0, SealGeometry.SNATCH_LOW, 0), past, SealGeometry.SNATCH_APPROACH, true, true, false);
        Leg out = new Leg(past, past.add(dir.scale(6)), up.subtract(dir.scale(6)).add(0, -3, 0), up, SealGeometry.SNATCH_CARRY, true, true, false);
        in.step = (prev, now) -> {
            if (snatched == null) for (ServerPlayer p : fighters()) {
                if (struck.contains(p.getUUID())) continue;
                if (EndGeometry.segmentDistance(prev.add(0, -1.2, 0), now.add(0, -1.2, 0), p.position().add(0, .9, 0)) < SealGeometry.SNATCH_RADIUS) {
                    struck.add(p.getUUID());
                    if (hit(p, Move.SNATCH, damage(Move.SNATCH)) && p.isAlive()) {
                        snatched = p;
                        seat(p, now);
                        sound(p.position(), SoundEvents.PHANTOM_BITE, 5, .5F); sound(p.position(), SoundEvents.ENDER_DRAGON_HURT, 4, 1.6F);
                        CameraShakePayload.sendAround(e.level, p.position(), 30, .3F, 10);
                        break;
                    }
                }
            }
            carry(now);
        };
        out.step = (prev, now) -> carry(now);
        out.end = () -> {
            ServerPlayer p = snatched; snatched = null; snatchTarget = null;
            boolean seated = talons != null;
            letGo();
            if (p == null || !p.isAlive()) return;
            Vec3 throwing = dir.scale(SealGeometry.SNATCH_THROW).add(0, SealGeometry.SNATCH_FLING, 0);
            if (seated) { flung = p; fling = throwing; }
            else { p.setDeltaMovement(throwing); p.hurtMarked = true; }
            sound(p.position(), SoundEvents.ENDER_DRAGON_FLAP, 5, 1.2F);
        };
        legs.clear(); legs.add(in); legs.add(out);
        sound(from, SoundEvents.PHANTOM_SWOOP, 6, .45F);
    }
    /** Whoever Talon Snatch holds now, or null. */
    ServerPlayer snatched() { return snatched; }
    /**
     * The caught fighter rides a carry seat under the Dragon (Flight's, with its TALONS hold). Each client then places
     * them under the Dragon it draws and the carried camera follows it every frame (mixin/CarriedCameraMixin). Placed by
     * the server each tick instead, a real client was drawn up to twelve blocks from the talons it saw and its view
     * jumped six blocks in a frame (the multiplayer check, December 2026). If the seat can't be made (a FakePlayer won't
     * ride), the old carry below holds them by teleport.
     */
    private void seat(ServerPlayer p, Vec3 body) {
        EnderDragon d = dragon();
        var hold = com.jayptucker.heroesevolved.entity.CarryGeometry.Hold.TALONS;
        var seat = new com.jayptucker.heroesevolved.entity.CarryAnchorEntity(com.jayptucker.heroesevolved.registry.ModEntities.CARRY_ANCHOR.get(), e.level);
        seat.bind(d, p, hold);
        seat.setPos(body.add(0, -SealGeometry.SNATCH_HANG, 0));
        seat.setYRot(d.getYRot());
        if (!e.level.addFreshEntity(seat)) return;
        // NeoForge's FakePlayer (game tests, other mods' machines) refuses to ride: those keep the old carry.
        if (!seat.startRiding(d, true) || !p.startRiding(seat, true)) { seat.ejectPassengers(); seat.stopRiding(); seat.discard(); return; }
        talons = seat;
        caught = e.now();
        p.resetFallDistance();
    }
    /**
     * Whether its talons still grip {@code p} too hard to slip: for {@code SNATCH_GRIP} ticks from the catch. Without it,
     * anyone already crouching when caught (bracing against a Wing Gale) dropped off the next tick, never lifted.
     */
    boolean gripping(net.minecraft.world.entity.player.Player p) {
        return p == snatched && talons != null && p.getVehicle() == talons && e.now() - caught < SealGeometry.SNATCH_GRIP;
    }
    /** Lets go of the seat, if there is one: off it, and the seat gone. */
    private void letGo() {
        var seat = talons;
        talons = null;
        if (seat == null) return;
        seat.ejectPassengers();
        seat.stopRiding();
        seat.discard();
    }
    /** Lets {@code p} go now if the talons hold them (they logged out, or the fight is ending). */
    void release(ServerPlayer p) {
        if (snatched != p) return;
        snatched = null; snatchTarget = null;
        letGo();
    }
    /**
     * Whoever its talons hold rides under them. A rider who leaves the seat any other way (crouching, as vanilla's own
     * hint tells them, or a teleport) drops free. Without a seat they are put back under the talons each tick, still,
     * never falling or kicked for floating (WitherMoves' cage and SylarDrain's grip hold the same way); a velocity aimed
     * at the talons from where the server last heard the client was overshot by a real client by twenty blocks and more.
     */
    private void carry(Vec3 body) {
        ServerPlayer p = snatched;
        if (p == null) return;
        if (!p.isAlive() || !fighters().contains(p) || EndBattle.sheltered(p)) { snatched = null; letGo(); return; }
        Vec3 at = body.add(0, -SealGeometry.SNATCH_HANG, 0);
        if (talons != null) {
            if (p.getVehicle() != talons) { snatched = null; letGo(); return; }
            // Exact on the server (game tests step the fight faster than the level moves riders); clients place them
            // from the Dragon they draw.
            talons.setPos(at);
            p.setPos(at);
            p.resetFallDistance();
            return;
        }
        if (p.position().distanceToSqr(at) > .04) {
            p.teleportTo(p.serverLevel(), at.x, at.y, at.z, java.util.EnumSet.of(net.minecraft.world.entity.RelativeMovement.X_ROT, net.minecraft.world.entity.RelativeMovement.Y_ROT), 0, 0);
            // Some fake players (game tests, other mods) ignore teleports: put them there by hand.
            if (p.position().distanceToSqr(at) > .04) p.setPos(at);
        }
        p.setDeltaMovement(Vec3.ZERO); p.hurtMarked = true; p.fallDistance = 0;
        com.jayptucker.heroesevolved.ability.Airborne.moved(p);
    }
    /** Breath Maelstrom: one low circle breathing into each seat of its ring, the centre bursting after. */
    private void maelstrom() {
        int quarter = Math.max(1, SealGeometry.MAEL_CIRCLE / 4);
        double k = .5523 * SealGeometry.MAEL_RADIUS;
        maelSeat = 0;
        legs.clear();
        for (int q = 0; q < 4; q++) {
            double a0 = maelStart + q * Math.PI / 2, a1 = a0 + Math.PI / 2;
            Vec3 p0 = maelRing(a0), p3 = maelRing(a1);
            Leg arc = new Leg(p0, p0.add(maelTangent(a0).scale(k)), p3.subtract(maelTangent(a1).scale(k)), p3, quarter, true, true, false);
            arc.step = (prev, now) -> {
                double turned = Math.atan2(now.z - spot.z, now.x - spot.x) - maelStart, progress = ((turned % Mth.TWO_PI) + Mth.TWO_PI) % Mth.TWO_PI / Mth.TWO_PI;
                while (maelSeat < SealGeometry.MAEL_SEATS && (maelSeat + .5) / SealGeometry.MAEL_SEATS <= progress && progress < .985) breathe(maelSeat++);
            };
            if (q == 3) arc.end = () -> { while (maelSeat < SealGeometry.MAEL_SEATS) breathe(maelSeat++); };
            legs.add(arc);
        }
        // The burst is fixed now, so it lands as its disc fills even if the circle is cut short.
        bursts.add(new Burst(spot, SealGeometry.MAEL_INNER, damage(Move.MAELSTROM), e.clock + SealGeometry.MAEL_CIRCLE + SealGeometry.MAEL_BURST));
        sound(dragon().position(), SoundEvents.ENDER_DRAGON_SHOOT, 7, .55F);
    }
    private void breathe(int seat) { if (!maelGap(seat)) pool(maelSeat(seat), true); }
    private void tickBursts() {
        for (var it = bursts.iterator(); it.hasNext(); ) {
            Burst b = it.next();
            if (e.clock < b.due) continue;
            it.remove();
            for (ServerPlayer p : fighters())
                if (p.position().multiply(1, 0, 1).distanceTo(b.at.multiply(1, 0, 1)) < b.radius && Math.abs(p.getY() - b.at.y) < 6 && hit(p, Move.MAELSTROM, b.damage))
                    push(p, away(p, b.at).scale(1.2).add(0, .6, 0));

            SetPiecePayload.sendSeeded(e.level, Piece.END_BATTLE_IMPACT, b.at.add(0, .2, 0), b.at, b.radius, null, 0, 0);
            CameraShakePayload.sendAround(e.level, b.at, 120, .45F, 16);
            sound(b.at, SoundEvents.GENERIC_EXPLODE.value(), 5, .6F); sound(b.at, SoundEvents.ENDER_DRAGON_GROWL, 5, .9F);
        }
    }
    /** Bookkeeping after a move lands. */
    private void landed(Move move) {
        feint = false;
        rest = Math.max(rest, Crowd.rest(Math.round(move.rest * SealGeometry.restScale(phase())), fighters().size()) + SealGeometry.hold(move));
        if (feeding >= 0 && move != Move.UNMAKING && move != Move.LEAP && move != Move.BREATH && move != Move.RIFTDIVE && move != Move.MAELSTROM && move != Move.UNDERTOW) endFeed();
    }
    float damage(Move move) { return SealGeometry.damage(move, phase()); }

    private void dive() {
        EnderDragon d = dragon(); Vec3 from = d.position(), low = spot.add(0, 1.5, 0), out = spot.add(dir.scale(SealGeometry.DIVE_RUN)).add(0, SealGeometry.DIVE_EXIT, 0);
        Vec3 a = spot.subtract(dir.scale(SealGeometry.DIVE_STRIP)), b = spot.add(dir.scale(SealGeometry.DIVE_STRIP));
        Leg in = new Leg(from, from.add(dir.scale(12)).add(0, -3, 0), low.subtract(dir.scale(10)).add(0, 1, 0), low, SealGeometry.DIVE_APPROACH, true, true, false);
        Leg up = new Leg(low, low.add(dir.scale(10)), out.subtract(dir.scale(10)).add(0, -4, 0), out, SealGeometry.DIVE_PULLOUT, true, true, false);
        BiConsumer<Vec3, Vec3> sweep = (prev, now) -> {
            for (ServerPlayer p : fighters()) {
                if (struck.contains(p.getUUID())) continue;
                Vec3 body = p.position().add(0, .9, 0);
                if (EndGeometry.segmentDistance(prev.add(0, 1.5, 0), now.add(0, 1.5, 0), body) < SealGeometry.DIVE_RADIUS && EndGeometry.stripDistance(a, b, body) < SealGeometry.DIVE_RADIUS + .5) {
                    struck.add(p.getUUID());
                    if (hit(p, Move.RIFTDIVE, damage(Move.RIFTDIVE))) push(p, dir.scale(1.2).add(0, .6, 0));
                }
            }
        };
        in.step = sweep; up.step = sweep;
        in.end = () -> {
            for (ServerPlayer p : fighters())
                if (!struck.contains(p.getUUID()) && p.position().multiply(1, 0, 1).distanceTo(spot.multiply(1, 0, 1)) < SealGeometry.DIVE_IMPACT && Math.abs(p.getY() - spot.y) < 4) {
                    struck.add(p.getUUID());
                    if (hit(p, Move.RIFTDIVE, damage(Move.RIFTDIVE) * .85F)) push(p, away(p, spot).scale(1.3).add(0, .55, 0));
                }
            SetPiecePayload.sendSeeded(e.level, Piece.END_BATTLE_IMPACT, spot.add(0, .2, 0), spot, SealGeometry.DIVE_IMPACT, null, 0, 0);

            CameraShakePayload.sendAround(e.level, spot, 120, .42F, 18); sound(spot, SoundEvents.GENERIC_EXPLODE.value(), 4, .6F);
        };
        legs.clear(); legs.add(in); legs.add(up);
        sound(from, SoundEvents.ENDER_DRAGON_FLAP, 6, 1.3F);
    }
    /** Spire Swoop: low along its lane over a pillar's top and out the other side. It sweeps whoever is in the lane off their feet, not off the pillar. */
    private void swoop() {
        EnderDragon d = dragon(); Vec3 from = d.position(), low = spot.add(0, SpireGeometry.SWOOP_LOW, 0), out = spot.add(dir.scale(SpireGeometry.SWOOP_RUN)).add(0, SpireGeometry.SWOOP_EXIT, 0);
        Leg in = new Leg(from, from.add(dir.scale(12)).add(0, -3, 0), low.subtract(dir.scale(12)).add(0, .6, 0), low, SpireGeometry.SWOOP_APPROACH, true, true, false);
        Leg up = new Leg(low, low.add(dir.scale(12)), out.subtract(dir.scale(10)).add(0, -4, 0), out, SpireGeometry.SWOOP_PULLOUT, true, true, false);
        BiConsumer<Vec3, Vec3> sweep = (prev, now) -> {
            for (ServerPlayer p : fighters()) {
                Vec3 body = p.position().add(0, .9, 0);
                if (struck.contains(p.getUUID()) || EndGeometry.segmentDistance(prev, now, body) > SpireGeometry.SWOOP_RADIUS + 1
                        || EndGeometry.stripDistance(runA, runB, body) > SpireGeometry.SWOOP_RADIUS) continue;
                struck.add(p.getUUID());
                if (hit(p, Move.SWOOP, damage(Move.SWOOP))) push(p, dir.scale(.7).add(0, .3, 0));
            }
        };
        in.step = sweep; up.step = sweep;
        in.end = () -> { CameraShakePayload.sendAround(e.level, spot, 60, .3F, 12); sound(spot, SoundEvents.ENDER_DRAGON_FLAP, 6, .5F); };
        legs.clear(); legs.add(in); legs.add(up);
        sound(from, SoundEvents.PHANTOM_SWOOP, 6, .45F);
    }
    private void run() {
        EnderDragon d = dragon(); Vec3 from = d.position(), end = runB.add(dir.scale(SealGeometry.RUN_LEAD)).add(0, SealGeometry.RUN_ALT + 4, 0);
        Leg pass = new Leg(from, from.add(dir.scale(15)), end.subtract(dir.scale(15)).add(0, -4, 0), end, SealGeometry.RUN_TICKS, true, true, false);
        runPools = 0;
        Vec3 length = runB.subtract(runA).multiply(1, 0, 1); double total = length.length();
        List<Vec3> marks = List.copyOf(e.marks);
        pass.step = (prev, now) -> {
            Vec3 mouth = d.head.getBoundingBox().getCenter();
            double along = mouth.subtract(runA).multiply(1, 0, 1).dot(length) / Math.max(1e-6, total * total);
            while (runPools < Math.min(SealGeometry.RUN_POOLS, marks.size()) && along >= runPools / (SealGeometry.RUN_POOLS - 1D)) { pool(marks.get(runPools).add(0, -.9, 0), true); runPools++; }
        };
        pass.end = () -> { while (runPools < Math.min(SealGeometry.RUN_POOLS, marks.size())) { pool(marks.get(runPools).add(0, -.9, 0), true); runPools++; } };
        legs.clear(); legs.add(pass); sound(from, SoundEvents.ENDER_DRAGON_SHOOT, 6, .6F);
    }
    private void touchdown() {
        EnderDragon d = dragon(); Vec3 at = d.position(); d.setDeltaMovement(Vec3.ZERO);
        for (ServerPlayer p : fighters())
            if (p.position().multiply(1, 0, 1).distanceTo(at.multiply(1, 0, 1)) < SealGeometry.LAND_RADIUS && Math.abs(p.getY() - at.y) < 4 && hit(p, Move.DESCENT, damage(Move.DESCENT)))
                push(p, away(p, at).scale(1.3).add(0, .5, 0));
        settle(SealGeometry.LANDED_TICKS[phase() - 1]);
        SetPiecePayload.sendSeeded(e.level, Piece.END_BATTLE_IMPACT, at.add(0, .2, 0), at, SealGeometry.LAND_RADIUS, null, 0, 0);

        CameraShakePayload.sendAround(e.level, at, 160, .55F, 22); sound(at, SoundEvents.GENERIC_EXPLODE.value(), 5, .5F); sound(at, SoundEvents.ENDER_DRAGON_GROWL, 8, .7F);
        tell("landed");
    }
    /** On the ground now: for {@code ticks}, its hunt reset. */
    private void settle(int ticks) { e.grounded = Math.max(1, ticks); airChains = 0; quiet = 0; falling = false; chain.clear(); }

    /** Seal Rush: straight down its lane along the ground, trampling whoever is in it aside, and skidding to a stop. */
    private void rush(Vec3 end) {
        EnderDragon d = dragon(); Vec3 from = d.position(), a = e.castFrom; Vec3 side = new Vec3(-dir.z, 0, dir.x);
        Leg charge = new Leg(from, from.lerp(end, 1 / 3D), from.lerp(end, 2 / 3D), end, SealGeometry.RUSH_TICKS, true, false, false);
        charge.step = (prev, now) -> {
            double g = ground(now.x, now.z); d.setPos(now.x, g, now.z);
            for (ServerPlayer p : fighters()) {
                if (struck.contains(p.getUUID()) || Math.abs(p.getY() - g) > 3) continue;
                if (EndGeometry.segmentDistance(prev.multiply(1, 0, 1), now.multiply(1, 0, 1), p.position().multiply(1, 0, 1)) < SealGeometry.RUSH_RADIUS) {
                    struck.add(p.getUUID()); double s = Math.signum(p.position().subtract(now).dot(side));
                    if (hit(p, Move.RUSH, damage(Move.RUSH))) push(p, side.scale((s == 0 ? 1 : s) * 1.5).add(dir.scale(.5)).add(0, .6, 0));
                }
            }
        };
        charge.end = () -> {
            for (ServerPlayer p : fighters())
                if (!struck.contains(p.getUUID()) && p.position().multiply(1, 0, 1).distanceTo(end.multiply(1, 0, 1)) < SealGeometry.RUSH_RADIUS + 1.5 && Math.abs(p.getY() - end.y) < 3
                        && hit(p, Move.RUSH, damage(Move.RUSH) * .6F))
                    push(p, away(p, end).scale(1.2).add(dir.scale(.6)).add(0, .5, 0));

            CameraShakePayload.sendAround(e.level, end, 70, .32F, 12); sound(end, SoundEvents.GENERIC_EXPLODE.value(), 3, .75F);
        };
        legs.clear(); legs.add(charge);
        sound(from, SoundEvents.ENDER_DRAGON_GROWL, 6, 1.15F); CameraShakePayload.sendAround(e.level, from, 50, .15F, 10);
    }
    /** Rift Leap: an arc onto the marked ring; the landing hits the ring and a shock rolls out. */
    private void leap() {
        EnderDragon d = dragon(); Vec3 from = d.position(), to = spot;
        Vec3 up = new Vec3(0, SealGeometry.LEAP_HEIGHT, 0);
        Leg arc = new Leg(from, from.lerp(to, .25).add(up), from.lerp(to, .75).add(up), to, SealGeometry.LEAP_TICKS, true, true, false);
        arc.end = () -> {
            for (ServerPlayer p : fighters())
                if (p.position().multiply(1, 0, 1).distanceTo(to.multiply(1, 0, 1)) < SealGeometry.LEAP_RADIUS && Math.abs(p.getY() - to.y) < 4 && hit(p, Move.LEAP, damage(Move.LEAP)))
                    push(p, away(p, to).scale(1.4).add(0, .6, 0));
            rings.add(new Ring(to, damage(Move.LEAP) * .5F, SealGeometry.BUFFET_REACH));
            SetPiecePayload.sendSeeded(e.level, Piece.END_BATTLE_WAVE, to, to, 1, null, 0, 0);
            SetPiecePayload.sendSeeded(e.level, Piece.END_BATTLE_IMPACT, to.add(0, .2, 0), to, SealGeometry.LEAP_RADIUS, null, 0, 0);

            CameraShakePayload.sendAround(e.level, to, 120, .5F, 18); sound(to, SoundEvents.GENERIC_EXPLODE.value(), 5, .55F);
        };
        legs.clear(); legs.add(arc);
        sound(from, SoundEvents.ENDER_DRAGON_FLAP, 6, .7F);
    }
    /** The Unmaking: a curtain of its breath from its jaws to the ground, once round the island. */
    private void unmaking() {
        EnderDragon d = dragon();
        Vec3 centre = spot, high = d.position();
        Leg turn = new Leg(high, high, high, high, SealGeometry.UNMAKING_TURN, true, false, false);
        turn.step = (prev, now) -> {
            int t = turn.age;
            double was = laid + way * Math.PI * 2 * SealGeometry.unmade(t - 1), at = laid + way * Math.PI * 2 * SealGeometry.unmade(t);
            Vec3 toward = around(at);
            float yaw = SealGeometry.yaw(toward);
            d.setYRot(yaw); d.setYHeadRot(yaw); d.yBodyRot = yaw;
            e.castFrom = high.add(toward.scale(5)).add(0, 1, 0); e.target = groundAt(centre.add(toward.scale(20)));
            for (ServerPlayer p : fighters()) {
                if (e.clock - burned.getOrDefault(p.getUUID(), -1000) < 60 || !unmakes(p, centre, was, at)) continue;
                burned.put(p.getUUID(), e.clock);
                unmade(p);
            }
            if (t % SealGeometry.UNMAKING_SHARD == 20 && t < SealGeometry.UNMAKING_TURN - 30) for (ServerPlayer p : fighters()) {
                // Where they are running to: they have to change their step without losing the ground they have made.
                Vec3 step = p.getKnownMovement().multiply(1, 0, 1);
                if (step.length() > .4) step = step.normalize().scale(.4);
                Vec3 mark = groundAt(island(p.position().add(step.scale(SealGeometry.UNMAKING_FALLS * .8))));
                mark(Move.STARFALL, e.castFrom, mark, SealGeometry.SHARD_RADIUS, SealGeometry.UNMAKING_FALLS);
                shard(e.castFrom, mark.add(0, .3, 0), SealGeometry.UNMAKING_FALLS);
            }
            if (t % 12 == 1) { sound(d.position(), SoundEvents.ENDER_DRAGON_SHOOT, 6, .5F); sound(e.target, SoundEvents.BLAZE_SHOOT, 4, .5F); }
            if (t % 20 == 1) CameraShakePayload.sendAround(e.level, centre, 220, .16F, 22);
        };
        turn.end = () -> {
            playing = null;
            endFeed();
            // Spent, it falls back to the island and lies there.
            exhausted = true;
            crashDown(SealGeometry.CRASH_TICKS + 20);
        };
        legs.clear(); twists.clear(); legs.add(turn);
        CameraShakePayload.sendAround(e.level, d.position(), 220, .5F, 24);
        sound(d.position(), SoundEvents.ENDER_DRAGON_GROWL, 10, .5F); sound(d.position(), SoundEvents.GENERIC_EXPLODE.value(), 6, .5F);
    }
    /** Whether the curtain, turning from {@code was} to {@code at} about {@code centre}, goes over {@code p}, with nothing in the way of it. */
    boolean unmakes(ServerPlayer p, Vec3 centre, double was, double at) {
        Vec3 to = p.position().subtract(centre).multiply(1, 0, 1);
        double r = to.length();
        if (p.getY() > e.castFrom.y - 1 || r > SealGeometry.UNMAKING_REACH) return false;
        Vec3 way = around(at);
        double along = to.dot(way), off = Math.abs(to.x * way.z - to.z * way.x);
        boolean touched = along > -SealGeometry.UNMAKING_HALF && off < SealGeometry.UNMAKING_HALF || round(was, Math.atan2(to.z, to.x)) < Math.abs(at - was);
        return touched && EndMoves.seen(e.level, e.castFrom, p.getEyePosition());
    }
    /** It goes over {@code p}: an answer from their power, or all of it. */
    private void unmade(ServerPlayer p) {
        float damage = damage(Move.UNMAKING);
        BossLocks.Key key = BossLocks.key(p, BossLocks.Lock.UNBLOCKABLE);
        if (key != null) {
            boolean spared = switch (key.role()) {
                case BRACE, WALL -> com.jayptucker.heroesevolved.radiation.NuclearShields.canBrace(p) || key.role() == BossLocks.Role.WALL && BossLocks.usedWithin(p, 40);
                case DODGE, STOP -> BossLocks.usedWithin(p, SealGeometry.UNMAKING_DODGE);
                default -> false;
            };
            if (spared) { SetPiecePayload.sendSeeded(e.level, Piece.END_SEAL_SPARED, p.position().add(0, 1, 0), e.castFrom, 1, p, 0, key.role().ordinal()); return; }
            if (key.role() == BossLocks.Role.OUTLAST) {
                float left = Math.max(0, p.getHealth() - SealGeometry.OUTLAST_LEFT) / blows();
                if (left < damage) { if (left > 0) hit(p, null, left); return; }
            }
        }
        if (hit(p, Move.UNMAKING, damage)) push(p, away(p, spot).scale(.5).add(0, .3, 0));
    }

    // =========================================================================== hits on the party

    /**
     * A blow from {@code move} (null for a light one): most of it is the body's blow, which armour and a raised shield
     * meet; {@link SealGeometry#PIERCE} of it is the Seal's fracture, which no armour stops; a heavy move also takes
     * {@link SealGeometry#HEAVY_SHARE} of the target's own maximum health. Scaled to the party's strength.
     */
    boolean hit(ServerPlayer p, Move move, float amount) {
        // Under a linked pillar's dome nothing of its own reaches them but the swoop.
        return (move == Move.SWOOP || spires.shuts(p.position().add(0, .9, 0)) == null) && blow(p, move, amount, dragon().damageSources().mobAttack(dragon()));
    }
    /** The same from whoever {@code source} is: a Sealbound's claws, under the dome. */
    boolean blow(ServerPlayer p, Move move, float amount, DamageSource source) {
        if (!fighting() || !fighters().contains(p) || EndBattle.sheltered(p) || !p.isAlive() || amount <= 0) return false;
        float total = amount * blows() * com.jayptucker.heroesevolved.combat.BossGear.hearts(p)
                + (move != null && SealGeometry.heavy(move) ? p.getMaxHealth() * SealGeometry.HEAVY_SHARE : 0);
        float fracture = total * SealGeometry.PIERCE;
        // Whatever they wear that runs on stored power pays as well, even where it swallowed the blow (SuitDrain).
        boolean landed = e.suits.blow(p, source, total - fracture, fracture(), fracture, amount);
        if (landed) { EndChannel.cancel(p); shackles.passOn(p, amount); }
        return landed;
    }
    DamageSource fracture() {
        return new DamageSource(e.level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(FRACTURE), dragon());
    }
    private static Vec3 away(ServerPlayer p, Vec3 from) { Vec3 d = p.position().subtract(from).multiply(1, 0, 1); return d.lengthSqr() < .01 ? new Vec3(1, 0, 0) : d.normalize(); }
    private static void push(ServerPlayer p, Vec3 v) { p.setDeltaMovement(p.getDeltaMovement().scale(.3).add(v)); p.hurtMarked = true; }

    // ---- Riftbrand ----
    void brand(ServerPlayer p) {
        if (phase() < 2 || !p.isAlive()) return;
        // An item that refuses the brand doesn't refuse the drink: the Seal takes what the slow answer would have left
        // it (BRAND_REFUSED seconds of it) at once (combat/BossGear).
        if (!e.damage.gear.afflict(p, new MobEffectInstance(ModItems.RIFTBRAND, SealGeometry.BRAND_TICKS, 0), e.clock, () -> {
            if (!p.isAlive() || !fighting()) return;
            p.invulnerableTime = 0;
            if (p.hurt(fracture(), SealGeometry.BRAND_DRAIN * SealGeometry.BRAND_REFUSED))
                mendBy(dragon().getMaxHealth() * SealGeometry.BRAND_FEED * SealGeometry.BRAND_REFUSED);
            e.suits.take(p, SuitDrain.BRAND * SealGeometry.BRAND_REFUSED, SuitDrain.HOLDS, true);
        })) return;
        unseen.put(p.getUUID(), 0);
        tell(p, "brand");
    }
    private void tickBrand() {
        e.damage.gear.tick(e.clock);
        if (e.clock % 20 != 0) return;
        EnderDragon d = dragon();
        Vec3 head = d.head.getBoundingBox().getCenter();
        for (ServerPlayer p : fighters()) {
            if (!p.hasEffect(ModItems.RIFTBRAND)) { unseen.remove(p.getUUID()); continue; }
            if (spires.shuts(p.getEyePosition()) == null && EndMoves.seen(e.level, head, p.getEyePosition())) {
                unseen.put(p.getUUID(), 0);
                p.invulnerableTime = 0;
                if (p.hurt(fracture(), SealGeometry.BRAND_DRAIN)) mendBy(d.getMaxHealth() * SealGeometry.BRAND_FEED);
                // What they wear is drunk from too, whether or not it kept the drink off them.
                if (p.isAlive()) e.suits.take(p, SuitDrain.BRAND, SuitDrain.HOLDS, false);
                SetPiecePayload.send(e.level, Piece.END_SEAL_KEY, p.position().add(0, 1.1, 0), SealGeometry.chest(d), 1, p);
            } else if (unseen.merge(p.getUUID(), 20, Integer::sum) >= SealGeometry.BRAND_UNSEEN) { p.removeEffect(ModItems.RIFTBRAND); unseen.remove(p.getUUID()); }
        }
    }
    /** How many tower crystals still stand. */
    int crystals() { int n = 0; for (EndCrystal c : e.crystals) if (!c.isRemoved()) n++; return n; }
    /**
     * Whether anything can mend it: only while a tower crystal still stands. With them all broken nothing does, not its
     * brood, not a Riftbrand, not being left alone (the user, December 21, 2026: "the dragon is healing when all the
     * pylons are broken").
     */
    boolean mends() { return crystals() > 0; }
    /** Mends if anything still feeds it ({@link #mends}), never past the top of the phase it is in. Whether it did. */
    boolean mendBy(float amount) {
        if (!mends() || amount <= 0) return false;
        EnderDragon d = dragon();
        float top = d.getMaxHealth() * SealGeometry.phaseTop(phase());
        if (d.getHealth() >= top) return false;
        d.setHealth(Math.min(top, d.getHealth() + amount));
        return true;
    }

    // ---- pools and rings ----
    /** What lies on the ground keeps the time of its own place (Encounter.runs), so it goes on while the Dragon alone is held. */
    void ground() { tickPools(); tickRings(); }
    void pool(Vec3 at, boolean strike) {
        int life = phase() == 3 ? SealGeometry.POOL_TICKS_LAST : SealGeometry.POOL_TICKS;
        pools.add(new Pool(at, life));
        if (strike) for (ServerPlayer p : fighters()) if (inPool(p, at) && hit(p, Move.BREATH, damage(Move.BREATH))) brand(p);
        SetPiecePayload.sendSeeded(e.level, Piece.END_BATTLE_POOL, at, at, SealGeometry.POOL_RADIUS, null, 0, life);
    }
    private static boolean inPool(ServerPlayer p, Vec3 at) {
        return p.position().multiply(1, 0, 1).distanceTo(at.multiply(1, 0, 1)) < SealGeometry.POOL_RADIUS + .3 && p.getY() > at.y - 1 && p.getY() < at.y + 2.5;
    }
    private void tickPools() {
        for (var it = pools.iterator(); it.hasNext(); ) {
            Pool pool = it.next();
            if (!e.runs(pool.at)) continue;
            if (++pool.age >= pool.life) { it.remove(); continue; }
            if (pool.age % 10 == 0) for (ServerPlayer p : fighters()) if (inPool(p, pool.at) && hit(p, null, SealGeometry.poolDamage(phase()))) brand(p);
        }
    }
    private void tickRings() {
        for (var it = rings.iterator(); it.hasNext(); ) {
            Ring ring = it.next();
            if (!e.runs(ring.at)) continue;
            double radius = ++ring.age * SealGeometry.WAVE_SPEED;
            for (ServerPlayer p : fighters())
                if (!ring.hit.contains(p.getUUID()) && Math.abs(p.position().multiply(1, 0, 1).distanceTo(ring.at.multiply(1, 0, 1)) - radius) < 1.4
                        && Math.abs(p.getY() - ground(p.getX(), p.getZ())) < SealGeometry.WAVE_HEIGHT) {
                    ring.hit.add(p.getUUID());
                    if (hit(p, null, ring.damage)) push(p, away(p, ring.at).scale(.8).add(0, .4, 0));
                }
            if (radius > ring.reach) it.remove();
        }
    }

    // =========================================================================== the knots

    /** The four knots arrive with the fight, warding. */
    void formKnots() {
        for (int i = 0; i < 4; i++) {
            if (knots[i] != null && !knots[i].isRemoved()) knots[i].discard();
            knots[i] = SealKnot.form(this, i, phase() == 1 ? SealView.WARDING : SealView.DORMANT, knotHealth(), knotAt(i));
            mend[i] = 0;
        }
    }
    private void tickKnots() {
        int phase = phase();
        for (int i = 0; i < 4; i++) {
            SealKnot knot = knots[i];
            if (knot != null && knot.isRemoved()) { knots[i] = knot = null; if (mend[i] == 0) mend[i] = SealGeometry.KNOT_MEND; }
            if (knot == null && mend[i] > 0 && --mend[i] == 0) {
                // A ward knot re-forms only while a tower crystal still stands; a sleeping one always does.
                if (phase == 1 && !shattered && mends()) knots[i] = SealKnot.form(this, i, SealView.WARDING, knotHealth(), knotAt(i));
                else if (phase >= 2) knots[i] = SealKnot.form(this, i, SealView.DORMANT, knotHealth(), knotAt(i));
                else mend[i] = phase == 1 && !shattered ? 0 : SealGeometry.KNOT_MEND;
            }
        }
        if (feeding >= 0 && --feedTicks <= 0) endFeed();
    }
    /** A big move drinks from the knot nearest the Dragon: the room weapon, while it winds up and plays out. */
    private void feed(int ticks) {
        Vec3 body = dragon().position();
        int best = -1; double most = Double.MAX_VALUE;
        for (int i = 0; i < 4; i++) {
            SealKnot k = knots[i];
            if (k == null || k.isRemoved() || k.state() != SealView.DORMANT) continue;
            double s = k.position().distanceToSqr(body);
            if (s < most) { most = s; best = i; }
        }
        if (best < 0) return;
        if (feeding >= 0 && knots[feeding] != null) knots[feeding].state(SealView.DORMANT);
        feeding = best; feedTicks = ticks; knots[best].state(SealView.FEEDING);
        SealKnot k = knots[best];
        e.level.playSound(null, k.getX(), k.getY(), k.getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 3, .7F);
        tell("feeding");
    }
    private void endFeed() {
        if (feeding >= 0 && knots[feeding] != null && !knots[feeding].isRemoved()) knots[feeding].state(SealView.DORMANT);
        feeding = -1; feedTicks = 0;
    }
    /** A knot broke: in the first phase one ring of the Seal breaks, all four shatter it; a feeding knot backfires. */
    void knotBroken(int index, SealKnot knot, ServerPlayer by) {
        int state = knot.state();
        knots[index] = null;
        Vec3 at = knot.aimPoint();
        SetPiecePayload.sendSeeded(e.level, Piece.END_SEAL_CRACK, at, SealGeometry.chest(dragon()), 2, knot, 0, 16);
        e.level.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 2.5F, .5F);
        CameraShakePayload.sendAround(e.level, at, 32, .25F, 10);
        if (state == SealView.WARDING) {
            mend[index] = mends() ? SealGeometry.KNOT_MEND : 0;
            if (warding() == 0) shatter(by);
            else tell("knot");
        } else if (state == SealView.FEEDING) {
            mend[index] = SealGeometry.KNOT_MEND;
            feeding = -1; feedTicks = 0;
            backfire(by);
        } else mend[index] = SealGeometry.KNOT_MEND;
    }
    /** All four knots broken: the Seal shatters and throws it out of the sky. */
    private void shatter(ServerPlayer by) {
        shattered = true;
        for (int i = 0; i < 4; i++) mend[i] = 0;
        SetPiecePayload.send(e.level, Piece.END_SEAL_SHATTER, SealGeometry.chest(dragon()), SealGeometry.chest(dragon()), 1, dragon());
        sound(dragon().position(), SoundEvents.ENDER_DRAGON_HURT, 8, .5F);
        interrupt();
        crashDown(SealGeometry.CRASH_TICKS);
        tell("shattered");
    }
    /** Breaking the knot it drinks from: the move is gone, it crashes, and takes a tenth of its health past the caps. */
    private void backfire(ServerPlayer by) {
        EnderDragon d = dragon();
        SetPiecePayload.send(e.level, Piece.END_SEAL_SHATTER, SealGeometry.chest(d), SealGeometry.chest(d), 2, d);
        sound(d.position(), SoundEvents.ENDER_DRAGON_HURT, 8, .45F);
        legs.clear(); twists.clear();
        interrupt();
        crashDown(SealGeometry.CRASH_TICKS);
        e.bypassDragon(SealGeometry.BACKFIRE_SHARE, by);
        tell("backfire");
    }
    /** An ordinary tower crystal broke: it mends the Dragon no more, and once none stand its broken knots stay broken. */
    void crystalBroken(EndCrystal crystal, ServerPlayer by) {
        Vec3 at = crystal.position();
        crystal.discard();
        e.level.playSound(null, at.x, at.y, at.z, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 4, .6F);
        SetPiecePayload.sendSeeded(e.level, Piece.END_SEAL_CRACK, at.add(0, 1, 0), at, 3, null, 0, 16);
        crystalGone();
        tell(crystals() == 0 ? "starved" : "crystal");
    }
    void crystalGone() { if (crystals() == 0 && phase() == 1) for (int i = 0; i < 4; i++) if (knots[i] == null) mend[i] = 0; }

    // =========================================================================== the Dragon as a lock (out of reach)

    /** It is out of reach while it flies in the first two phases (combat/BossLocks; EnderDragonLockMixin asks this). */
    public BossLocks.Lock lock() { return fighting() && airborne() && !under && phase() <= 2 && e.transition == 0 ? BossLocks.Lock.OUT_OF_REACH : null; }
    /** An aimed bring-down: drag; at full it is pulled out of the sky. */
    public void answered(ServerPlayer player, BossLocks.Key key) {
        if (lock() == null || key.role() != BossLocks.Role.BRING_DOWN) return;
        float add = key.strong() ? SealGeometry.DRAG_STRONG : SealGeometry.DRAG_GOOD;
        if (com.jayptucker.heroesevolved.amplify.Amplification.surged(player)) add *= BossLocks.SURGED;
        drag += add;
        Vec3 from = player.getEyePosition().add(player.getLookAngle().scale(.6)).add(0, -.25, 0);
        SetPiecePayload.sendSeeded(e.level, Piece.END_SEAL_KEY, from, SealGeometry.chest(dragon()), 2, dragon(), 0, key.role().ordinal() | (key.strong() ? 1 << 5 : 0));
        e.level.playSound(null, dragon().getX(), dragon().getY(), dragon().getZ(), SoundEvents.CHAIN_PLACE, SoundSource.HOSTILE, 4, .5F);
        if (drag >= 1) { drag = 0; draggedDown(); }
    }
    /** Pulled out of the sky: it lands hard where it is and fights on foot. */
    private void draggedDown() {
        Leg leg = legs.peekFirst();
        if (leg != null && leg.committed && action == Move.UNMAKING) return;
        interrupt();
        legs.clear(); twists.clear();
        EnderDragon d = dragon();
        Vec3 from = d.position(), land = groundAt(island(from.add(d.getDeltaMovement().scale(4))));
        falling = true;
        Leg fall = new Leg(from, from.add(0, -2, 0), land.add(0, 6, 0), land, 14, true, false, true);
        fall.end = () -> {
            settle(SealGeometry.LANDED_TICKS[phase() - 1]);
            stagger = SealGeometry.DRAGGED_TICKS;
            impact(land, SealGeometry.LAND_RADIUS);
        };
        legs.add(fall);
        tell("dragged");
    }

    // =========================================================================== hits on the Dragon

    /**
     * A blow on the Dragon (part null for a blow on its whole body): the locks' factors, its windows, the caps, the
     * Seal's gate, then its stance and the star. True if it landed.
     */
    boolean hurt(DamageSource source, float incoming, EnderDragonPart part, boolean heavy) {
        EnderDragon d = dragon();
        if (e.transition > 0 || under) return false;
        ServerPlayer by = source.getEntity() instanceof ServerPlayer p ? p : null;
        // Whatever it does to it, somebody below has its eye.
        spires.busy(by);
        boolean returned = source.getDirectEntity() instanceof EndBolt bolt && bolt.returned();
        float back = returned && source.getDirectEntity() instanceof EndBolt bolt && bolt.loose ? SealGeometry.LOOSE_RETURNED : SealGeometry.RETURNED_SHARE;
        float factor;
        if (returned) factor = 0;
        else if (by == null) factor = 1;
        else if (airborne() && crash == 0) factor = BossLocks.hitFactor(source, BossLocks.Lock.OUT_OF_REACH) * SealGeometry.AIR_TAKES;
        else factor = BossLocks.plain(source) || !BossLocks.gifted(by) ? SealGeometry.PLAIN_BODY : 1;
        if (part == d.head) factor *= SealGeometry.HEAD_TAKES;
        else if (part != null && !(phase() == 3 && part == SealGeometry.body(d))) factor *= SealGeometry.BODY_TAKES;
        if (crash > 0 || slump > 0 && casting == null) factor *= SealGeometry.OPEN_TAKES;
        else if (stagger > 0) factor *= SealGeometry.STAGGER_TAKES;
        boolean star = false;
        if (phase() == 3 && by != null && onStar(source, part)) {
            star = true;
            BossLocks.Key key = !BossLocks.plain(source) ? BossLocks.key(by, BossLocks.Lock.WEAK_POINT) : null;
            factor *= key != null && key.channel() == BossLocks.Channel.HITS ? Math.max(SealGeometry.STAR_TAKES, key.strong() ? BossLocks.STRONG_HITS : BossLocks.GOOD_HITS) : SealGeometry.STAR_TAKES;
        }
        if (warded()) factor *= SealGeometry.SEAL_TAKES[Math.min(4, warding())];
        float amount;
        if (returned) amount = e.damage.effective() * back / Math.max(1, e.damage.units(d));
        else amount = e.damage.amount(d, source, incoming, e.now(), factor, false,
                Crowd.hitCap(SealGeometry.HIT_CAP, fighters().size()), Crowd.secondCap(SealGeometry.SECOND_CAP, fighters().size()));
        if (warded()) {
            float room = d.getHealth() - d.getMaxHealth() * SealGeometry.SEAL_GATE;
            amount = Math.min(amount, room);
            if (amount <= 0) {
                if (e.now() - lastWardFlash > 6) {
                    lastWardFlash = e.now();
                    SetPiecePayload.send(e.level, Piece.END_SEAL_CRACK, SealGeometry.chest(d), SealGeometry.chest(d), 1, d);
                    e.level.playSound(null, d.getX(), d.getY(), d.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 3, .5F);
                    if (by != null) tell(by, "warded");
                }
                return false;
            }
        }
        if (amount <= 0) return false;
        boolean lethal = amount >= d.getHealth();
        float actual = Math.min(amount, Math.max(0, d.getHealth() - 1));
        boolean landed = actual <= 0 || EndBattle.reallyHurt(d, source, lethal ? amount : actual);
        if (!landed) return false;
        if (!returned) e.damage.paid(e.now(), amount);
        e.lastHurt = e.now();
        if (by != null) e.killer = by.getUUID();
        if (heavy && casting != null && !SealGeometry.committed(casting)) stanceHit();
        if (star) starHit();
        if (lethal) e.dragonDown(source);
        else e.phaseChange();
        return true;
    }
    /** A blow that lands on the open star: on its chest part, a shot close to it, or a blow aimed at it from near. */
    private boolean onStar(DamageSource source, EnderDragonPart part) {
        EnderDragon d = dragon();
        if (part == SealGeometry.body(d)) return true;
        Vec3 chest = SealGeometry.chest(d);
        if (source.getDirectEntity() != null && !(source.getDirectEntity() instanceof net.minecraft.world.entity.player.Player)
                && source.getDirectEntity().position().distanceTo(chest) < SealGeometry.STAR_RADIUS + .8) return true;
        if (!(source.getEntity() instanceof ServerPlayer p)) return false;
        Vec3 to = chest.subtract(p.getEyePosition());
        return to.length() < 14 && to.normalize().dot(p.getLookAngle()) > Math.cos(Math.toRadians(14));
    }
    private void stanceHit() {
        if (e.clock - lastInterrupt < SealGeometry.INTERRUPT_GAP || e.clock - lastStance < SealGeometry.STANCE_GAP) return;
        lastStance = e.clock;
        stance++;
        SetPiecePayload.sendSeeded(e.level, Piece.END_SEAL_CRACK, SealGeometry.chest(dragon()), SealGeometry.chest(dragon()), 1, dragon(), 0, 4 + stance * 4);
        if (stance >= SealGeometry.STANCE_HITS) {
            lastInterrupt = e.clock; stance = 0;
            interrupt();
            stagger = SealGeometry.STAGGER;
            sound(dragon().position(), SoundEvents.ENDER_DRAGON_HURT, 6, .6F);
            CameraShakePayload.sendAround(e.level, dragon().position(), 48, .3F, 14);
        }
    }
    private void starHit() {
        while (!starHits.isEmpty() && e.clock - starHits.peekFirst() > SealGeometry.STAR_WINDOW) starHits.removeFirst();
        starHits.add(e.clock);
        if (starHits.size() >= SealGeometry.STAR_CRACKS) {
            starHits.clear();
            interrupt();
            stagger = Math.max(stagger, SealGeometry.STAR_REEL);
            SetPiecePayload.send(e.level, Piece.END_SEAL_SHATTER, SealGeometry.chest(dragon()), SealGeometry.chest(dragon()), 3, dragon());
            sound(dragon().position(), SoundEvents.ENDER_DRAGON_HURT, 6, .4F);
            tell("star");
        }
    }
    /** Ends the move being cast and the chain (a committed path still finishes). */
    void interrupt() {
        if (casting != null || playing != null) SetPiecePayload.send(e.level, Piece.END_BATTLE_CANCEL, dragon().position(), dragon().position(), 1, dragon());
        if (casting != null && SealGeometry.feeds(casting, phase()) || playing != null) endFeed();
        // One that goes on for seconds stops where it is; whoever calls this says what the body does next.
        if (playing != null) { playing = null; legs.clear(); twists.clear(); if (!under) fissures.clear(); }
        casting = null; windup = 0; feint = false; chain.clear(); chainOpen = false; harpooned = null; laneEnd = null;
        brood.cancel(); snatchTarget = null; snatched = null; letGo();
        cancelLegs();
    }
    /** Thrown out of the sky (or knocked flat on the ground): it lies stunned for {@code ticks}. */
    void crashDown(int ticks) {
        EnderDragon d = dragon();
        crash = Math.max(crash, ticks);
        slump = 0; stagger = 0; playing = null;
        if (!airborne() && legs.isEmpty()) { settle(Math.max(e.grounded, SealGeometry.LANDED_TICKS[phase() - 1])); return; }
        legs.clear(); twists.clear();
        Vec3 from = d.position(), land = groundAt(island(from.add(d.getDeltaMovement().scale(8))));
        falling = true;
        // Out of the ground, if that is where it was: thrown up through it, and down.
        Leg fall = under ? new Leg(from, from.add(0, 38, 0), land.add(0, 22, 0), land, 28, true, false, false)
                : new Leg(from, from.add(d.getDeltaMovement().scale(6)), land.add(0, 10, 0), land, 22, true, false, true);
        if (under) { under = false; fissures.clear(); impact(land, SealGeometry.UNDER_RADIUS); }
        fall.end = () -> {
            settle(SealGeometry.LANDED_TICKS[phase() - 1]);
            impact(land, SealGeometry.LAND_RADIUS);
        };
        legs.add(fall);
    }
    /**
     * The fall (EndBattle.FALL): every lock, mark and Riftwing goes with its last health, and the body drops out of the
     * sky onto the island to lie still. Nothing of the fight runs after this ({@link #fallTick}). {@code carried}: the film of
     * it brings the body down itself (Reveal), and says when it is down ({@link #down}).
     */
    void fall(boolean carried) {
        cleanup();
        casting = null; windup = 0; chain.clear(); e.transition = 0;
        if (carried) {
            legs.clear(); twists.clear(); under = false; fissures.clear();
            down();
            falling = true;
            return;
        }
        if (airborne() || !legs.isEmpty()) crashDown(Integer.MAX_VALUE / 4);
        else { crash = Integer.MAX_VALUE / 4; settle(Integer.MAX_VALUE / 4); }
    }
    /** It has hit the ground, and lies there. */
    void down() { crash = Integer.MAX_VALUE / 4; settle(Integer.MAX_VALUE / 4); }
    /** The fallen body: it finishes its fall and lies where it landed, turning to nobody. */
    void fallTick() {
        EnderDragon d = dragon();
        if (d == null || !d.isAlive()) return;
        if (d.getPhaseManager().getCurrentPhase().getPhase() != EnderDragonPhase.HOVERING) d.getPhaseManager().setPhase(EnderDragonPhase.HOVERING);
        Leg leg = legs.peekFirst();
        if (leg != null) {
            leg.age++;
            double t = Math.min(1, leg.age / (double) leg.len);
            if (leg.accelerate) t = t * t;
            place(leg.at(t), leg.face);
            if (leg.age >= leg.len && legs.peekFirst() == leg) { legs.removeFirst(); if (leg.end != null) leg.end.run(); }
        } else d.setDeltaMovement(Vec3.ZERO);
    }
    private void impact(Vec3 at, float radius) {
        CameraShakePayload.sendAround(e.level, at, 160, .5F, 20);
        sound(at, SoundEvents.GENERIC_EXPLODE.value(), 5, .45F);
        SetPiecePayload.sendSeeded(e.level, Piece.END_BATTLE_IMPACT, at.add(0, .2, 0), at, radius, null, 0, 0);
       
    }
    private void recover() { rest = Math.max(rest, 20); exhausted = false; }

    /** A phase change: everyone near is thrown back while it roars; the knots change their job. */
    void phaseChange() {
        EnderDragon d = dragon(); if (d == null) return;
        Vec3 at = d.position();
        interrupt();
        for (ServerPlayer p : fighters()) if (p.distanceTo(d) < 22) push(p, away(p, at).scale(1.5).add(0, .5, 0));
        Vec3 floor = groundAt(at);
        SetPiecePayload.sendSeeded(e.level, Piece.END_SEAL_WARNING, floor, floor, 22, d, 0, seed(Move.ROAR, 1, 0));
        SetPiecePayload.sendSeeded(e.level, Piece.END_BATTLE_IMPACT, floor.add(0, .2, 0), floor, 12, null, 0, 0);
        SetPiecePayload.send(e.level, Piece.END_SEAL_SHATTER, SealGeometry.chest(d), SealGeometry.chest(d), 1, d);
        sound(at, SoundEvents.ENDER_DRAGON_GROWL, 10, .55F);
        crash = 0; slump = 0; stagger = 0; turn = 0; airChains = 0;
        if (airborne() && legs.isEmpty()) hold(at, SealGeometry.TRANSITION_TICKS);
        // From the second phase the knots sleep until a big move drinks from one.
        shattered = false;
        for (int i = 0; i < 4; i++) {
            if (knots[i] != null && !knots[i].isRemoved()) { knots[i].state(SealView.DORMANT); knots[i].setHealth(knots[i].getMaxHealth()); }
            else { knots[i] = SealKnot.form(this, i, SealView.DORMANT, knotHealth(), knotAt(i)); mend[i] = 0; }
        }
        feeding = -1;
    }

    // =========================================================================== feel and voice

    private void sound(Vec3 at, SoundEvent sound, float volume, float pitch) { e.level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch); }
    /** A line about the fight to everyone in it, once per fight. */
    void tell(String key) {
        if (!told.add(key)) return;
        for (ServerPlayer p : e.party.values()) SylarVoice.narrate(p, "endgame.heroesevolved.seal." + key);
    }
    private void tell(ServerPlayer p, String key) {
        if (told.add(key + "/" + p.getUUID())) SylarVoice.narrate(p, "endgame.heroesevolved.seal." + key);
    }

    // =========================================================================== the view, tests and cleanup

    SealView view() {
        int flags = (feint ? SealView.FEINT : 0) | (shattered ? SealView.SHATTERED : 0) | (slump > 0 && casting == null ? SealView.SLUMPED : 0)
                | (stagger > 0 ? SealView.STAGGERED : 0) | (airborne() ? SealView.AIRBORNE : 0) | (phase() == 3 ? SealView.STAR : 0) | (falling ? SealView.FALLING : 0);
        List<Integer> states = new ArrayList<>(); List<Float> health = new ArrayList<>(); List<Vec3> at = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            SealKnot k = knots[i];
            boolean live = k != null && !k.isRemoved();
            states.add(live ? k.state() : SealView.NONE); health.add(live ? k.getHealth() / k.getMaxHealth() : 0); at.add(knotAt(i));
        }
        return new SealView(action == null ? -1 : action.ordinal(), e.clock - actionStart, castTotal, flags, crash, stance, feeding, Math.min(1, drag),
                List.copyOf(states), List.copyOf(health), List.copyOf(at));
    }
    /** Seal Rush's target: whose turn it is of those a lane can reach, then the nearest. */
    private ServerPlayer rushTarget() {
        ServerPlayer best = null; double most = Double.MAX_VALUE; Vec3 body = dragon().position().multiply(1, 0, 1);
        for (ServerPlayer p : fighters()) {
            double s = p.position().multiply(1, 0, 1).distanceToSqr(body);
            int over = best == null ? 1 : spared(p) - spared(best);
            if ((over > 0 || over == 0 && s < most) && lane(p) != null) { most = s; best = p; }
        }
        return best;
    }
    /**
     * Where a charge at this fighter would stop: past them along a straight lane on solid island that climbs no cliff and
     * runs into no tower. Null when they are too near, too far, up in the air, or the lane can't reach them.
     */
    Vec3 lane(ServerPlayer p) {
        EnderDragon d = dragon(); Vec3 body = d.position(), flat = p.position().subtract(body).multiply(1, 0, 1); double far = flat.length();
        if (far < SealGeometry.RUSH_MIN || far > SealGeometry.RUSH_REACH || p.getY() > ground(p.getX(), p.getZ()) + 3 || Math.abs(p.getY() - body.y) > 8) return null;
        Vec3 heading = flat.normalize(); double want = far + SealGeometry.RUSH_OVER, reached = 0, last = body.y;
        for (double step = 1; step <= want; step++) {
            Vec3 at = body.add(heading.scale(step));
            if (!solid(at.x, at.z)) break;
            double g = ground(at.x, at.z);
            if (Math.abs(g - last) > 2.5 || !EndMoves.seen(e.level, body.add(0, 2, 0), new Vec3(at.x, g + 2, at.z))) break;
            last = g; reached = step;
        }
        if (reached < far) return null;
        Vec3 end = body.add(heading.scale(reached));
        return new Vec3(end.x, ground(end.x, end.z), end.z);
    }
    /** The admin console: the Seal's knots break (all of them in the first phase; the feeding one, a backfire, after). */
    String operatorBreak() {
        if (phase() == 1) {
            if (shattered) return "The Seal is already shattered this phase.";
            for (SealKnot k : knots.clone()) if (k != null && !k.isRemoved() && k.state() == SealView.WARDING) k.take(k.getHealth() + 1, null);
            if (!shattered) shatter(null);
            return "Broke every knot: the Seal shatters and the Dragon crashes.";
        }
        feeding = -1; feedTicks = 0;
        backfire(null);
        return "A feeding knot backfires: the Dragon crashes and takes a tenth of its health.";
    }
    /** The console's row of its moves by name, in the order a fight brings them. */
    public static final List<Move> OPERATOR = List.of(Move.RIFTDIVE, Move.BREATH, Move.STARFALL, Move.HARPOON, Move.SWEEP, Move.BITE, Move.TAIL, Move.BUFFET, Move.SCORCH, Move.RUSH, Move.ROAR, Move.LEAP,
            Move.UNDERTOW, Move.SNATCH, Move.MAELSTROM, Move.GALE, Move.UNMAKING, Move.SWOOP);
    /** The console's last button on that row, after the moves: its shackles, on the target and whoever is nearest them. */
    private String operatorShackles(ServerPlayer target) {
        ServerPlayer other = fighters().stream().filter(p -> p != target).min(java.util.Comparator.comparingDouble(p -> p.distanceToSqr(target))).orElse(null);
        if (!fighters().contains(target) || other == null) return "That needs the selected player and one more in the fight.";
        if (shackles.chains.stream().anyMatch(c -> c.holds(target) || c.holds(other))) return "One of them is chained already.";
        shackles.chain(target, other);
        return "It chains " + target.getScoreboardName() + " to " + other.getScoreboardName() + ".";
    }
    /** One move now, at {@code target}: put in the air or on the ground for it first, over the middle or a run-up from them. */
    String operator(int variant, ServerPlayer target) {
        if (variant == OPERATOR.size()) return operatorShackles(target);
        Move move = OPERATOR.get(variant);
        if (e.transition > 0) return "It is changing phase; wait for it to end.";
        if (!fighters().contains(target)) return "Select a player who is in the fight.";
        if (move == Move.SWEEP && java.util.Arrays.stream(knots).noneMatch(k -> k != null && !k.isRemoved() && k.state() == SealView.WARDING)) return "It has no chain left to tear off: that needs a knot still warding it.";
        if (move == Move.SWOOP && spires.climber() == null) return "Nobody is on a pillar with a crystal; use Put them on a linked pillar first.";
        interrupt();
        boolean flies = move.air || move == Move.UNMAKING;
        if (flies && !airborne()) liftTo(new Vec3(.5, e.data.floor + 25, .5));
        else if (!flies) {
            Vec3 away = dragon().position().subtract(target.position()).multiply(1, 0, 1);
            Vec3 at = island(target.position().add((away.lengthSqr() < 1 ? new Vec3(1, 0, 0) : away.normalize()).scale(move == Move.RUSH || move == Move.LEAP ? 18 : move == Move.SWEEP ? 13 : 9)));
            landAt(new Vec3(at.x, ground(at.x, at.z), at.z), SealGeometry.yaw(target.position().subtract(at)));
        }
        return start(move) ? "The Dragon begins: " + move.name().toLowerCase(java.util.Locale.ROOT) + "." : "It can't do that from here.";
    }
    /** For the admin console. */
    String status() {
        String doing = crash > 0 ? "down (" + crash + " ticks)" : stagger > 0 ? "staggered" : under ? "under the island" : casting != null ? "winding up " + casting.name().toLowerCase(java.util.Locale.ROOT)
                : playing != null ? playing.name().toLowerCase(java.util.Locale.ROOT) : airborne() ? "flying" : "on the ground";
        int warding = 0;
        for (SealKnot k : knots) if (k != null && !k.isRemoved() && k.state() == SealView.WARDING) warding++;
        return doing + "; " + warding + " of 4 chains hold it; " + shackles.status() + spires.status() + brood.live() + " Riftwing(s)";
    }
    /** Tests and previews: put it down on the ground facing {@code yaw}, ready to fight on foot. */
    public void landAt(Vec3 at, float yaw) {
        cancelAll(); chain.clear(); casting = null; crash = 0; stagger = 0; slump = 0;
        EnderDragon d = dragon(); d.setPos(at); d.setYRot(yaw); d.setYHeadRot(yaw); d.yBodyRot = yaw; d.setDeltaMovement(Vec3.ZERO);
        settle(Math.max(e.grounded, 400));
    }
    /** Tests and previews: up in the air again, hunting. */
    public void liftTo(Vec3 at) {
        cancelAll(); chain.clear(); casting = null; crash = 0; stagger = 0; slump = 0; e.grounded = 0;
        dragon().setPos(at); dragon().setDeltaMovement(Vec3.ZERO);
    }
    void clear() { pools.clear(); rings.clear(); bursts.clear(); fissures.clear(); under = false; playing = null; chased = null; brood.clear(); shackles.clear(); snatched = null; snatchTarget = null; letGo(); flung = null; blown.clear(); cancelAll(); }
    void cleanup() {
        clear();
        for (int i = 0; i < 4; i++) { if (knots[i] != null) knots[i].discard(); knots[i] = null; }
        spires.cleanup();
        for (ServerPlayer p : e.party.values()) p.removeEffect(ModItems.RIFTBRAND);
    }
}

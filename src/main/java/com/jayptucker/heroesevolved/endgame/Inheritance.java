package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.combat.BossScaling;
import com.jayptucker.heroesevolved.combat.Telegraphs;
import com.jayptucker.heroesevolved.combat.duel.Duel;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.sounds.PowerSounds;
import com.jayptucker.heroesevolved.sounds.PowerCue;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.story.actor.SwordMotion.Swing;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.jayptucker.heroesevolved.story.sylar.SylarVoice;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.endgame.InheritanceGeometry.*;

/**
 * Sylar after the reveal (docs/the-living-seal.md, "Inheritance"): <b>he still wears the Dragon</b>. Until December 22, 2026 he
 * hovered nine blocks off and cast flat shapes in a fixed order; now he fights hand to hand, as he does in the frozen city
 * ({@link Duel}), and more of the Dragon comes out of him as he loses: its claws over his hands, then its wings, then all of it,
 * standing behind him and doing what he does a beat later.
 * <p>
 * This holds the fight's state and its clock; his moves are {@link InheritanceMoves}, its numbers {@link InheritanceGeometry},
 * and {@link EndBattle} owns it from the moment he starts fighting until his last hit. It runs only on ticks his own time
 * runs ({@code EndBattle.bossTime}), so stopped time stops all of him.
 */
public final class Inheritance extends Duel {
    /** One blow as he made it, kept so an earlier second of him can make it again. */
    record Struck(Cut cut, Vec3 mark, Vec3 facing, Vec3 laneEnd, Vec3 from, Vec3 to) {}

    /** The second he does again: him, a moment ago, making the same string where he made it. */
    static final class Echo {
        final SylarEntity body;
        final List<Struck> string;
        int age;
        Echo(SylarEntity body, List<Struck> string) { this.body = body; this.string = string; }
    }

    /** A furrow running out through the ground. */
    static final class Furrow {
        final Vec3 from, to;
        final Set<UUID> hit;
        int age;
        Furrow(Vec3 from, Vec3 to, Set<UUID> hit) { this.from = from; this.to = to; this.hit = hit; }
    }

    /** Ground his breath left burning. */
    static final class Burn {
        final Vec3 at;
        int left = BURNS;
        Burn(Vec3 at) { this.at = at; }
    }

    /** The top of a tower, torn off and thrown: the room's own weapon, if anyone can turn it round. */
    static final class Stone implements BossLocks.Lockable {
        final Inheritance fight;
        final Vec3 from, hang, to;
        final int lands;
        /** Which of the throw's this is, for its drawing. */
        final int seed;
        int age, returning = -1;
        float turned;
        Vec3 turnedAt = Vec3.ZERO;
        Stone(Inheritance fight, Vec3 from, Vec3 hang, Vec3 to, int lands, int seed) {
            this.fight = fight; this.from = from; this.hang = hang; this.to = to; this.lands = lands; this.seed = seed;
        }
        Vec3 at() { return stone(from, hang, to, age, lands); }
        @Override public BossLocks.Lock lock() { return returning < 0 && age > TEARS / 3 ? BossLocks.Lock.ROOM_WEAPON : null; }
        @Override public Vec3 aimPoint() { return at(); }
        @Override public void answered(ServerPlayer player, BossLocks.Key key) { fight.turnStone(this, player, key.strong() ? 1 : 0.5F); }
        @Override public net.minecraft.world.entity.Entity body() { return fight.sylar; }
    }

    /** A fallen stone, standing: what there is to hide behind. */
    record Pile(Vec3 at, List<net.minecraft.core.BlockPos> cells) {}

    public final EndBattle.Encounter e;
    public final SylarEntity sylar;

    int rest = 30;
    /** The move winding up, its length, when each may come again, and how many of his other tricks since his claws. */
    @Nullable InheritanceMoves.Move casting;
    int castWindup, spells;
    final Map<String, Integer> ready = new HashMap<>();
    String last = "";
    /** Until when his body finishes the blow it is in, and the shape it shows now. */
    int holdSwing;
    private Swing shown = Swing.NONE;
    private float shownStance = -1;
    /** How strong the fighters are on average (combat/BossScaling). */
    float average = 1;
    /** Who has landed a charged blow on the move he is winding up. */
    final Set<UUID> heavies = new HashSet<>();
    /** A blow broke a move off: how long he staggers, and until when none can again. */
    int reeling, steadyUntil;
    /** A change of phase: ticks into it, or -1. */
    int changing = -1;

    /** The string he is making, blow by blow, and the last one he made. */
    private final List<Struck> making = new ArrayList<>();
    @Nullable Echo echo;
    int echoAt = 260;
    /** Where he has been. */
    private final ArrayDeque<Vec3> past = new ArrayDeque<>();
    /** Undoing his guard breaking: ticks into it, where from and to; done once. */
    int undoing = -1;
    Vec3 undoFrom = Vec3.ZERO, undoTo = Vec3.ZERO;
    boolean undone;

    /** Someone by the throat: who, how long, and how much their friends have done to free them. */
    @Nullable ServerPlayer held;
    int heldAge;
    float heldHurt;
    /** Someone being pulled down. */
    @Nullable ServerPlayer hauled;
    int haulAge = -1;
    Vec3 haulFrom = Vec3.ZERO;

    final List<Furrow> furrows = new ArrayList<>();
    final List<Burn> burns = new ArrayList<>();
    final List<Stone> stones = new ArrayList<>();
    final List<Pile> piles = new ArrayList<>();
    /** What he has caught or thrown back, by shot; the age of his catch when he aimed (or -1), and when the last one came to him. */
    final Map<net.minecraft.world.entity.projectile.Projectile, InheritanceGifts.Round> rounds = new java.util.LinkedHashMap<>();
    int aimsAt = -1, caughtAt;
    /** Rocks out of the ground, in his hand or on their way. */
    final List<InheritanceGifts.Rock> rocks = new ArrayList<>();
    /** Where the charge in someone's suit is about to be taken from; until when he has what he took, and how much longer he laughs. */
    final Map<UUID, Vec3> siphons = new HashMap<>();
    int chargedUntil, laughing, siphoned;
    /** When he last went for each of them with anything, whom the string in hand has gone for, and when his other hand is free again and which it used. */
    private final Map<UUID, Integer> wentFor = new HashMap<>();
    private final Set<UUID> strung = new HashSet<>();
    int otherHandAt = 160, handful;
    /** More of him, while they are out, and how many of this splitting have gone back into him whole (InheritanceCopies). */
    final List<InheritanceCopies.Copy> copies = new ArrayList<>();
    /** Where each stands and whom it is for, as marked when he began to split. */
    List<InheritanceCopies.Way> ways = List.of();
    int cameHome;
    /** How much longer all of him stands there mocking you, and when to say what to do about them. */
    int mocking, tellCopiesAt;
    /** When the last bullet broke on him (InheritanceGifts.turnsAside), so a stream of them draws one spray at a time. */
    int turnedAt = -1000;
    int stoneSeed;
    /** The lines his finger has drawn that haven't landed yet (InheritanceCrowd). */
    final List<InheritanceCrowd.Line> lines = new ArrayList<>();
    /** Whose power he is drawing out of them, for how long, how long since he saw them, and what their friends have done to him meanwhile. */
    @Nullable ServerPlayer prey;
    int preyAge, preyHidden;
    float preyHurt;
    /** Whose he has, and until when (the fight's clock). */
    @Nullable ServerPlayer robbed;
    int robbedUntil;

    /** In the air: ticks up there, how many dives, the dive in hand, and how near being dragged down. */
    int aloft = -1, dives, diveAge = -1;
    Vec3 diveFrom = Vec3.ZERO, diveIn = Vec3.ZERO, diveOut = Vec3.ZERO, diveTo = Vec3.ZERO;
    final Set<UUID> diveHit = new HashSet<>();
    float drag;
    /** Falling out of it, or down from his last word. */
    int falling = -1;
    Vec3 fallFrom = Vec3.ZERO, fallTo = Vec3.ZERO;
    int fallOpens;

    /** His breath, sweeping: ticks into it, from which way, and which way round. */
    int breathAge = -1, breathSide = 1;
    final Map<UUID, Integer> scorched = new HashMap<>();

    /** Inside his wings: ticks in there, and how near they are to breaking; and until when torn wings won't carry him. */
    int cocoon = -1;
    float shell;
    int tornUntil;

    /** The Dragon behind him: what it does, how far into it, and where. */
    @Nullable Ghost ghost;
    int ghostAge;
    Vec3 ghostAt = Vec3.ZERO, ghostTo = Vec3.ZERO;
    /** Ticks since the ribs began to rise, or -1; and into All the Endings, or -1. */
    int ribs = -1, ending = -1;
    /** Who is inside the ribs. */
    private final Set<UUID> inside = new HashSet<>();

    /** The power he studied before this (story/sylar/SylarStalk), until its first blow shows him he had it wrong. */
    @Nullable ResourceLocation studied;
    /** Lines he has already said and things he has already been seen to do. */
    final Set<String> told = new HashSet<>();

    Inheritance(EndBattle.Encounter e, SylarEntity sylar) {
        super(e.level, sylar);
        this.e = e;
        this.sylar = sylar;
        facing = flat(sylar.getLookAngle());
        sylar.setNoGravity(false);
        // A hard enough push moves him, as it does in the frozen city; it never puts him off the island (kept()).
        sylar.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.6);
        body(Swing.PROWL, 0);
    }

    // ------------------------------------------------------------------
    // The duel, on this island
    // ------------------------------------------------------------------

    @Override public List<ServerPlayer> fighters() { return e.fighters(); }

    /** His blows are for the players: Peter and Claire step out of the marks, and nothing of his would count on them. */
    @Override public List<LivingEntity> foes(Vec3 at, double radius) {
        List<LivingEntity> out = new ArrayList<>();
        double most = radius + 6;
        for (ServerPlayer p : fighters()) if (p != held && p.position().distanceToSqr(at) <= most * most) out.add(p);
        return out;
    }

    @Override protected void swing(Swing swing, int windup) { shown = swing; sylar.swing(swing, windup); }

    /** His body between blows: a new shape only when it changes. */
    void body(Swing swing, int windup) { if (shown != swing && !(swing == Swing.PROWL && sylar.unbound().gesturing())) swing(swing, windup); }

    @Override protected void showStance(float share) { if (share != shownStance) { shownStance = share; sylar.stance(share); } }

    /** The ground under {@code at}: the nearest below, then the island's own. */
    @Override public Vec3 floor(Vec3 at) {
        double y = stand(at.x, at.y + 0.5, at.z);
        return new Vec3(at.x, y, at.z);
    }

    @Override protected double stand(double x, double y, double z) {
        var hit = level.clip(new ClipContext(new Vec3(x, y + 2, z), new Vec3(x, y - 24, z), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, body));
        if (hit.getType() == HitResult.Type.BLOCK && !hit.isInside()) return hit.getLocation().y;
        return EndGeometry.waveHeight(level, x, z, e.data.floor) - 0.1;
    }

    /** Whether there is ground to stand on at {@code at}, not far below. */
    boolean grounded(Vec3 at) {
        return level.clip(new ClipContext(at.add(0, 2, 0), at.add(0, -7, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, body)).getType() == HitResult.Type.BLOCK;
    }

    /** Never over the edge, and never out past the ribs: as far toward it as he may go. */
    @Override public Vec3 safe(Vec3 to) {
        Vec3 from = body.position();
        for (int i = 0; i <= 8; i++) {
            Vec3 at = to.lerp(from, i / 8.0);
            if (within(at, 1)) return at;
        }
        return from;
    }

    double reach() { return ribs >= 0 ? RIBS : FOLLOWS; }

    @Override protected boolean within(Vec3 next, double margin) {
        Vec3 c = anchor();
        return Math.hypot(next.x - c.x, next.z - c.z) <= reach() - margin && grounded(next);
    }

    @Override protected Vec3 anchor() { return EndGeometry.center(e.data.floor); }

    // ------------------------------------------------------------------
    // Several of them at once (the user, December 23, 2026: he "can handle multiple targets at once during the end fight")
    // ------------------------------------------------------------------

    /** He goes for {@code p} with something: it is the others' turn after. */
    void went(@Nullable ServerPlayer p) { if (p != null) wentFor.put(p.getUUID(), ticks); }

    /** How long he has left {@code p} alone. */
    int neglected(ServerPlayer p) { return ticks - wentFor.getOrDefault(p.getUUID(), 0); }

    /** Whoever he has left alone longest within {@code reach} of him, that isn't {@code than} or in his hand; null with nobody else there. */
    @Nullable ServerPlayer another(@Nullable ServerPlayer than, double reach) {
        ServerPlayer out = null;
        for (ServerPlayer p : fighters())
            if (p != than && p != held && p != hauled && p.distanceTo(body) <= reach && (out == null || neglected(p) > neglected(out))) out = p;
        return out;
    }

    /** Where {@code p} will be {@code ticks} from now if they go on as they are: what answers somebody who never stops running. */
    Vec3 ahead(ServerPlayer p, int ticks) {
        Vec3 step = p.getKnownMovement().multiply(1, 0, 1);
        double fast = step.length();
        if (fast < 0.04) return p.position();
        Vec3 to = p.position().add(step.scale(Math.min(1, LEADS_MOST / fast) * ticks * LEADS));
        return within(to, 0) ? to : p.position();
    }

    /** Against more than a couple of them his leaps and dashes come down where they are running to. */
    @Override protected Vec3 leads(ServerPlayer t, Cut cut) {
        return Crowd.press(fighters().size()) > 0 && t.distanceTo(body) > 5 ? ahead(t, cut.windup()) : t.position();
    }

    /** A long blow later in a string goes for somebody in reach that string hasn't gone for yet: the nearest of them. */
    @Override protected @Nullable ServerPlayer aim(Cut cut, boolean first) {
        ServerPlayer t = super.aim(cut, first);
        if (first) strung.clear();
        else if (t != null && cut.windup() >= TURNS_TO && cut.shape() != Shape.ROUND) {
            double reach = cut.shape() == Shape.SLAM || cut.shape() == Shape.DASH ? cut.step() : cut.step() + cut.reach(), best = Double.MAX_VALUE;
            ServerPlayer next = null;
            for (ServerPlayer p : fighters()) {
                double d = p.distanceTo(body);
                if (d > reach || d >= best || Math.abs(p.getY() - body.getY()) > 2.6 || strung.contains(p.getUUID())) continue;
                best = d;
                next = p;
            }
            if (next != null) t = next;
        }
        if (t != null) strung.add(t.getUUID());
        went(t);
        return t;
    }

    /** For somebody else he comes all the way round; the one he was on can still get round him. */
    @Override protected double turns(boolean other) { return other ? Math.PI : super.turns(false); }

    @Override protected void drawMark(Cut cut) {
        making.add(new Struck(cut, mark, facing, laneEnd, cutFrom, cutTo));
        warn(cut, mark, facing, laneEnd, sylar, false);
    }

    @Override protected void drawCut(Cut cut) { blow(cut, mark, facing, laneEnd, sylar, false); }

    /** The ground opens where {@code cut} is going to land, and whoever watches for marks is told. */
    void warn(Cut cut, Vec3 at, Vec3 way, Vec3 end, SylarEntity by, boolean echo) {
        SetPiecePayload.sendSeeded(level, Piece.INHERIT_MARK, at, end(cut, at, way, end), size(cut), by, 0, seed(cut, cut.windup(), echo));
        switch (cut.shape()) {
            case LANE, DASH -> Telegraphs.lane(level, at, end, cut.width(), cut.windup());
            case SLAM, ROUND -> Telegraphs.circle(level, at, cut.reach(), cut.windup());
            case WEDGE, SCYTHE -> {
                double half = Math.cos(Math.min(Math.PI, cut.width() + 0.1));
                Telegraphs.area(level, at, cut.reach() + 1, p -> {
                    Vec3 to = p.subtract(at);
                    double flat = Math.hypot(to.x, to.z);
                    return flat <= cut.reach() + 0.5 && flat >= cut.inner() - 0.4 && (flat < 0.6 || (to.x * way.x + to.z * way.z) / flat >= half);
                }, cut.windup());
            }
        }
    }

    void blow(Cut cut, Vec3 at, Vec3 way, Vec3 end, SylarEntity by, boolean echo) {
        SetPiecePayload.sendSeeded(level, Piece.INHERIT_BLOW, at, end(cut, at, way, end), size(cut), by, 0, seed(cut, cut.swing().ordinal(), echo));
        float pitch = echo ? 1.5F : 1;
        Vec3 mid = at.add(way.scale(Math.min(3, cut.reach() / 2))).add(0, 1, 0);
        switch (cut.swing()) {
            case POUNCE -> {
                sound(at, SoundEvents.GENERIC_EXPLODE.value(), 0.9F, 0.7F * pitch);
                sound(at, SoundEvents.DEEPSLATE_BREAK, 1.6F, 0.5F * pitch);
                CameraShakePayload.sendAround(level, at, 26, 0.6F, 10);
            }
            case TALON_BOTH -> {
                sound(mid, SoundEvents.RAVAGER_ATTACK, 1.3F, 0.6F * pitch);
                sound(mid, SoundEvents.DEEPSLATE_BREAK, 1.6F, 0.6F * pitch);
                CameraShakePayload.sendAround(level, at, 20, 0.45F, 8);
            }
            case WINGBLADE -> {
                sound(mid, SoundEvents.ENDER_DRAGON_FLAP, 2, 0.75F * pitch);
                sound(mid, SoundEvents.TRIDENT_RIPTIDE_2.value(), 1.1F, 0.7F * pitch);
                CameraShakePayload.sendAround(level, at, 22, 0.4F, 8);
            }
            case TAIL -> {
                sound(mid, SoundEvents.RAVAGER_STEP, 1.8F, 0.5F * pitch);
                sound(mid, SoundEvents.PLAYER_ATTACK_SWEEP, 1.4F, 0.5F * pitch);
            }
            default -> {
                sound(mid, SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, 0.75F * pitch);
                sound(mid, SoundEvents.RAVAGER_ATTACK, 0.8F, 1.3F * pitch);
            }
        }
    }

    /** What a mark or a blow's piece carries: its far end, its size, and its shape, inner edge and {@code value} packed into the seed. */
    private static Vec3 end(Cut cut, Vec3 at, Vec3 way, Vec3 end) {
        return cut.shape() == Shape.LANE || cut.shape() == Shape.DASH ? end : at.add(way.scale(cut.reach()));
    }
    private static float size(Cut cut) { return (float) (cut.shape() == Shape.SLAM || cut.shape() == Shape.ROUND ? cut.reach() : cut.width()); }
    /** Shape in the low three bits, {@code value} (a windup, or a swing) in the next eight, the inner edge in quarters of a block, and whether it is an earlier second's. */
    public static int seed(Cut cut, int value, boolean echo) { return seed(cut.shape(), value, cut.inner(), echo); }
    public static int seed(Shape shape, int value, double inner, boolean echo) {
        return shape.ordinal() | (value & 255) << 3 | (int) Math.round(inner * 4) << 11 | (echo ? 1 << 18 : 0);
    }
    public static Shape shape(int seed) { return Shape.values()[seed & 7]; }
    public static int value(int seed) { return seed >> 3 & 255; }
    public static float inner(int seed) { return (seed >> 11 & 127) / 4F; }
    public static boolean echoed(int seed) { return (seed >> 18 & 1) != 0; }

    @Override protected void drawLeap() {
        SetPiecePayload.send(level, Piece.INHERIT_LEAP, body.position(), cutTo, 1, sylar);
        sound(body.position(), SoundEvents.RAVAGER_ROAR, 0.7F, 1.4F);
        sound(body.position(), SoundEvents.DEEPSLATE_BREAK, 1.2F, 0.7F);
    }

    /** What his blows are worth to these fighters. */
    float strength() { return BossScaling.blowScale(average) * Crowd.cuts(fighters().size()) * (1 + 0.08F * (e.phase - 1)) * Math.max(supercharge, ticks < chargedUntil ? SIPHON_CHARGED : 1); }

    /** What he drew out of their suits before the fight (FreeEnergy), as what his blows are worth for it: 1 without any. */
    float supercharge = 1;
    private int chargedAt;

    void supercharge(float worth) {
        if (worth <= 1) return;
        supercharge = worth;
        sylar.supercharged(true);
        chargedAt = ticks;
    }

    /** All of it goes out of him into the ground. It is nobody's blow: it hurts no one. */
    private void ground() {
        supercharge = 1;
        sylar.supercharged(false);
        Vec3 chest = body.position().add(0, 1.2, 0);
        SetPiecePayload.send(level, Piece.INHERIT_GROUNDED, floor(body.position()), chest, 1, sylar);
        PowerSounds.play(level, chest, "electrokinesis", PowerCue.HEAVY, 2);
        sound(chest, SoundEvents.BEACON_DEACTIVATE, 1.6F, 1.3F);
        warnOnce("grounded");
    }

    @Override public void harm(LivingEntity foe, float damage, boolean heavy) {
        if (foe instanceof ServerPlayer p) EndMoves.hit(e, p, damage * strength(), heavy);
    }

    @Override protected void push(LivingEntity foe, Vec3 way) { throwOff(foe, way); }

    static void throwOff(LivingEntity foe, Vec3 way) { foe.setDeltaMovement(way); foe.hurtMarked = true; }

    @Override protected void drawTurned(ServerPlayer p, Vec3 at, Vec3 from) {
        SetPiecePayload.sendSeeded(level, Piece.INHERIT_CLASH, at, at.add(flat(from.subtract(p.position()))), 1, p, 0, 0);
        CameraShakePayload.sendAround(level, at, 6, 0.3F, 5);
        sound(at, SoundEvents.SHIELD_BLOCK, 1.2F, 1.2F);
        sound(at, SoundEvents.ANVIL_PLACE, 0.6F, 1.5F);
        if (tell("turned")) for (ServerPlayer q : party()) SylarVoice.say(q, "endgame.heroesevolved.sylar.say.turned");
    }

    @Override protected void drawSlipped(ServerPlayer p) {
        Vec3 at = p.getBoundingBox().getCenter();
        SetPiecePayload.sendSeeded(level, Piece.INHERIT_CLASH, at, sylar.getBoundingBox().getCenter(), 1, p, 0, 1);
        sound(at, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 1.4F);
    }

    @Override public float whole() { return sylar.getMaxHealth() * GUARD_SHARE * Crowd.guard(fighters().size()) * (float) Math.min(GUARD_MOST, Math.pow(GUARD_LEARNS, breaks)); }
    @Override protected int stanceKeeps() { return 80; }
    @Override protected float stanceBack() { return 0.006F; }
    @Override protected boolean steady() { return changing >= 0 || undoing >= 0 || falling >= 0; }

    // ------------------------------------------------------------------
    // Everyone here
    // ------------------------------------------------------------------

    List<ServerPlayer> party() { return e.party.values().stream().filter(p -> p.level() == level).toList(); }

    /** The first time {@code what} happens. */
    boolean tell(String what) { return told.add(what); }
    boolean told(String what) { return told.contains(what); }

    /** A line of what to do, the first time only. */
    void warnOnce(String what) {
        if (tell("warn." + what)) for (ServerPlayer p : party()) SylarVoice.warn(p, "endgame.heroesevolved.sylar.warn." + what);
    }

    void sayOnce(String what) {
        if (tell("say." + what)) for (ServerPlayer p : party()) SylarVoice.say(p, "endgame.heroesevolved.sylar.say." + what);
    }

    /** Puts {@code p} at {@code at} this tick, still, and never counted as falling. */
    static void put(ServerPlayer p, Vec3 at) {
        if (p.position().distanceToSqr(at) > 0.0025) {
            p.teleportTo(p.serverLevel(), at.x, at.y, at.z, Set.of(net.minecraft.world.entity.RelativeMovement.X_ROT, net.minecraft.world.entity.RelativeMovement.Y_ROT), 0, 0);
            // Some fake players (game tests, other mods) ignore teleports: put them there by hand.
            if (p.position().distanceToSqr(at) > 0.04) p.setPos(at);
        }
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        p.fallDistance = 0;
        com.jayptucker.heroesevolved.ability.Airborne.moved(p);
    }

    boolean dampened() { return Dampening.dampened(sylar); }

    @Override protected List<ServerPlayer> prefers(List<ServerPlayer> fighters) { return sylar.unbound().prefers(fighters); }

    /** Between moves with his feet his own: nothing in hand, nothing still going on, nobody by the throat. */
    private boolean idle() {
        return !e.still && changing < 0 && undoing < 0 && falling < 0 && broken <= 0 && reeling <= 0 && held == null && haulAge < 0 && prey == null && laughing <= 0
                && mocking <= 0 && cocoon < 0 && aloft < 0 && breathAge < 0 && ending < 0 && casting == null && recover <= 0;
    }

    /** This island, for getting loose on it (story/sylar/Unbound). */
    final com.jayptucker.heroesevolved.story.sylar.Unbound.Ring ring = new com.jayptucker.heroesevolved.story.sylar.Unbound.Ring() {
        @Override public List<ServerPlayer> fighters() { return Inheritance.this.fighters(); }
        @Override public boolean idle() { return Inheritance.this.idle(); }
        @Override public boolean within(Vec3 at) { return Inheritance.this.within(at, 1.5); }
        @Override public Vec3 floor(Vec3 at) { return Inheritance.this.floor(at); }
        @Override public Vec3 middle() { return Inheritance.this.floor(anchor().add(0, 12, 0)); }
    };

    // ------------------------------------------------------------------
    // Every tick of his own time
    // ------------------------------------------------------------------

    void tick() {
        ticks++;
        past.addLast(body.position());
        while (past.size() > UNDO_BACK) past.removeFirst();
        if (ticks % 40 == 1) size();
        if (ribs >= 0) ribs();
        InheritanceMoves.tickLanding(this);
        tickEcho();
        tickGhost();
        kept();
        InheritanceCopies.tick(this);
        InheritanceGifts.tickOtherHand(this);
        InheritanceCrowd.tick(this);
        if (changing >= 0) { change(); return; }
        if (undoing >= 0) { undo(); return; }
        if (falling >= 0) { fall(); return; }
        if (broken > 0) { stay(); tickStance(); return; }
        tickStance();
        if (reeling > 0) { stay(); if (--reeling == 0) rest = Math.max(rest, 10); return; }
        if (held != null) { InheritanceMoves.tickHeld(this); return; }
        if (haulAge >= 0) { InheritanceMoves.tickHaul(this); return; }
        if (prey != null) { InheritanceCrowd.tickHunger(this); return; }
        if (laughing > 0) { InheritanceGifts.tickLaugh(this); return; }
        if (mocking > 0) { InheritanceCopies.tickMock(this); return; }
        if (cocoon >= 0) { InheritanceMoves.tickCocoon(this); return; }
        if (aloft >= 0) { InheritanceMoves.tickAloft(this); return; }
        if (breathAge >= 0) { InheritanceMoves.tickBreath(this); return; }
        if (ending >= 0) { InheritanceMoves.tickEnding(this); return; }
        if (casting != null) { InheritanceMoves.tickCast(this); return; }
        List<ServerPlayer> fighters = fighters();
        ServerPlayer near = nearest();
        if (near == null || e.still) { stay(); if (ticks > holdSwing) body(Swing.PROWL, 0); return; }
        if (recover > 0) {
            // The breath after a string: bent over his own claws, and open.
            stay();
            body(Swing.SPENT, 0);
            if (--recover == 0 && echoDue()) startEcho();
            return;
        }
        if (ticks > holdSwing) body(Swing.PROWL, 0);
        if (greed(fighters, 13, 120)) rest = Math.min(rest, 3);
        circle(near, keeps(e.phase), pace(e.phase), RUNS);
        // (Said once what he called them has had its time in the box, which would be under it.)
        if (supercharge > 1 && ticks - chargedAt > com.jayptucker.heroesevolved.story.dialogue.Speech.LINGER + 10) warnOnce("supercharged");
        // With their charge in him he can hardly stand still.
        if (supercharge > 1 && ticks % 2 == 0) rest--;
        if (--rest > 0) return;
        InheritanceMoves.choose(this, fighters);
    }

    /** Whatever pushes him, he stays on the island: a push stops at the edge, and he is never left below it. */
    private void kept() {
        if (aloft >= 0 || ending >= 0 || falling >= 0 || changing >= 0) return;
        Vec3 at = body.position(), v = body.getDeltaMovement();
        if (at.y < anchor().y - 9 || at.y < level.getMinBuildHeight() + 4) {
            Vec3 back = at;
            for (Vec3 was : past) if (grounded(was)) back = was;
            if (!grounded(back)) back = floor(anchor().add(0, 12, 0));
            place(back);
            return;
        }
        if (Math.hypot(v.x, v.z) > 0.05 && body.onGround() && !grounded(at.add(v.x * 4, 0, v.z * 4))) body.setDeltaMovement(0, Math.min(v.y, 0), 0);
    }

    /** He keeps where he is, and lets a hard push move him. */
    void stay() {
        body.getNavigation().stop();
        Vec3 v = body.getDeltaMovement();
        if (Math.hypot(v.x, v.z) < 0.32 && body.onGround()) still();
    }

    /** What the island goes on doing while he is stopped: ground that burns where time still runs. */
    void ground(boolean his) { InheritanceMoves.tickBurns(this); }

    private void size() {
        float weight = 0;
        int count = 0;
        for (ServerPlayer p : fighters()) { weight += BossScaling.strength(p, SealGeometry.BASELINE_LEVEL); count++; }
        if (count > 0) average = weight / count;
    }

    // ------------------------------------------------------------------
    // What lands on him
    // ------------------------------------------------------------------

    /** How much more or less a blow of anyone's does to him now. */
    float open(DamageSource source) {
        if (broken <= 0 || changing >= 0) return open();
        // The light in his chest, with nothing in front of it.
        float key = BossLocks.hitFactor(source, BossLocks.Lock.WEAK_POINT);
        return open() * (key >= BossLocks.STRONG_HITS ? CHEST_STRONG : key >= BossLocks.GOOD_HITS ? CHEST_GOOD : 1);
    }

    private float open() {
        if (changing >= 0) return 0;
        if (cocoon >= 0) return 0.15F;
        return broken > 0 ? 1.5F : undoing >= 0 ? 1 : reeling > 0 || laughing > 0 || mocking > 0 ? 1.25F : recover > 0 ? 1.15F : 1;
    }

    /** A blow of {@code dealt} landed on him. */
    void struckBy(DamageSource source, float dealt, boolean charged) {
        ServerPlayer by = source.getEntity() instanceof ServerPlayer p ? p : null;
        if (by != null && studied != null && studied.equals(com.jayptucker.heroesevolved.ability.service.PlayerAbilityService.getData(by).assignedPower().map(k -> k.getKey()).orElse(null)) && !BossLocks.plain(source)) {
            // He had read up on this one (SylarStalk). They have learned something since.
            studied = null;
            wear(0.5F);
            for (ServerPlayer p : party()) SylarVoice.say(p, "endgame.heroesevolved.sylar.say.studied");
        }
        if (cocoon >= 0) { crack(dealt * BossLocks.hitFactor(source, BossLocks.Lock.SHIELD) / 0.15F / (sylar.getMaxHealth() * COCOON_SHARE)); return; }
        if (aloft >= 0) { drag(dealt * BossLocks.hitFactor(source, BossLocks.Lock.OUT_OF_REACH) / (sylar.getMaxHealth() * DRAG_SHARE)); return; }
        if (held != null && source.getEntity() != held) {
            heldHurt += dealt / sylar.getMaxHealth();
            if (heldHurt >= FREED) { InheritanceMoves.letGo(this, true); return; }
        }
        if (prey != null && by != null && by != prey) { InheritanceCrowd.struck(this, by, dealt / sylar.getMaxHealth(), charged); if (prey == null) return; }
        if (undoing >= 0) { if (undoing > UNDO / 3 && sylar.position().distanceTo(undoTo) < UNDO_CATCH + 2) caught(); return; }
        if (charged && casting != null && casting.breakable() && ticks >= steadyUntil && together(by)) { stagger(REELS); return; }
        // The Dragon's hide: steel wears it slowly, a power as it should, and one that opens things faster still.
        float key = BossLocks.hitFactor(source, BossLocks.Lock.SHIELD);
        struck(dealt * (key > 1 ? 1 + (key - 1) * GUARD_KEYS : key), charged, recover > 0);
    }

    /**
     * A charged blow of {@code by}'s that took nothing off him, because it landed on top of a friend's or he had already lost as
     * much as he can at a time. A crowd breaks his moves off by being on him together, so it counts towards that and no more.
     */
    void jolt(ServerPlayer by) {
        if (Crowd.together(fighters().size()) < 2) return;
        if (prey != null) { if (by != prey) InheritanceCrowd.struck(this, by, 0, true); }
        else if (casting != null && casting.breakable() && ticks >= steadyUntil && cocoon < 0 && aloft < 0 && undoing < 0 && together(by)) stagger(REELS);
    }

    /** A charged blow of {@code by}'s on what he is winding up: whether that is as many of them as it takes ({@link Crowd#together}). */
    boolean together(@Nullable ServerPlayer by) {
        boolean first = heavies.add(by == null ? sylar.getUUID() : by.getUUID());
        if (heavies.size() >= Crowd.together(fighters().size())) return true;
        if (!first) return false;
        // It rocks him, and he goes on: one more of them.
        Vec3 chest = body.position().add(0, 1.3, 0);
        SetPiecePayload.sendSeeded(level, Piece.INHERIT_CLASH, chest, chest.add(facing), 0.7F, sylar, 0, 2);
        sound(chest, SoundEvents.RAVAGER_HURT, 0.8F, 1.2F);
        return false;
    }

    /** What an aimed power can answer about him now, or null. */
    @Nullable BossLocks.Lock lock() {
        if (changing >= 0 || falling >= 0 || undoing >= 0 || broken > 0 || ending >= 0) return null;
        return aloft >= 0 ? BossLocks.Lock.OUT_OF_REACH : BossLocks.Lock.SHIELD;
    }

    void answered(ServerPlayer player, BossLocks.Key key) {
        float share = key.strong() ? BossLocks.STRONG_AIMED : BossLocks.GOOD_AIMED;
        if (cocoon >= 0) crack(share); else if (aloft >= 0) drag(share); else wear(share * GUARD_AIMED);
    }

    private void crack(float share) {
        if (share <= 0 || cocoon < 0) return;
        shell += share;
        sound(body.position(), SoundEvents.TURTLE_EGG_CRACK, 1.4F, 0.6F + shell * 0.4F);
        if (shell >= 1) InheritanceMoves.shellBreaks(this);
    }

    void drag(float share) {
        if (share <= 0 || aloft < 0) return;
        drag += share;
        if (drag >= 1) InheritanceMoves.draggedDown(this);
    }

    /** A move of his is broken off by a charged blow. */
    void stagger(int ticksOpen) {
        steadyUntil = ticks + STEADY;
        cancel();
        reeling = ticksOpen;
        swing(Swing.FLINCH, ticksOpen);
        Vec3 chest = body.position().add(0, 1.3, 0);
        SetPiecePayload.sendSeeded(level, Piece.INHERIT_CLASH, chest, chest.add(facing), 1.2F, sylar, 0, 2);
        sound(chest, SoundEvents.RAVAGER_HURT, 1.1F, 0.8F);
    }

    // ------------------------------------------------------------------
    // His guard
    // ------------------------------------------------------------------

    /** His guard goes. Once, from the second phase on, he takes it back, and can be caught where he does. */
    @Override protected void breakOpen() {
        if (broken > 0 || changing >= 0) return;
        breaks++;
        if (e.phase >= 2 && !undone && !dampened() && aloft < 0 && ending < 0 && past.size() >= UNDO_BACK) { startUndo(); return; }
        boolean charged = supercharge > 1;
        down(BROKEN, 0);
        sayOnce("broken");
        // (With their charge in him, ground() says it.)
        if (!charged) warnOnce("broken");
    }

    /** Down on one knee for {@code open} ticks, whatever he was doing put away. {@code how}: 0 worn through, 1 caught, 2 chained, 3 out of breath. */
    void down(int open, int how) {
        cancel();
        InheritanceCopies.gone(this);
        InheritanceCrowd.giveBack(this);
        clearWorks();
        if (supercharge > 1) { ground(); open += GROUNDED; }
        broken = open;
        stance = 1;
        showStance(1);
        recover = reeling = 0;
        body.getNavigation().stop();
        body.setNoGravity(false);
        body(Swing.KNEEL, 0);
        Vec3 chest = body.position().add(0, 1.25, 0);
        SetPiecePayload.sendSeeded(level, Piece.INHERIT_BROKEN, chest, chest.add(facing), 1, sylar, 0, how | open << 3);
        CameraShakePayload.sendAround(level, chest, 32, 0.6F, 12);
        sound(chest, SoundEvents.SHIELD_BREAK, 1.5F, 0.55F);
        sound(chest, SoundEvents.RAVAGER_STUNNED, 1.3F, 0.7F);
        sound(chest, SoundEvents.BELL_RESONATE, 1.2F, 0.6F);
        e.broadcast();
    }

    @Override protected void stoodUp() {
        rest = 14;
        // He gets up with a beat of his wings, or of nothing yet: nobody is hurt by it, and nobody is still on top of him.
        for (LivingEntity foe : foes(body.position(), 3)) if (foe.distanceTo(body) < 3.5) throwOff(foe, flat(foe.position().subtract(body.position())).scale(0.7).add(0, 0.25, 0));
        body(Swing.PROWL, 0);
        sound(body.position(), SoundEvents.RAVAGER_ROAR, 0.8F, 1.1F);
        e.broadcast();
    }

    private void startUndo() {
        undone = true;
        cancel();
        undoing = 0;
        undoFrom = body.position();
        undoTo = floor(past.getFirst());
        stance = 0.99F;
        body.setNoGravity(true);
        body(Swing.KNEEL, 0);
        SetPiecePayload.sendSeeded(level, Piece.INHERIT_UNDO, undoFrom, undoTo, 1, sylar, 0, UNDO);
        Telegraphs.circle(level, undoTo, 1, UNDO);
        sound(undoFrom, SoundEvents.SHIELD_BREAK, 1.2F, 0.6F);
        sound(undoTo, SoundEvents.BELL_RESONATE, 1.6F, 1.7F);
        sound(undoTo, SoundEvents.BEACON_DEACTIVATE, 1.2F, 1.6F);
        for (ServerPlayer p : party()) SylarVoice.sayNow(p, "endgame.heroesevolved.sylar.say.undo");
        warnOnce("undo");
        e.broadcast();
    }

    /** Going back over the last three seconds of himself to where his guard was whole. */
    private void undo() {
        undoing++;
        float k = Beats.move(undoing, 8, UNDO, Beats.Ease.DRIVE);
        List<Vec3> way = List.copyOf(past);
        // The tail of the past is this kneeling itself: walk back from where it broke.
        int from = Math.max(0, way.size() - 1 - undoing), at = Math.round(from * (1 - k));
        Vec3 to = way.isEmpty() ? undoTo : undoFrom.lerp(undoTo, k).lerp(way.get(Math.clamp(at, 0, way.size() - 1)), 0.5 * Math.sin(k * Math.PI));
        place(new Vec3(to.x, Math.max(to.y, stand(to.x, to.y + 1, to.z)), to.z));
        turn(nearest(), 12);
        if (undoing < UNDO) return;
        undoing = -1;
        body.setNoGravity(false);
        stance = UNDO_LEAVES;
        showStance(stance);
        rest = 8;
        body(Swing.PROWL, 0);
        SetPiecePayload.sendSeeded(level, Piece.INHERIT_CLASH, body.position().add(0, 1.2, 0), body.position().add(0, 2.2, 0), 1.2F, sylar, 0, 3);
        e.broadcast();
    }

    /** Someone was waiting where he came back to. */
    private void caught() {
        undoing = -1;
        place(undoTo);
        down(CAUGHT, 1);
        for (ServerPlayer p : party()) SylarVoice.sayNow(p, "endgame.heroesevolved.sylar.say.caught");
    }

    /** An altar's chains have him: whatever he was doing, he is on his knees. */
    void chained(Vec3 altar) {
        if (aloft >= 0 || ending >= 0 || airborne) { drop(CHAINED); return; }
        down(CHAINED, 2);
    }

    // ------------------------------------------------------------------
    // Out of the air
    // ------------------------------------------------------------------

    /** He falls out of the air, and is down for {@code open} ticks. */
    void drop(int open) {
        cancel();
        clearWorks();
        falling = 0;
        fallOpens = open;
        fallFrom = body.position();
        Vec3 under = safe(new Vec3(fallFrom.x, fallFrom.y - 1, fallFrom.z));
        fallTo = floor(grounded(under) ? under : new Vec3(under.x, e.data.floor, under.z));
        body(Swing.TUMBLE, 0);
        body.setNoGravity(true);
        e.broadcast();
    }

    private void fall() {
        float k = ++falling / (float) FALLS;
        place(fallFrom.lerp(fallTo, k * k));
        if (falling < FALLS) return;
        falling = -1;
        body.setNoGravity(false);
        Vec3 at = body.position();
        SetPiecePayload.sendSeeded(level, Piece.INHERIT_BLOW, at, at.add(facing.scale(4)), 4, sylar, 0, seed(Shape.SLAM, Swing.POUNCE.ordinal(), 0, false));
        sound(at, SoundEvents.GENERIC_EXPLODE.value(), 1, 0.7F);
        down(fallOpens, 0);
    }

    // ------------------------------------------------------------------
    // A second of him, again
    // ------------------------------------------------------------------

    /** A string begins: what he is about to do is what he may do twice. */
    void newString() { making.clear(); }

    private boolean echoDue() { return echo == null && copies.isEmpty() && ticks >= echoAt && making.size() >= 2 && !dampened() && ending < 0; }

    private void startEcho() {
        SylarEntity past = ModEntities.SYLAR.get().create(level);
        if (past == null) return;
        Vec3 at = making.getFirst().from();
        past.moveTo(at.x, at.y, at.z, body.getYRot(), 0);
        past.beginEcho(e.phase);
        if (!level.addFreshEntity(past)) return;
        echo = new Echo(past, List.copyOf(making));
        echoAt = ticks + Crowd.rest(echoEvery(e.phase), fighters().size());
        faceEcho(echo, making.getFirst().facing());
        SetPiecePayload.sendSeeded(level, Piece.INHERIT_TEAR, at, at.add(making.getFirst().facing()), 1, past, 0, ECHO_AFTER);
        sound(at, SoundEvents.BELL_RESONATE, 1.4F, 1.9F);
        sound(at, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.4F, 0.6F);
        sayOnce("echo");
        warnOnce("echo");
        // His other self has the floor: he waits a little longer himself, less each phase.
        rest = Math.max(rest, 44 - 14 * e.phase);
    }

    private static void faceEcho(Echo x, Vec3 way) {
        float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        x.body.setYRot(yaw); x.body.setYHeadRot(yaw); x.body.yBodyRot = yaw;
    }

    private void tickEcho() {
        Echo x = echo;
        if (x == null) return;
        if (x.body.isRemoved()) { echo = null; return; }
        int t = ++x.age - ECHO_AFTER, over = x.string.getLast().cut().lands() + ECHO_FADES;
        for (Struck s : x.string) {
            int age = t - s.cut().at();
            if (age == 0) {
                faceEcho(x, s.facing());
                x.body.swing(s.cut().swing(), s.cut().windup());
                warn(s.cut(), s.mark(), s.facing(), s.laneEnd(), x.body, true);
            }
            if (age < 0 || age > s.cut().windup()) continue;
            boolean leap = s.cut().shape() == Shape.SLAM;
            float k = leap ? Beats.between(age, s.cut().windup() * 0.45F, s.cut().windup()) : Beats.move(age, s.cut().windup() - 5, s.cut().windup(), Beats.Ease.SMOOTH);
            Vec3 at = s.from().lerp(s.to(), k).add(0, leap ? 4.6 * Math.sin(Math.PI * Math.pow(k, 0.72)) : 0, 0);
            x.body.teleportTo(at.x, at.y, at.z);
            if (age < s.cut().windup()) continue;
            blow(s.cut(), s.mark(), s.facing(), s.laneEnd(), x.body, true);
            for (LivingEntity foe : foes(s.mark(), s.cut().reach() + 3))
                if (lies(s.cut(), s.mark(), s.facing(), s.laneEnd(), foe) && land(foe, s.cut().damage() * ECHO_DAMAGE, false, s.mark()))
                    push(foe, s.facing().scale(0.3).add(0, 0.1, 0));
        }
        if (t >= over) endEcho();
    }

    void endEcho() {
        if (echo == null) return;
        echo.body.discard();
        echo = null;
    }

    // ------------------------------------------------------------------
    // The Dragon behind him
    // ------------------------------------------------------------------

    /** It does what he just did, a beat later: {@code kind} at {@code at}, toward {@code to}. */
    void ghost(Ghost kind, Vec3 at, Vec3 way) {
        if (ribs < GHOST_AT || changing >= 0) return;
        ghost = kind;
        ghostAge = 0;
        ghostAt = floor(at);
        ghostTo = ghostAt.add(way.scale(kind == Ghost.JAWS ? JAWS_LONG : kind == Ghost.TAIL ? TAIL_OUT : CLAW));
        Shape shape = kind == Ghost.CLAW ? Shape.SLAM : kind == Ghost.JAWS ? Shape.LANE : Shape.SCYTHE;
        float size = (float) (kind == Ghost.CLAW ? CLAW : kind == Ghost.JAWS ? JAWS_HALF : TAIL_HALF);
        SetPiecePayload.sendSeeded(level, Piece.INHERIT_MARK, ghostAt, ghostTo, size, null, 0, seed(shape, kind.windup, kind == Ghost.TAIL ? TAIL_IN : 0, false) | 1 << 19);
        Vec3 from = ghostAt, to = ghostTo;
        if (kind == Ghost.CLAW) Telegraphs.circle(level, from, CLAW, kind.windup);
        else if (kind == Ghost.JAWS) Telegraphs.lane(level, from, to, JAWS_HALF, kind.windup);
        else Telegraphs.area(level, from, TAIL_OUT + 1, p -> ghostHits(Ghost.TAIL, from, to, new Vec3(p.x, from.y, p.z), 0.4), kind.windup);
        sound(ghostAt.add(0, 6, 0), SoundEvents.ENDER_DRAGON_AMBIENT, 2.4F, 0.6F);
        warnOnce("ghost");
        e.broadcast();
    }

    private void tickGhost() {
        if (ghost == null) return;
        Ghost kind = ghost;
        if (++ghostAge == kind.windup) {
            SetPiecePayload.sendSeeded(level, Piece.INHERIT_GHOST, ghostAt, ghostTo, 1, null, 0, kind.ordinal());
            for (LivingEntity foe : foes(ghostAt, 30)) {
                if (!ghostHits(kind, ghostAt, ghostTo, foe.position(), foe.getBbWidth() / 2) || !land(foe, kind.damage, true, ghostAt)) continue;
                Vec3 way = kind == Ghost.CLAW ? flat(foe.position().subtract(ghostAt)) : flat(ghostTo.subtract(ghostAt));
                push(foe, way.scale(0.8).add(0, 0.42, 0));
            }
            CameraShakePayload.sendAround(level, ghostAt, 48, kind == Ghost.TAIL ? 0.5F : 0.8F, 14);
            sound(ghostAt, SoundEvents.GENERIC_EXPLODE.value(), 1.6F, 0.5F);
            sound(ghostAt, SoundEvents.ENDER_DRAGON_FLAP, 2.4F, 0.6F);
            e.broadcast();
        }
        if (ghostAge >= kind.windup + GHOST_HOLDS) { ghost = null; e.broadcast(); }
    }

    /** The ribs keep in whoever is in: nobody walks or flies out through them, and nobody is hurt trying. */
    private void ribs() {
        ribs++;
        if (ribs < RIBS_RISE) return;
        Vec3 c = anchor();
        Set<UUID> here = new HashSet<>();
        for (ServerPlayer p : fighters()) {
            double x = p.getX() - c.x, z = p.getZ() - c.z, flat = Math.hypot(x, z);
            boolean was = inside.contains(p.getUUID());
            // The ribs lean in as they climb, and nothing goes out over the top of them.
            double edge = p.getY() - c.y > RIBS_HIGH ? 0 : ribEdge(p.getY() - c.y);
            if (flat < edge - 1) { here.add(p.getUUID()); continue; }
            if (!was || flat > RIBS + 8 || p.getY() - c.y > RIBS_HIGH + 12) continue;
            here.add(p.getUUID());
            if (p == hauled || p == held) continue;
            Vec3 in = new Vec3(-x, 0, -z).normalize();
            throwOff(p, in.scale(0.55).add(0, p.getY() - c.y > RIBS_HIGH * 0.6 ? -0.4 : 0.05, 0));
            if (ticks % 12 == 0 && edge > 0) {
                Vec3 at = c.add(x / flat * (edge + 0.6), p.getY() - c.y + 1, z / flat * (edge + 0.6));
                SetPiecePayload.sendSeeded(level, Piece.INHERIT_CLASH, at, at.add(in), 1.4F, null, 0, 4);
                sound(at, SoundEvents.BONE_BLOCK_HIT, 1.4F, 0.5F);
            }
        }
        inside.clear();
        inside.addAll(here);
    }

    /** How far out the ribs are at {@code up} over the ground. */
    public static double ribEdge(double up) {
        double k = Math.clamp(up / RIBS_HIGH, 0, 1);
        return RIBS * Math.sqrt(Math.max(0, 1 - k * k * 0.92));
    }

    // ------------------------------------------------------------------
    // A change of phase
    // ------------------------------------------------------------------

    /** The next part of the Dragon comes out of him ({@code e.phase} is already the new one). */
    void nextPhase() {
        cancel();
        InheritanceCopies.gone(this);
        InheritanceCrowd.giveBack(this);
        clearWorks();
        endEcho();
        broken = 0;
        stance = 0;
        showStance(0);
        recover = reeling = 0;
        undoing = falling = -1;
        changing = 0;
        sylar.inheritancePhase(e.phase);
        body.setNoGravity(false);
        body(Swing.KNEEL, 0);
        Vec3 at = body.position();
        if (e.phase == 2) {
            SetPiecePayload.sendSeeded(level, Piece.INHERIT_WINGS, at, at.add(facing), (float) GUST, sylar, 0, WINGS_OUT);
            Telegraphs.circle(level, at, GUST, WINGS_OUT);
        } else {
            SetPiecePayload.sendSeeded(level, Piece.INHERIT_DRAGON, at, anchor(), 1, sylar, 0, DRAGON_CHANGE);
        }
        sound(at, SoundEvents.RAVAGER_STUNNED, 1.6F, 0.5F);
        sound(at, SoundEvents.ENDER_DRAGON_GROWL, 1.6F, 1.3F);
        for (ServerPlayer p : party()) SylarVoice.sayNow(p, "endgame.heroesevolved.sylar.say.phase" + e.phase);
        e.broadcast();
    }

    private void change() {
        changing++;
        if (e.phase == 2) changeWings(); else changeDragon();
    }

    private void changeWings() {
        stay();
        if (changing == WINGS_OUT - 8) body(Swing.RISE, 8);
        if (changing == WINGS_OUT) {
            Vec3 at = body.position();
            for (LivingEntity foe : foes(at, GUST)) if (foe.distanceTo(body) <= GUST) throwOff(foe, flat(foe.position().subtract(at)).scale(1.15).add(0, 0.4, 0));
            CameraShakePayload.sendAround(level, at, 60, 0.7F, 16);
            sound(at, SoundEvents.ENDER_DRAGON_FLAP, 3, 0.6F);
            sound(at, SoundEvents.ENDER_DRAGON_GROWL, 2.4F, 1);
            e.broadcast();
        }
        if (changing >= WINGS_CHANGE) { changing = -1; rest = 6; body(Swing.PROWL, 0); ready.put("scissors", 0); warnOnce("wings"); e.broadcast(); }
    }

    private void changeDragon() {
        Vec3 c = anchor();
        if (changing == 1) {
            // Near the middle first, so the ribs close on all of them: a second he takes for himself.
            Vec3 at = body.position();
            double out = Math.hypot(at.x - c.x, at.z - c.z);
            if (out > 14 || out < 5) {
                Vec3 way = out < 0.5 ? facing : flat(at.subtract(c)), to = floor(c.add(way.scale(10)));
                step(to);
            }
            fallFrom = body.position();
            body.setNoGravity(true);
        }
        double up = lifted(changing);
        place(fallFrom.add(0, up, 0));
        ServerPlayer near = nearest();
        if (near != null) turn(near, 8);
        if (changing == LIFTS) body(Swing.COMMAND, 10);
        if (changing == RIBS_AT) {
            ribs = 0;
            SetPiecePayload.sendSeeded(level, Piece.INHERIT_RIBS, c, c.add(0, RIBS_HIGH, 0), (float) RIBS, null, 0, 0);
            CameraShakePayload.sendAround(level, c, 90, 0.7F, 40);
            sound(c, SoundEvents.WARDEN_DIG, 3, 0.5F);
            e.broadcast();
        }
        if (changing == PILES_AT) {
            clearPiles();
            for (int i = 0; i < 4; i++) {
                double a = Math.PI / 4 + i * Math.PI / 2;
                InheritanceMoves.tear(this, floor(c.add(Math.cos(a) * PILE_OUT, 0, Math.sin(a) * PILE_OUT)), TEARS + i * 9);
            }
        }
        if (changing == GHOST_AT) {
            sound(body.position().add(0, 6, 0), SoundEvents.ENDER_DRAGON_GROWL, 4, 0.5F);
            CameraShakePayload.sendAround(level, body.position(), 90, 0.6F, 30);
            e.broadcast();
        }
        if (changing < DRAGON_CHANGE) return;
        changing = -1;
        body.setNoGravity(false);
        rest = 10;
        ready.put("endings", ticks + 170);
        body(Swing.PROWL, 0);
        warnOnce("ghosted");
        e.broadcast();
    }

    /** He is there and then he isn't: a tear where he was, and one where he is. */
    void step(Vec3 to) {
        Vec3 from = body.position();
        SetPiecePayload.sendSeeded(level, Piece.INHERIT_TEAR, from, to, 1, null, 0, 1);
        SetPiecePayload.sendSeeded(level, Piece.INHERIT_TEAR, to, from, 1, null, 0, 2);
        sound(from, SoundEvents.BEACON_DEACTIVATE, 0.9F, 1.9F);
        place(to);
        sound(to, SoundEvents.BELL_RESONATE, 1.2F, 1.8F);
    }

    // ------------------------------------------------------------------
    // Stones
    // ------------------------------------------------------------------

    /** Someone's power turned a stone: enough of it, and it goes back where it came from. */
    void turnStone(Stone stone, @Nullable ServerPlayer by, float share) {
        if (stone.returning >= 0 || !stones.contains(stone)) return;
        stone.turned += share;
        sound(stone.at(), SoundEvents.CHAIN_BREAK, 1.2F, 0.6F);
        if (stone.turned < 1) return;
        stone.returning = 0;
        stone.turnedAt = stone.at();
        SetPiecePayload.sendSeeded(level, Piece.INHERIT_RETURN, stone.turnedAt, body.position().add(0, 1.2, 0), 1, sylar, 0, stone.seed);
        sound(stone.turnedAt, SoundEvents.ENDER_DRAGON_FLAP, 1.6F, 1.2F);
        returnedBy.put(stone, by);
    }
    final Map<Stone, ServerPlayer> returnedBy = new HashMap<>();

    /** What a fallen stone left standing, gone: worn away by his last word, or put back when the fight is over. */
    void crumble(Pile pile) {
        piles.remove(pile);
        EndScenery.take(level, e.data, pile.cells());
        SetPiecePayload.sendSeeded(level, Piece.INHERIT_CRUMBLE, pile.at(), pile.at().add(0, 1, 0), 1, null, 0, 0);
        sound(pile.at(), SoundEvents.DEEPSLATE_BREAK, 1.8F, 0.5F);
    }

    void clearPiles() { for (Pile pile : List.copyOf(piles)) { piles.remove(pile); EndScenery.take(level, e.data, pile.cells()); } }

    // ------------------------------------------------------------------
    // Putting things away
    // ------------------------------------------------------------------

    /** The move in hand is broken off, and its marks go. */
    void cancel() {
        InheritanceMoves.Move move = casting;
        casting = null;
        castAge = 0;
        boolean dropped = rocks.removeIf(r -> r.returning < 0 && r.age < r.leaves);
        if (move == InheritanceCopies.SPLIT_MOVE) InheritanceCopies.unsplit(this);
        if (move != null || cut != null || dropped || prey != null || mocking > 0 || breathAge >= 0 || ending >= 0 && ending < ENDINGS) SetPiecePayload.send(level, Piece.INHERIT_CANCEL, body.position(), body.position(), 1, sylar);
        clearCuts();
        InheritanceGifts.drop(this);
        siphons.clear();
        lines.clear();
        prey = null;
        laughing = mocking = 0;
        if (held != null) InheritanceMoves.letGo(this, false);
        hauled = null;
        haulAge = -1;
        breathAge = -1;
        chained = false;
    }

    /** What outlives a move: the air, the cocoon, his last word. Whatever is already falling or burning goes on. */
    private void clearWorks() {
        aloft = diveAge = cocoon = ending = -1;
        drag = shell = 0;
    }

    /** He was put back at the middle (out over the edge, or carried off): whatever he was in is over. */
    void lost() {
        cancel();
        clearWorks();
        undoing = falling = -1;
        past.clear();
        rest = Math.max(rest, 30);
        body.setNoGravity(changing >= 0 && e.phase == 3);
        if (changing >= 0) fallFrom = body.position();
        body(Swing.PROWL, 0);
    }

    /** The end of him, or of the attempt: nothing of his is left but his body, as the ending wants it. */
    void end() {
        cancel();
        InheritanceCopies.gone(this);
        InheritanceCrowd.giveBack(this);
        clearWorks();
        endEcho();
        ghost = null;
        stones.clear();
        returnedBy.clear();
        InheritanceGifts.giveBack(this);
        furrows.clear();
        burns.clear();
        clearPiles();
        changing = undoing = falling = -1;
        broken = reeling = recover = 0;
        ribs = -1;
        body.getNavigation().stop();
        body.setNoGravity(true);
        body.setDeltaMovement(Vec3.ZERO);
        showStance(0);
        swing(Swing.NONE, 0);
    }

    InheritanceView view() {
        int flags = 0;
        if (aloft >= 0) flags |= InheritanceView.ALOFT;
        if (cocoon >= 0) flags |= InheritanceView.COCOONED;
        if (ribs >= GHOST_AT - RIBS_AT) flags |= InheritanceView.GHOSTED;
        if (ribs >= 0) flags |= InheritanceView.RIBBED;
        if (broken > 0 || reeling > 0) flags |= InheritanceView.DOWN;
        if (e.phase >= 3 || e.phase == 2 && (changing < 0 || changing >= WINGS_OUT)) flags |= InheritanceView.WINGED;
        if (ticks < tornUntil) flags |= InheritanceView.TORN;
        return new InheritanceView(flags, Math.clamp(cocoon >= 0 ? shell : drag, 0, 1), ribs, ending, ghost == null ? -1 : ghost.ordinal(), ghostAge, ghostAt, ghostTo);
    }

    /** What a telepath hears in him. */
    String mind() {
        if (cocoon >= 0) return "Behind the wings he is counting, and mending. Break them open before he is done.";
        if (aloft >= 0) return "He thinks nobody can reach him up there. Pull him down.";
        if (ending >= 0) return "Every ending at once. He can only end what he can see.";
        if (undoing >= 0) return "He is going back to where he stood a moment ago. Be there first.";
        if (held != null) return "He has someone by the throat, and he isn't watching anyone else.";
        if (prey != null) return "He wants what " + prey.getScoreboardName() + " has, and he can't think of anything else until he has it.";
        if (!copies.isEmpty()) return "One mind, in all of those bodies. Only one of them has any light in it.";
        if (e.phase == 3) return "It is all the way out of him now. It does what he does, a moment after.";
        return e.phase == 2 ? "The wings are his favourite part. He never learned what to do about someone standing close." : "He is waiting for you to flinch. The last blow always comes late.";
    }

    /** The console's own: his moves by name, then his echo and his guard. */
    static final List<String> OPERATOR = java.util.stream.Stream.concat(InheritanceMoves.ALL.stream().map(InheritanceMoves.Move::id), java.util.stream.Stream.of("echo", "guard", "supercharge")).toList();
    String operator(int variant, ServerPlayer target) {
        if (changing >= 0) return "He is changing; wait for it to end.";
        String id = OPERATOR.get(variant);
        if (id.equals("supercharge")) { supercharge(supercharged(4)); return "He is charged as if off four suits. Breaking his guard knocks it out of him."; }
        if (id.equals("guard")) { breakOpen(); return undoing >= 0 ? "His guard breaks, and he takes it back." : "His guard breaks."; }
        if (id.equals("echo")) {
            if (echo != null) return "His echo is already here.";
            if (making.isEmpty()) return "He has made no string yet for an echo to repeat.";
            startEcho();
            return "An earlier moment of him makes his last string again.";
        }
        InheritanceMoves.Move m = InheritanceMoves.byId(id);
        if (m.from() > e.phase) return "That needs phase " + m.from() + " or later; advance the phase first.";
        if (!fighters().contains(target)) return "Select a player who is in the fight.";
        cancel();
        clearWorks();
        broken = reeling = recover = 0;
        undoing = falling = -1;
        body.setNoGravity(false);
        if (id.equals("catch")) InheritanceGifts.volley(this, target, 6);
        return InheritanceMoves.begin(this, target, m) ? "Sylar begins: " + id + "." : "He can't do that from here.";
    }

    /** For the admin console. */
    String status() {
        String doing = changing >= 0 ? "changing" : undoing >= 0 ? "undoing his guard breaking" : broken > 0 ? "down (" + broken + " ticks)" : reeling > 0 ? "staggered"
                : held != null ? "holding " + held.getScoreboardName() : prey != null ? "drawing the power out of " + prey.getScoreboardName() + " (" + preyAge + " / " + HUNGER_TAKES + ")" : cocoon >= 0 ? String.format(java.util.Locale.ROOT, "in his wings (%.0f%% broken)", shell * 100)
                : aloft >= 0 ? String.format(java.util.Locale.ROOT, "in the air (%.0f%% dragged down)", drag * 100) : ending >= 0 ? "All the Endings (" + ending + " / " + ENDINGS + ")"
                : casting == InheritanceCopies.SPLIT_MOVE ? "splitting: in " + (copies.size() + 1) + " places by turns" : mocking > 0 ? "mocking you, all of him"
                : casting != null ? casting.id() : recover > 0 ? "out of breath" : "circling";
        if (supercharge > 1) doing += "; supercharged";
        if (robbed != null) doing += "; has " + robbed.getScoreboardName() + "'s power";
        if (InheritanceCopies.whole(this)) doing += "; " + copies.size() + (copies.size() == 1 ? " copy" : " copies") + " of him out (" + InheritanceCopies.status(this) + ")";
        return doing + String.format(java.util.Locale.ROOT, "; guard %.0f%% worn, broken %d times; %d fallen stones; his blows x%.2f", stance * 100, breaks, piles.size(), strength());
    }

    /** Everyone standing in the lane from {@code a} to {@code b}, not over {@code high} above it. */
    List<LivingEntity> inLane(Vec3 a, Vec3 b, double half, double high) {
        List<LivingEntity> out = new ArrayList<>();
        Vec3 mid = a.lerp(b, 0.5);
        for (LivingEntity foe : foes(mid, a.distanceTo(b) / 2 + half + 2)) {
            double y = foe.getY() - Math.min(a.y, b.y);
            if (y <= high + Math.abs(a.y - b.y) && y >= -3 && off(foe.position(), a, b) <= half + foe.getBbWidth() / 2) out.add(foe);
        }
        return out;
    }

    /** Everyone he may turn to next: whoever he can reach first. */
    Set<ServerPlayer> others(ServerPlayer first) {
        Set<ServerPlayer> out = new LinkedHashSet<>();
        out.add(first);
        out.addAll(fighters());
        return out;
    }
}

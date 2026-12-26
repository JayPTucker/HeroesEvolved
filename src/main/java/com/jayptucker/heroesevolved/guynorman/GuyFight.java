package com.jayptucker.heroesevolved.guynorman;

import com.jayptucker.heroesevolved.combat.BossGear;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.combat.BossScaling;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.time.TimeFlow;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Guynorman, as the arm has him (docs/guynorman.md). What he breaks, he breaks twice: a blow stays in the air as his own fist in stopped time, and
 * when he closes his hand it lands again. This is who is in it, his three parts, what may hurt him and by how much; {@link GuyMoves} is what each
 * of his acts does, {@link GuyGeometry} every number of it, and {@link GuyEntity} carries to each screen what there is to see.
 *
 * <p>One at a time in a world. Nothing of it is saved: a world that stops in the middle starts his part again. Nobody dies of him: whoever goes down
 * is carried out, and may walk back in.</p>
 */
public final class GuyFight {
    public enum Stage { FIGHT, DOWN }

    final ServerLevel level;
    /** The middle of the ground he is fought on; on his errand, wherever he is. */
    Vec3 centre;
    /** What he is out for on the night he comes to town, or null: he is here to fight. */
    @Nullable GuyErrand errand;
    /** The light he has come for at the third mast, or null. */
    @Nullable GuyKite kite;
    /** The last night at Noonday, with the shield over it, or null. */
    @Nullable GuyNight night;
    final BossGear.Read gear = new BossGear.Read();
    Stage stage = Stage.FIGHT;
    @Nullable GuyEntity him;
    int part = 1, clock, gone;
    /** What he is doing, since when, and when its blow lands (all by {@link #clock}). */
    GuyAct act = GuyAct.STAND;
    int began, windup, rest = 40;
    @Nullable Vec3 aim;
    @Nullable ServerPlayer target;
    /** Whether this split has something in it, whether another is owed, and how many there have been. */
    private boolean due;
    private int splits, grown;
    /** Whether what he does now ends in healing: a split that closed, and not only the arm growing with the part. */
    private boolean knits;
    /** What has been done to him since he took hold of the yard. */
    private float loose;
    final List<GuyThing> things = new ArrayList<>();
    private boolean changed;
    private int ids;
    final List<GuyPiece> pieces = new ArrayList<>();
    /** When he last did each thing, which players one of his things has hit already, when the blade of this act lights, and how many blows his hand has closed on. */
    final Map<GuyAct, Integer> last = new java.util.EnumMap<>(GuyAct.class);
    final Map<Integer, Set<UUID>> hits = new HashMap<>();
    int lights = -1, landed;
    /** Which of a Mirage's lies have had him already. */
    final Set<Integer> fooled = new HashSet<>();
    /** Whether there is slowed light on this split. */
    private boolean slowed;
    final Map<UUID, Held> held = new HashMap<>();
    private int empty, lastHurt, wedges;
    private float average = 1;
    float weight = 1;
    private final Map<UUID, Float> strengths = new HashMap<>();
    private final Set<UUID> party = new HashSet<>();
    /** Players no list of the level's holds (tests). */
    private final Set<ServerPlayer> guests = new LinkedHashSet<>();
    /** Whoever has been carried out, and the world's tick they may come back at. */
    private final Map<UUID, Long> carried = new HashMap<>();
    private final ArrayDeque<float[]> recent = new ArrayDeque<>();
    private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.heroesevolved.guynorman"), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);

    /** Somebody who can't move for a while: until when, how hard they have fought it, and what has them (0 stopped time, 1 the cold, 2 the circuit). */
    static final class Held {
        final ServerPlayer who;
        final int until, what;
        int struggled;
        Vec3 was;
        Held(ServerPlayer who, int until, int what) { this.who = who; this.until = until; this.what = what; was = who.position(); }
    }

    private static @Nullable GuyFight now;

    private GuyFight(ServerLevel level, Vec3 centre) { this.level = level; this.centre = centre; }

    /** The one going on now, or null. */
    public static @Nullable GuyFight now() { return now; }
    public Stage stage() { return stage; }
    public int part() { return part; }
    public @Nullable GuyEntity him() { return him; }
    public GuyAct act() { return act; }
    public List<GuyThing> things() { return List.copyOf(things); }
    public List<GuyPiece> pieces() { return List.copyOf(pieces); }
    /** Ticks since he began what he is doing. */
    public int age() { return clock - began; }
    public int windup() { return windup; }
    public boolean held(ServerPlayer p) { return held.containsKey(p.getUUID()); }
    public boolean gone(GuyBlade blade) { return blade.in(gone); }
    public Vec3 centre() { return centre; }
    public @Nullable GuyErrand errand() { return errand; }
    public @Nullable GuyKite kite() { return kite; }
    public @Nullable GuyNight night() { return night; }
    /** How far his ground goes from the middle of it. */
    private double wide() { return errand != null ? GuyGeometry.TOWN : kite != null ? GuyGeometry.YARD : lit() ? com.jayptucker.heroesevolved.reborn.LastNightGeometry.WIDE : GuyGeometry.GROUND; }
    /** Whether he is fought on the floor of light, up at the balcony: there is an edge to it, and nothing to tear up. */
    boolean lit() { return night != null && part == 3; }
    /** Whether he is out for something of his own: he can't be beaten then, only be in the way. */
    private boolean visits() { return errand != null || kite != null; }

    // ------------------------------------------------------------------
    // Starting and stopping
    // ------------------------------------------------------------------

    /** He stands in the middle of {@code centre}'s ground. {@code callers} are fighting whether or not the level lists them. */
    public static @Nullable GuyFight begin(ServerLevel level, Vec3 centre, Collection<ServerPlayer> callers) {
        if (now != null) now.close();
        GuyFight f = new GuyFight(level, centre);
        GuyEntity g = ModEntities.GUYNORMAN.get().create(level);
        if (g == null) return null;
        now = f;
        callers.forEach(f::join);
        g.fight = f;
        f.him = g;
        Vec3 at = f.ground(centre);
        g.moveTo(at.x, at.y, at.z, 0, 0);
        f.nearest(f.fighters()).ifPresent(p -> g.face(yaw(at, p.position())));
        f.size();
        g.setHealth(g.getMaxHealth());
        level.addFreshEntity(g);
        // MUSIC HOOK (the user's own theme): his fight, one loop for each part (part()).
        f.sound(at, SoundEvents.WARDEN_EMERGE, 2, .8F);
        return f;
    }

    /**
     * The night he comes to town: he stands at {@code at}, and goes from door to door of {@code calls} beginning at the {@code first} of them.
     * He can't be beaten in it, and there is no bar: whoever is out there is only in his way.
     */
    public static @Nullable GuyFight calls(ServerLevel level, Vec3 at, Collection<ServerPlayer> callers, List<GuyErrand.Call> calls, int first, GuyErrand.Night night) {
        if (now != null) now.close();
        GuyFight f = new GuyFight(level, at);
        GuyEntity g = ModEntities.GUYNORMAN.get().create(level);
        if (g == null || calls.isEmpty()) return null;
        now = f;
        f.errand = new GuyErrand(f, calls, first, night);
        callers.forEach(f::join);
        g.fight = f;
        f.him = g;
        Vec3 stands = f.ground(at);
        g.moveTo(stands.x, stands.y, stands.z, 0, 0);
        g.face(yaw(stands, calls.get(first).sill()));
        f.size();
        g.setHealth(g.getMaxHealth());
        level.addFreshEntity(g);
        return f;
    }

    /**
     * The third mast: he has just brought his fist down at {@code fist}, from {@code stands}, and it hangs there. He is after the light of the mast
     * at {@code foot}, and {@code callers} are in his way.
     */
    public static @Nullable GuyFight winds(ServerLevel level, Vec3 stands, @Nullable Vec3 fist, Vec3 foot, Collection<ServerPlayer> callers, GuyKite.Light light) {
        if (now != null) now.close();
        GuyFight f = new GuyFight(level, stands);
        GuyEntity g = ModEntities.GUYNORMAN.get().create(level);
        if (g == null) return null;
        now = f;
        callers.forEach(f::join);
        g.fight = f;
        f.him = g;
        Vec3 at = f.ground(stands);
        f.kite = new GuyKite(f, at, foot, light);
        g.moveTo(at.x, at.y, at.z, 0, 0);
        g.face(yaw(at, fist == null ? foot : fist));
        f.size();
        g.setHealth(g.getMaxHealth());
        level.addFreshEntity(g);
        // MUSIC HOOK (the user's own theme): he is only fought here until he lets go of the light three times.
        if (fist != null) GuyMoves.hang(f, f.ground(fist));
        return f;
    }

    /**
     * The last night: he is fought in the yard of Noonday round {@code centre}, with {@code callers} against him, until the arm takes him up to the {@code mirror}
     * ({@link #up}). {@code part} is where he starts, for whoever has to begin again.
     */
    public static @Nullable GuyFight lastNight(ServerLevel level, Vec3 centre, Vec3 mirror, Collection<ServerPlayer> callers, int part, GuyNight.Shield shield) {
        GuyFight f = begin(level, centre, callers);
        if (f == null) return null;
        f.night = new GuyNight(f, mirror, shield);
        for (int i = 1; i < part; i++) { f.part = i; f.splits = i; f.him.setHealth(f.him.getMaxHealth() * (i == 1 ? GuyGeometry.PART_TWO : GuyGeometry.PART_THREE)); f.next(); }
        return f;
    }
    /** The arm has brought him up: his third part, on the ground round {@code centre}. */
    public void up(Vec3 centre, Vec3 at, Vec3 look) {
        for (GuyThing t : List.copyOf(things)) GuyMoves.undone(this, t.id());
        pieces.forEach(Entity::discard);
        this.centre = centre;
        him.moveTo(at.x, at.y, at.z, 0, 0);
        him.face(yaw(at, look));
        him.setInvisible(false);
        // (Whoever is up there has what is left of his health to do, however far down the last blow took him.)
        him.setHealth(him.getMaxHealth() * GuyGeometry.PART_THREE);
        next();
    }
    /** A film has him now: there is nobody to be seen here, and nothing goes on. */
    public void aside(boolean now) { aside = now; if (him != null) him.setInvisible(now); if (now) { GuyMoves.lets(this); for (GuyThing t : List.copyOf(things)) GuyMoves.undone(this, t.id()); show(); } }
    private boolean aside;

    /** {@code p} is in it, whether or not the level lists them. */
    void join(ServerPlayer p) { party.add(p.getUUID()); if (!level.players().contains(p)) guests.add(p); }

    /** It is over, however it went: everything of it is gone. */
    void close() {
        if (now == this) now = null;
        for (Held h : List.copyOf(held.values())) free(h.who);
        if (him != null && !him.isRemoved()) him.discard();
        pieces.forEach(Entity::discard);
        pieces.clear();
        things.clear();
        bar.removeAllPlayers();
        if (kite != null) kite.close();
    }
    public static void stop() { if (now != null) now.close(); now = null; }

    boolean owns(Entity e) { return now == this && (e == him || pieces.contains(e)); }

    // ------------------------------------------------------------------
    // Who is in it
    // ------------------------------------------------------------------

    /** Everyone on their feet on his ground. */
    public List<ServerPlayer> fighters() {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : level.players()) if (in(p)) out.add(p);
        for (ServerPlayer p : guests) if (in(p) && !out.contains(p)) out.add(p);
        return out;
    }
    /** Those of them he can hurt. */
    List<ServerPlayer> targets() { return fighters().stream().filter(p -> !p.isCreative()).toList(); }
    private boolean in(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && !p.isRemoved() && p.level() == level && GuyGeometry.flat(p.position(), centre) <= wide() + 4
                && Math.abs(p.getY() - centre.y) < (lit() ? 9 : 24) && !out(p);
    }
    private java.util.Optional<ServerPlayer> nearest(List<ServerPlayer> in) { return in.stream().min(Comparator.comparingDouble(p -> p.distanceToSqr(him == null ? centre : him.position()))); }

    /** {@code p} would have died of him: they are out of it for a while instead. False if it is none of his business. */
    public static boolean carry(ServerPlayer p) {
        GuyFight f = now;
        if (f == null || p.level() != f.level || !f.party.contains(p.getUUID()) || GuyGeometry.flat(p.position(), f.centre) > f.wide() + 16) return false;
        f.carried.put(p.getUUID(), f.time() + GuyGeometry.CARRIED);
        f.free(p);
        p.setHealth(p.getMaxHealth() * .5F);
        p.removeAllEffects();
        p.clearFire();
        if (f.errand != null) { f.errand.night().carried(p); return true; }
        if (f.kite != null) { f.kite.light().carried(p); return true; }
        if (f.night != null) { f.night.shield.carried(p); return true; }
        Vec3 out = f.ground(f.centre.add(f.flat(p.position().subtract(f.centre), new Vec3(0, 0, 1)).scale(GuyGeometry.GROUND + 6)));
        p.teleportTo(f.level, out.x, out.y, out.z, yaw(out, f.centre), 0);
        p.sendSystemMessage(Component.translatable("guynorman.heroesevolved.carried", GuyGeometry.CARRIED / 20).withStyle(ChatFormatting.GRAY));
        return true;
    }

    /** {@code p} may come back in now, however long it still was (the story lets them). */
    public static void back(ServerPlayer p) { if (now != null) now.carried.remove(p.getUUID()); }
    /** Whether {@code p} has been carried out, and can't come back in yet. */
    boolean out(ServerPlayer p) { return carried.getOrDefault(p.getUUID(), 0L) > time(); }

    float blows() { return BossScaling.blowScale(average) * (1 + .12F * (part - 1)); }
    /** How many ticks a blow that takes {@code ticks} has here: a weaker party sees it for longer, and he gets quicker as it goes on. */
    int paced(int ticks) { return Math.max(ticks * 2 / 3, Math.round(ticks * BossScaling.windupScale(average) * (part == 3 ? .85F : 1))); }

    private void size() {
        List<ServerPlayer> in = fighters();
        for (ServerPlayer p : in) {
            party.add(p.getUUID());
            strengths.merge(p.getUUID(), BossScaling.strength(p, GuyGeometry.BASELINE), Math::max);
        }
        BossScaling.companions(in, strengths);
        weight = 0;
        for (float s : strengths.values()) weight += s;
        weight = Math.max(.5F, weight);
        float sum = 0;
        for (ServerPlayer p : in) sum += BossScaling.strength(p, GuyGeometry.BASELINE);
        average = in.isEmpty() ? average : sum / in.size();
        if (him == null) return;
        double health = GuyGeometry.HEALTH * BossScaling.healthScale(weight);
        var attribute = him.getAttribute(Attributes.MAX_HEALTH);
        if (attribute == null || health <= attribute.getValue() && clock > 0) return;
        float share = him.getHealth() / Math.max(1, him.getMaxHealth());
        attribute.setBaseValue(health);
        him.setHealth((float) health * share);
    }

    // ------------------------------------------------------------------
    // Each tick
    // ------------------------------------------------------------------

    static void tick() { if (now != null) now.step(); }

    void step() {
        if (him == null || him.isRemoved()) { close(); return; }
        if (aside) return;
        // Bent time holds him: his fight waits, and so does all he has standing about.
        if (TimeFlow.skips(level, BlockPos.containing(him.position()))) {
            him.waits();
            things.replaceAll(t -> t.later(1));
            show();
            return;
        }
        clock++;
        if (errand != null) centre = him.position();
        if (visits() && him.getHealth() > him.getMaxHealth() * .85F) splits = 0;
        if (slowed && act == GuyAct.SPLIT && clock % GuyGeometry.SPLIT_SLOWED != 0) began++;
        List<ServerPlayer> in = fighters();
        if (kite != null) { if (clock % 5 == 0) kite.bars(in); } else if (clock % 10 == 0 && errand == null) bars(in);
        if (clock % 20 == 0) size();
        for (Held h : List.copyOf(held.values())) holds(h);
        if (stage == Stage.DOWN) { if (age() > 200) close(); return; }
        empty = in.isEmpty() ? empty + 1 : 0;
        if (empty == GuyGeometry.EMPTY && !visits()) again();
        if (empty > 20 * 180 && errand == null && night == null) { close(); return; }
        gear.tick(clock);
        pieces.removeIf(Entity::isRemoved);
        GuyMoves.things(this);
        // Left alone, the arm gives him back what his part began with.
        float full = him.getMaxHealth() * (part == 1 ? 1 : part == 2 ? GuyGeometry.PART_TWO : GuyGeometry.PART_THREE);
        if (clock - lastHurt > GuyGeometry.IDLE && clock % 20 == 0 && him.getHealth() < full) him.setHealth(Math.min(full, him.getHealth() + him.getMaxHealth() * GuyGeometry.IDLE_HEAL));
        if (act != GuyAct.STAND) GuyMoves.tick(this);
        else if (due) split();
        else if (errand != null) errand.thinks(targets());
        else if (kite != null) kite.thinks(targets());
        else if (night != null && !targets().isEmpty() && night.goes(targets())) {}
        else if (!in.isEmpty()) thinks(in);
        if (changed) show();
    }
    private void show() { changed = false; him.show(things); }

    /** Nobody is left standing: his part begins again, with whatever blades he still has. */
    private void again() {
        things.clear();
        changed = true;
        pieces.forEach(Entity::discard);
        due = false;
        to(GuyAct.STAND, 0, null);
        him.setHealth(him.getMaxHealth() * (part == 1 ? 1 : part == 2 ? GuyGeometry.PART_TWO : GuyGeometry.PART_THREE));
        Vec3 at = ground(centre);
        him.teleportTo(at.x, at.y, at.z);
        rest = 60;
    }

    /** He goes after whoever is nearest, mostly; now and then after whoever thinks they are being left alone. */
    private void thinks(List<ServerPlayer> in) {
        int turn = clock / 100;
        ServerPlayer to = in.size() > 1 && turn % 3 == 2 ? in.get(turn / 3 % in.size()) : nearest(in).orElseThrow();
        turns(to.position(), part == 3 ? 9 : 6);
        if (rest > 0) rest--;
        GuyAct next = rest > 0 ? null : GuyMoves.choose(this, to);
        if (next != null) { GuyMoves.begin(this, next, to); return; }
        double far = GuyGeometry.flat(to.position(), him.position());
        if (far > 3.4 && part < 3) walks(to.position(), Math.min(GuyGeometry.WALKS[part - 1], far - 3.4));
    }
    /** All of him turns toward {@code at}, no more than so many degrees. */
    void turns(Vec3 at, float most) {
        float want = yaw(him.position(), at);
        him.face(him.getYRot() + Mth.clamp(Mth.wrapDegrees(want - him.getYRot()), -most, most));
    }
    float off(Vec3 at) { return Math.abs(Mth.wrapDegrees(yaw(him.position(), at) - him.getYRot())); }
    void walks(Vec3 to, double step) {
        Vec3 way = flat(to.subtract(him.position()), Vec3.ZERO), next = him.position().add(way.scale(step));
        if (GuyGeometry.flat(next, centre) > (lit() ? com.jayptucker.heroesevolved.reborn.LastNightGeometry.HIS : GuyGeometry.GROUND - 1) && GuyGeometry.flat(next, centre) > GuyGeometry.flat(him.position(), centre)) return;
        him.move(MoverType.SELF, way.scale(step));
    }

    // ------------------------------------------------------------------
    // What he does, and what is done to him
    // ------------------------------------------------------------------

    /** He begins {@code next}, its blow {@code windup} ticks in and meant for {@code aim}. */
    void to(GuyAct next, int windup, @Nullable Vec3 aim) {
        if (errand != null && act == GuyAct.REACH) errand.lets();
        act = next;
        began = clock;
        this.windup = windup;
        this.aim = aim;
        loose = 0;
        him.act(next, windup, aim);
        GuyMoves.unlit(this);
    }
    void rests() {
        rest = part == 1 ? 26 : part == 2 ? 18 : 10;
        to(GuyAct.STAND, 0, null);
    }

    /** The arm comes open. */
    private void split() {
        due = false;
        slowed = false;
        wedges = 0;
        splits++;
        float size = him.size();
        GuyMoves.lets(this);
        him.size(size, size);
        to(GuyAct.SPLIT, GuyAct.SPLIT.lands, null);
        sound(him.arm(), SoundEvents.WARDEN_SONIC_CHARGE, 1.6F, 1.3F);
        tell("warn.split");
    }
    /** Something of {@code by}'s is in it: it can't close. */
    void wedge(@Nullable ServerPlayer by, int much) {
        if (act != GuyAct.SPLIT || him == null) return;
        wedges += much;
        if (wedges < 2) return;
        sound(him.arm(), SoundEvents.ANVIL_PLACE, 1.6F, .6F);
        CameraShakePayload.sendAround(level, him.position(), 24, .3F, 6);
        to(GuyAct.WEDGED, 0, null);
    }
    /** The split has closed on nothing. With the blade that heals him gone, that is all it does. */
    void closes() {
        // (He has somewhere to be: it closes on all of it, and he goes on as he was.)
        if (visits()) { grows(false); him.setHealth(him.getMaxHealth()); splits = 0; return; }
        if (gone(GuyBlade.HEAL)) { rests(); return; }
        grows(true);
    }
    private void grows(boolean knits) {
        this.knits = knits;
        if (knits) grown++;
        float was = him.size();
        him.size(Math.min(GuyGeometry.BIGGEST, GuyGeometry.SIZES[part - 1] + GuyGeometry.GROWS * grown), was);
        to(GuyAct.GROW, GuyAct.GROW.lands, null);
        if (knits) GuyMoves.lit(this, GuyBlade.HEAL);
    }
    /** It shuts, and he has some of it back. */
    void shut() {
        sound(him.arm(), SoundEvents.PISTON_CONTRACT, 2, .5F);
        if (!knits) return;
        him.heal((him.getMaxHealth() - him.getHealth()) * GuyGeometry.KNITS);
        sound(him.position(), SoundEvents.WARDEN_HEARTBEAT, 2.5F, .8F);
    }

    /** {@code piece} of his is broken: by {@code by}, or by nobody anyone knows. */
    void broken(GuyPiece piece, @Nullable ServerPlayer by) {
        pieces.remove(piece);
        if (him == null || stage != Stage.FIGHT) return;
        switch (piece.of()) {
            case BLADE -> snaps(piece.blade(), by);
            case ROD -> GuyMoves.toppled(this, piece);
            case COLD -> { if (act == GuyAct.COLD) { GuyMoves.lets(this); costs(by, GuyGeometry.BLADE_COSTS); to(GuyAct.FROZEN, 0, null); } }
            case FIST -> { if (by != null && BossLocks.has(by, NewPowers.WORLDWALKING)) GuyMoves.sent(this, piece); GuyMoves.undone(this, piece.thing); sound(piece.position(), SoundEvents.GLASS_BREAK, 1.6F, .6F); }
        }
    }
    /** The lit blade is out of his arm, for tonight: what it was for goes off in there. */
    private void snaps(GuyBlade blade, @Nullable ServerPlayer by) {
        gone |= blade.bit();
        him.gone(gone);
        him.broke(blade);
        GuyMoves.lets(this);
        sound(him.blade(blade), SoundEvents.GLASS_BREAK, 2.5F, .6F);
        CameraShakePayload.sendAround(level, him.position(), 32, .4F, 10);
        // (Without the one that stops time nothing of his hangs any more.)
        if (blade == GuyBlade.TIME) for (GuyThing t : List.copyOf(things)) if (t.kind() == GuyThing.Kind.BLOW || t.kind() == GuyThing.Kind.SWEEP) GuyMoves.undone(this, t.id());
        costs(by, GuyGeometry.BLADE_COSTS);
        if (stage == Stage.FIGHT) to(GuyAct.BROKEN, 0, null);
        tell("warn.broken");
    }
    /** The shield over the mirror grew: there is no light in the arm (the story; the console's Dark). */
    public void dark() {
        if (stage != Stage.FIGHT || him == null) return;
        if (night != null) night.lets();
        GuyMoves.lets(this);
        for (GuyThing t : List.copyOf(things)) if (t.kind() == GuyThing.Kind.BLOW || t.kind() == GuyThing.Kind.SWEEP) GuyMoves.undone(this, t.id());
        to(GuyAct.DARK, 0, null);
    }
    /** What goes past every cap: his own doing. */
    void costs(@Nullable ServerPlayer by, float share) {
        lose(by == null ? him.damageSources().magic() : him.damageSources().playerAttack(by), him.getMaxHealth() * share);
    }
    void struck() { lastHurt = clock; }

    boolean hurt(DamageSource source, float amount) {
        if (him == null || stage != Stage.FIGHT) return false;
        if (source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.DROWN) || source.is(DamageTypes.CRAMMING)
                || source.is(DamageTypes.FLY_INTO_WALL) || source.is(DamageTypeTags.IS_FIRE) && source.getEntity() == null) return false;
        // Nothing thrown in from a long way outside his ground.
        if (source.getEntity() instanceof Player p && GuyGeometry.flat(p.position(), centre) > wide() + 6) return false;
        if (errand != null && source.getEntity() instanceof ServerPlayer p) errand.struck(p);
        if (act == GuyAct.SPLIT && source.getEntity() instanceof ServerPlayer p) {
            if (!slowed && !BossLocks.plain(source) && BossLocks.has(p, NewPowers.REDSHIFT)) { slowed = true; sound(him.arm(), SoundEvents.BEACON_DEACTIVATE, 1.6F, .5F); }
            float factor = BossLocks.hitFactor(source, BossLocks.Lock.WEAK_POINT);
            if (factor > BossLocks.POWER_HITS) { wedge(p, factor >= BossLocks.STRONG_HITS ? 2 : 1); }
        }
        if (BossLocks.plain(source)) amount *= GuyGeometry.PLAIN;
        if (act == GuyAct.SPLIT || act == GuyAct.WEDGED || act == GuyAct.DARK) amount *= GuyGeometry.DOUBLE; else if (act.open()) amount *= GuyGeometry.OPEN;
        if (!(source.getEntity() instanceof Player)) amount = Math.min(amount, GuyGeometry.NON_PLAYER_CAP);
        if (source.getEntity() != null) {
            double far = source.getEntity().distanceTo(him);
            if (far > GuyGeometry.FALLOFF_FULL) amount *= (float) Math.max(0, 1 - (far - GuyGeometry.FALLOFF_FULL) / (GuyGeometry.FALLOFF_NONE - GuyGeometry.FALLOFF_FULL));
        }
        if (BossLocks.plain(source)) gear.plainBlow(clock, amount, him.getMaxHealth() * GuyGeometry.SECOND_CAP);
        float cap = gear.cap(source);
        amount = Math.min(amount, Math.max(GuyGeometry.HIT_FLOOR * cap, him.getMaxHealth() * GuyGeometry.HIT_CAP * cap));
        while (!recent.isEmpty() && clock - recent.peekFirst()[0] >= 20) recent.removeFirst();
        float sum = 0;
        for (float[] r : recent) sum += r[1];
        if (!recent.isEmpty()) amount = Math.min(amount, him.getMaxHealth() * GuyGeometry.SECOND_CAP * cap - sum);
        if (amount <= 0) return false;
        recent.addLast(new float[] {clock, amount});
        lastHurt = clock;
        // Enough of it while he holds the yard up, and he drops the lot on himself.
        if (act == GuyAct.YARD && age() >= windup) {
            loose += amount * (!BossLocks.plain(source) && source.getEntity() instanceof ServerPlayer p && BossLocks.has(p, NewPowers.HEAVYWEIGHT) ? GuyGeometry.YARD_HEAVY : 1);
            if (loose >= GuyGeometry.YARD_LOOSE * BossScaling.lockScale(weight)) { drops(source.getEntity() instanceof ServerPlayer p ? p : null); return true; }
        }
        if (kite != null && kite.struck(amount) || night != null && night.struck(amount)) return true;
        return lose(source, amount);
    }
    /** {@code p} used a power that cost {@code cost} while he has the light of a mast in his hand ({@code turning/Turning}); whether it was at its foot. */
    public static boolean used(ServerPlayer p, int cost) { return now != null && now.kite != null && p.level() == now.level && now.kite.used(p, cost); }
    /** He loses his hold on the yard, and it comes down on him. */
    void drops(@Nullable ServerPlayer by) {
        GuyMoves.dropped(this);
        costs(by, GuyGeometry.YARD_COSTS);
        if (stage == Stage.FIGHT) to(GuyAct.DROPPED, 0, null);
        CameraShakePayload.sendAround(level, him.position(), 32, .5F, 14);
    }

    /** He loses {@code amount}, no further than the next thing it brings on. */
    private boolean lose(DamageSource source, float amount) {
        float max = him.getMaxHealth(), before = him.getHealth(), gate = max * (visits() ? GuyGeometry.TOWN_FLOOR : part == 1 ? GuyGeometry.PART_TWO : part == 2 ? GuyGeometry.PART_THREE : GuyGeometry.ENDS);
        amount = Math.min(amount, before - gate);
        if (amount > 0 && !him.take(source, amount)) return false;
        float now = him.getHealth();
        if (now <= gate + .5F && !visits()) {
            // (On the last night there is no getting past him without the shield.)
            if (night != null && !night.shield.open(part)) { night.waits(); return true; }
            if (night != null && part > 1) { if (part == 2) night.shield.climbs(); else night.shield.beaten(); } else if (part < 3) next(); else falls();
            return true;
        }
        if (splits < GuyGeometry.SPLITS.length && now <= max * GuyGeometry.SPLITS[splits]) {
            due = true;
            // (In the middle of a blow of his own it comes at once; while he is open anyway, after.)
            if (act.his() && act != GuyAct.SHOVE) split();
        }
        return true;
    }

    /** His next part: the arm is bigger, and has more to do. */
    private void next() {
        part++;
        him.part(part);
        GuyMoves.lets(this);
        grows(false);
        tell("part." + part);
        sound(him.position(), SoundEvents.WARDEN_ROAR, 2.5F, part == 2 ? .8F : .7F);
        CameraShakePayload.sendAround(level, him.position(), 40, .45F, 14);
        for (ServerPlayer p : fighters()) if (p.distanceTo(him) < 6) push(p, flat(p.position().subtract(him.position()), new Vec3(0, 0, 1)).scale(1.1).add(0, .35, 0));
    }

    /** He doesn't die: he stops. */
    private void falls() {
        GuyMoves.lets(this);
        for (GuyThing t : List.copyOf(things)) GuyMoves.undone(this, t.id());
        pieces.forEach(Entity::discard);
        for (Held h : List.copyOf(held.values())) free(h.who);
        stage = Stage.DOWN;
        to(GuyAct.DOWN, 0, null);
        bar.removeAllPlayers();
        sound(him.position(), SoundEvents.WARDEN_DEATH, 2, .7F);
        show();
    }

    // ------------------------------------------------------------------
    // Held where they stand
    // ------------------------------------------------------------------

    /** What holds somebody still, on their speed and their jump. */
    public static final net.minecraft.resources.ResourceLocation STOPPED = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("heroesevolved", "guynorman_holds");

    /** {@code p} can't move for {@code ticks}. */
    void hold(ServerPlayer p, int ticks, int what) {
        free(p);
        held.put(p.getUUID(), new Held(p, clock + ticks, what));
        for (var a : List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH)) {
            var at = p.getAttribute(a);
            if (at != null) at.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(STOPPED, -.96, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        add(new GuyThing(GuyThing.Kind.HELD, 0, p.position(), p.yBodyRot, time(), time() + ticks, 0, 0, p.getId() * 4 + what, List.of()));
    }
    /** Whoever fights it hard enough gets out of it by themselves: what they still move is a hair's breadth, and is counted. */
    private void holds(Held h) {
        Vec3 at = h.who.position();
        if (Math.hypot(at.x - h.was.x, at.z - h.was.z) > .002) h.struggled++;
        h.was = at;
        if (clock >= h.until || h.who.isRemoved() || !h.who.isAlive() || h.what != 2 && h.struggled >= GuyGeometry.PATCH_STRUGGLE) free(h.who);
    }
    /** They can move again: it is over, or a friend has knocked them out of it. */
    void free(ServerPlayer p) {
        Held h = held.remove(p.getUUID());
        if (h == null) return;
        for (var a : List.of(Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH)) { var at = p.getAttribute(a); if (at != null) at.removeModifier(STOPPED); }
        things.removeIf(t -> t.kind() == GuyThing.Kind.HELD && t.seed() / 4 == p.getId());
        changed = true;
    }
    /** {@code friend} hits {@code p}, who is held: they are out of it, and it doesn't hurt. Whether that is what happened. */
    public static boolean knocked(ServerPlayer p, Entity friend) {
        GuyFight f = now;
        if (f == null || friend == p || !f.held(p) || !(friend instanceof ServerPlayer q) || !f.party.contains(q.getUUID())) return false;
        f.free(p);
        f.sound(p.position(), SoundEvents.GLASS_BREAK, 1, 1.4F);
        return true;
    }

    // ------------------------------------------------------------------
    // What stands about
    // ------------------------------------------------------------------

    GuyThing add(GuyThing t) {
        GuyThing mine = new GuyThing(t.kind(), ++ids, t.at(), t.yaw(), t.born(), t.lands(), t.again(), t.over(), t.seed(), t.spots());
        things.add(mine);
        changed = true;
        return mine;
    }
    void put(GuyThing t) { for (int i = 0; i < things.size(); i++) if (things.get(i).id() == t.id()) { things.set(i, t); changed = true; } }
    void remove(int id) { if (things.removeIf(t -> t.id() == id)) changed = true; }
    @Nullable GuyThing thing(int id) { for (GuyThing t : things) if (t.id() == id) return t; return null; }
    long time() { return level.getGameTime() + ahead; }
    /** How far ahead of the world's clock this fight is: only ever moved by a test, which fights through it in one go. */
    long ahead;

    // ------------------------------------------------------------------
    // Small things
    // ------------------------------------------------------------------

    void hit(ServerPlayer p, float amount, boolean heavy) { if (!p.isCreative() && him != null) him.strike(p, amount, heavy); }
    static void push(ServerPlayer p, Vec3 v) { p.setDeltaMovement(v); p.hurtMarked = true; }
    static float yaw(Vec3 from, Vec3 to) { return (float) Math.toDegrees(Math.atan2(-(to.x - from.x), to.z - from.z)); }
    static Vec3 flat(Vec3 v, Vec3 or) { Vec3 f = new Vec3(v.x, 0, v.z); return f.lengthSqr() < 1e-4 ? or : f.normalize(); }
    /** The floor under {@code at}: a step or two up, a long way down. */
    Vec3 ground(Vec3 at) {
        var hit = level.clip(new ClipContext(at.add(0, 2.2, 0), at.add(0, -12, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty()));
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? at : new Vec3(at.x, hit.getLocation().y, at.z);
    }
    void sound(Vec3 at, SoundEvent s, float volume, float pitch) { level.playSound(null, at.x, at.y, at.z, s, SoundSource.HOSTILE, volume, pitch); }
    private void tell(String key) { for (ServerPlayer p : fighters()) p.displayClientMessage(Component.translatable("guynorman.heroesevolved." + key).withStyle(ChatFormatting.LIGHT_PURPLE), true); }
    private void bars(List<ServerPlayer> in) {
        bar.setProgress(Mth.clamp(him.getHealth() / him.getMaxHealth(), 0, 1));
        for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (!in.contains(p)) bar.removePlayer(p);
        if (stage == Stage.FIGHT) for (ServerPlayer p : in) bar.addPlayer(p);
    }

    // ------------------------------------------------------------------
    // For the console and tests
    // ------------------------------------------------------------------

    public static String status() {
        GuyFight f = now;
        if (f == null || f.him == null) return "Nobody is fighting Guynorman.";
        if (f.stage == Stage.DOWN) return "Guynorman is down.";
        if (f.kite != null) return "Guynorman has come for the light of a mast: he has to be made to let go of it " + f.kite.grips() + " more times. " + (f.kite.has() ? "He has it in his hands now." : "He is fighting for it.");
        StringBuilder blades = new StringBuilder();
        for (GuyBlade b : GuyBlade.values()) if (!f.gone(b)) blades.append(blades.isEmpty() ? "" : ", ").append(b.name().toLowerCase(Locale.ROOT));
        return String.format(Locale.ROOT, "Guynorman, part %d of 3: %.0f of %.0f health; %d fighting him; blades left: %s; he is at %s.", f.part, f.him.getHealth(), f.him.getMaxHealth(), f.fighters().size(),
                blades.isEmpty() ? "none" : blades, f.act.name().toLowerCase(Locale.ROOT)) + (f.night == null ? "" : f.night.has() ? " He has one of the ribbons, and the shield fills slower for it."
                : f.night.shield.open(f.part) ? " The shield has grown: he can be beaten out of this part." : " He can't be beaten out of this part before the shield grows.");
    }
    /** He starts {@code what} now, at whoever is nearest. */
    public static boolean castNow(GuyAct what) {
        GuyFight f = now;
        if (f == null || f.him == null || f.stage != Stage.FIGHT) return false;
        GuyMoves.lets(f);
        if (what == GuyAct.SPLIT) { f.split(); return true; }
        if (what == GuyAct.DARK) { f.dark(); return true; }
        if (what == GuyAct.DOWN) { f.part = 3; f.falls(); return true; }
        if (!what.his()) return false;
        ServerPlayer to = f.nearest(f.fighters()).orElse(null);
        if (to == null) return false;
        f.him.face(yaw(f.him.position(), to.position()));
        GuyMoves.begin(f, what, to);
        return true;
    }
    /** {@code blade} breaks in his arm, lit or not, as if somebody had just managed it. */
    public static boolean breakNow(GuyBlade blade) {
        GuyFight f = now;
        if (f == null || f.him == null || f.stage != Stage.FIGHT || f.gone(blade)) return false;
        f.snaps(blade, null);
        return true;
    }
    /** Something is stuck in the split while it is open, and it can't close. */
    public static boolean wedgeNow() {
        GuyFight f = now;
        if (f == null || f.act != GuyAct.SPLIT) return false;
        f.wedge(null, 2);
        return true;
    }
    /** At a mast, he lets go of the light now, whether or not he had it in his hand; on the last night, of the ribbon. */
    public static boolean letsGo() {
        GuyFight f = now;
        if (f != null && f.night != null) { boolean had = f.night.has(); f.night.lets(); return had; }
        if (f == null || f.kite == null) return false;
        f.kite.lets();
        return true;
    }
    /** On to his next part. */
    public static String nextPart() {
        GuyFight f = now;
        if (f == null || f.him == null || f.stage != Stage.FIGHT) return "Nobody is fighting Guynorman.";
        // (On the last night it isn't his to say: the arm takes him up, or the shard comes out of him.)
        if (f.night != null && f.part > 1) { if (f.part == 2) f.night.shield.climbs(); else f.night.shield.beaten(); return status(); }
        f.splits = f.part;
        f.him.setHealth(f.him.getMaxHealth() * (f.part == 1 ? GuyGeometry.PART_TWO : f.part == 2 ? GuyGeometry.PART_THREE : GuyGeometry.ENDS));
        if (f.part < 3) f.next(); else f.falls();
        return status();
    }
    /** He thinks of nothing to do for {@code ticks}. */
    public static void waits(int ticks) { if (now != null) now.rest = ticks; }
}

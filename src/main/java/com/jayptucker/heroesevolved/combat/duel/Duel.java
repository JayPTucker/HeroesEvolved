package com.jayptucker.heroesevolved.combat.duel;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.story.actor.SwordMotion.Swing;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A boss who fights hand to hand, as a Souls-like's does (the user, December 21, 2026): what Sylar's two duels share, the
 * sword fight in the frozen city ({@code story/sylar/FrozenCityFight}) and the End's ({@code endgame/Inheritance}). It holds the
 * string of blows in hand, his guard and his feet between moves; each fight brings its own strings, its own ground and its own drawing.
 * <ul>
 * <li>A string is a list of {@link Cut}s on one clock. Each aims again as its windup starts, draws its mark there (so moving
 * beats it), and steps him forward in its last few ticks, so he lands where the mark says.</li>
 * <li>After the first he can only turn so far for the next ({@link #TURN}): go through him or round him and the rest miss.</li>
 * <li>Rhythm is the difficulty, not speed: quick blows, then one held long past where you'd guess. No windup is under
 * {@link #QUICKEST} ticks.</li>
 * <li>His guard wears with every blow that lands, with a dodge through one of his and with a shield raised at the last moment.
 * Worn through, it breaks and he is open.</li>
 * </ul>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public abstract class Duel {
    /** No blow is ever quicker than this from its mark to its landing. */
    public static final int QUICKEST = 9;
    /** How far he can turn from one blow of a string to the next (radians). */
    public static final double TURN = Math.toRadians(80);
    /** A shield raised no longer ago than this turns a blow. */
    public static final int GUARD_WINDOW = 11;
    /** What turning a blow and dodging through one take off his guard. */
    public static final float GUARD_WEARS = 0.16F, DODGE_WEARS = 0.09F;
    /** Feet higher than this over the ground clear a blow that goes round him (a jump). */
    public static final double JUMP_CLEAR = 0.6;

    /**
     * Where a blow lands: a wedge ahead, a lane ahead, a lane he runs down, a ring he drops into, all round him at the shins,
     * or a wide band ahead that passes over whoever is close in to him.
     */
    public enum Shape { WEDGE, LANE, DASH, SLAM, ROUND, SCYTHE }

    /**
     * One blow: when in its string its windup starts and how long that is (ticks), its damage, how far it reaches (blocks; the
     * ring's radius for a slam), half its width (radians for a wedge, blocks for a lane), how far he may step into it, whether
     * it is heavy (knocks a shield aside, throws you), and how near him it passes over (a scythe).
     */
    public record Cut(Swing swing, Shape shape, int at, int windup, float damage, double reach, double width, double step, boolean heavy, double inner) {
        public Cut(Swing swing, Shape shape, int at, int windup, float damage, double reach, double width, double step, boolean heavy) {
            this(swing, shape, at, windup, damage, reach, width, step, heavy, 0);
        }
        public int lands() { return at + windup; }
        /** The same blow {@code ticks} later in the string. */
        public Cut after(int ticks) { return new Cut(swing, shape, at + ticks, windup, damage, reach, width, step, heavy, inner); }
    }

    public final ServerLevel level;
    public final Mob body;
    /** His own time: it stands still while he is stopped. */
    public int ticks;
    /** How long the move in hand has been winding up. */
    public int castAge;
    /** Whom the move in hand is for, and where it was fixed when its windup began. */
    public @Nullable ServerPlayer focus;
    public Vec3 mark = Vec3.ZERO, facing = new Vec3(0, 0, 1);
    /** The string in hand: its blows, the one winding up, where it takes him, and whether he is in the air. */
    public List<Cut> cuts = List.of();
    public @Nullable Cut cut;
    public Vec3 cutFrom = Vec3.ZERO, cutTo = Vec3.ZERO, laneEnd = Vec3.ZERO;
    public boolean airborne;
    /** The breath after a string (ticks left, and its whole length); whether he cut it short, so what is next comes at once. */
    public int recover, recovering;
    public boolean chained;
    /** His feet between moves: which way round, whether he just walks in, and when he last turned. */
    public int circling = 1, turnedAt = -1000;
    public boolean stalking;
    /** Who is eating or drinking in front of him, and when he last came for that. */
    public @Nullable ServerPlayer greedy;
    public int greedAt = -1000;
    /** His guard: how worn (0 to 1), when last, how often broken, and how long he is down for now. */
    public float stance;
    public int stanceAt = -1000, breaks, broken;
    /** When each fighter last dodged through a blow of his. */
    public final Map<UUID, Integer> slipped = new HashMap<>();

    protected Duel(ServerLevel level, Mob body) { this.level = level; this.body = body; }

    // ------------------------------------------------------------------
    // What each fight brings
    // ------------------------------------------------------------------

    /** Everyone on their feet who fights him. */
    public abstract List<ServerPlayer> fighters();
    /** Whom his blows hurt near {@code at}. */
    public abstract List<LivingEntity> foes(Vec3 at, double radius);
    /** Whether {@code e} is past fighting (knelt, down): no blow of his lands on them. */
    public boolean spared(LivingEntity e) { return false; }
    /** What his body does from this tick. */
    protected abstract void swing(Swing swing, int windup);
    /** How worn his guard shows (the strip under his bar). */
    protected abstract void showStance(float share);
    /** The ground under {@code at}. */
    public abstract Vec3 floor(Vec3 at);
    /** The ground's height at a step of his. */
    protected abstract double stand(double x, double y, double z);
    /** {@code to}, or somewhere he may be instead. */
    public Vec3 safe(Vec3 to) { return to; }
    /** The mark of {@code cut}, which has just begun to wind up: drawn, and told to whoever watches for it (combat/Telegraphs). */
    protected abstract void drawMark(Cut cut);
    /** {@code cut} lands: its drawing and its sound. */
    protected abstract void drawCut(Cut cut);
    /** He leaves the ground in a leap. */
    protected void drawLeap() {}
    /** Whom {@code cut} is for, asked as its windup starts ({@code first}: of its string): whoever the string is for while they stand, else the nearest. */
    protected @Nullable ServerPlayer aim(Cut cut, boolean first) {
        return focus != null && focus.isAlive() && !spared(focus) && focus.level() == level ? focus : nearest();
    }
    /** How far he turns for a blow after the first ({@code other}: it is for somebody else than the last one was). */
    protected double turns(boolean other) { return TURN; }
    /** Where a leap or a dash at {@code t} is meant for: where they stand, unless he has learned better. */
    protected Vec3 leads(ServerPlayer t, Cut cut) { return t.position(); }
    /** A blow of {@code damage} on {@code foe}, by this fight's numbers. */
    public abstract void harm(LivingEntity foe, float damage, boolean heavy);
    /** Throws {@code foe}. */
    protected abstract void push(LivingEntity foe, Vec3 way);
    /** {@code p} turned a blow at {@code at} with a shield: its drawing and its sound. */
    protected abstract void drawTurned(ServerPlayer p, Vec3 at, Vec3 from);
    /** {@code p} dodged through a blow. */
    protected abstract void drawSlipped(ServerPlayer p);
    /** What his guard is worth in damage, whole. */
    public abstract float whole();
    /** How long it keeps before it mends, and how much of it comes back a tick. */
    protected int stanceKeeps() { return 70; }
    protected float stanceBack() { return 0.008F; }
    /** Whom of {@code fighters} he would go for (Sylar: story/sylar/Unbound); never empty unless they are. */
    protected List<ServerPlayer> prefers(List<ServerPlayer> fighters) { return fighters; }
    /** Whether nothing can wear his guard now (a scene, a change). */
    protected boolean steady() { return false; }
    /** His guard is worn through. */
    protected abstract void breakOpen();
    /** He gets up off his knee. */
    protected void stoodUp() {}
    /** Whether he may walk to {@code next} between moves, and where back toward if not. */
    protected abstract boolean within(Vec3 next, double margin);
    protected abstract Vec3 anchor();

    // ------------------------------------------------------------------
    // One blow
    // ------------------------------------------------------------------

    /** Its windup starts: he picks where it lands now, and nothing moves it after. */
    public void begin(Cut cut, boolean first) {
        this.cut = cut;
        ServerPlayer was = focus, t = aim(cut, first);
        Vec3 feet = body.position();
        if (t != null) {
            focus = t;
            facing = first ? flat(t.position().subtract(feet)) : toward(facing, flat(t.position().subtract(feet)), turns(t != was));
        }
        double off = t == null ? 3 : Math.hypot(t.getX() - feet.x, t.getZ() - feet.z);
        Vec3 goes = t == null ? feet : leads(t, cut);
        if (t != null && cut.shape() == Shape.DASH && first) facing = flat(goes.subtract(feet));
        cutFrom = feet;
        switch (cut.shape()) {
            case WEDGE, LANE, ROUND, SCYTHE -> {
                cutTo = safe(stride(facing.scale(Math.clamp(off - 1.9, 0.01, Math.max(0.01, cut.step())))));
                mark = floor(cutTo);
                laneEnd = mark.add(facing.scale(cut.reach()));
            }
            case DASH -> {
                cutTo = safe(stride(facing.scale(Math.clamp(off + 3.5, 5, cut.step()))));
                mark = floor(feet);
                laneEnd = mark.add(facing.scale(Math.hypot(cutTo.x - feet.x, cutTo.z - feet.z) + 1));
            }
            case SLAM -> {
                Vec3 to = goes;
                if (Math.hypot(to.x - feet.x, to.z - feet.z) > cut.step()) to = feet.add(facing.scale(cut.step()));
                Vec3 there = safe(to);
                cutTo = mark = floor(there);
            }
        }
        drawMark(cut);
        swing(cut.swing(), cut.windup());
    }

    /**
     * As far along {@code way} as his feet can take him: over a block's step up and down, and stopped by anything taller. (A
     * straight sweep stops dead at the first rise, and the End's ground is all rises.)
     */
    public Vec3 stride(Vec3 way) {
        double length = Math.min(40, way.horizontalDistance());
        Vec3 dir = flat(way), at = body.position();
        for (double gone = 0; gone < length - 1e-6; ) {
            double by = Math.min(0.25, length - gone);
            Vec3 next = at.add(dir.scale(by)), stood = null;
            for (double up = 0; up <= 1.26 && stood == null; up += 0.25) if (SpeedService.safe(body, next.add(0, up, 0))) stood = next.add(0, up, 0);
            if (stood == null) break;
            double under = stand(stood.x, stood.y + 0.1, stood.z);
            if (under < stood.y && stood.y - under <= 1.3 && SpeedService.safe(body, new Vec3(stood.x, under, stood.z))) stood = new Vec3(stood.x, under, stood.z);
            at = stood;
            gone += by;
        }
        return at;
    }

    /** Every tick of a string: the next blow begins, he is carried to its mark, and it lands. */
    public void tickCuts() {
        for (Cut next : cuts) if (next.at() > 0 && next.at() == castAge) begin(next, false);
        Cut now = cut;
        if (now == null) return;
        int age = castAge - now.at();
        if (age <= now.windup()) carry(now, age);
        else still();
        face(facing);
        if (age == now.windup()) strike(now);
    }

    /** His feet through one blow: still while he coils, then the step (or the run, or the leap) that brings him to its mark. */
    private void carry(Cut cut, int age) {
        if (cut.shape() == Shape.SLAM) {
            float k = Beats.between(age, cut.windup() * 0.45F, cut.windup());
            if (k <= 0) { still(); return; }
            if (!airborne) {
                airborne = true;
                body.setNoGravity(true);
                drawLeap();
            }
            // Up quickly, hanging a moment at the top, then straight down.
            place(cutFrom.lerp(cutTo, Beats.ease(Beats.Ease.SMOOTH, k)).add(0, 4.6 * Math.sin(Math.PI * Math.pow(k, 0.72)), 0));
            if (k >= 1) grounded();
            return;
        }
        int step = cut.shape() == Shape.DASH ? 4 : 5;
        float k = Beats.move(age, cut.windup() - step, cut.windup(), Beats.Ease.SMOOTH);
        if (k <= 0 || cutTo.distanceToSqr(cutFrom) < 0.01) { still(); return; }
        Vec3 at = cutFrom.lerp(cutTo, k);
        place(new Vec3(at.x, Math.max(at.y, stand(at.x, at.y + 0.6, at.z) - 0.01), at.z));
    }

    public void grounded() {
        if (!airborne) return;
        airborne = false;
        body.setNoGravity(false);
    }

    /** The blow lands: everyone standing in its shape. */
    private void strike(Cut cut) {
        Vec3 at = mark;
        List<LivingEntity> struck = new ArrayList<>();
        for (LivingEntity foe : foes(at, cut.reach() + (cut.shape() == Shape.DASH ? 3 : 1))) if (lies(cut, foe)) struck.add(foe);
        drawCut(cut);
        for (LivingEntity foe : struck) {
            if (!land(foe, cut.damage(), cut.heavy(), body.position())) continue;
            Vec3 way = switch (cut.shape()) {
                case SLAM, ROUND -> flat(foe.position().subtract(at));
                default -> facing;
            };
            push(foe, way.scale(cut.heavy() ? 0.75 : 0.35).add(0, cut.heavy() ? 0.38 : 0.12, 0));
        }
        if (cut.shape() == Shape.SLAM) grounded();
    }

    /** Whether {@code foe} stands in {@code cut}'s shape: the same shape its mark shows. */
    public boolean lies(Cut cut, LivingEntity foe) { return lies(cut, mark, facing, laneEnd, foe); }

    /** The same for a blow made at {@code at}, facing {@code facing} (an echo's). */
    public static boolean lies(Cut cut, Vec3 at, Vec3 facing, Vec3 laneEnd, LivingEntity foe) {
        Vec3 to = foe.position().subtract(at);
        double flat = Math.hypot(to.x, to.z), half = foe.getBbWidth() / 2;
        if (to.y > (cut.shape() == Shape.SCYTHE ? 3.4 : 2.6) || to.y < -2) return false;
        return switch (cut.shape()) {
            case WEDGE, SCYTHE -> {
                if (flat > cut.reach() + half || flat < cut.inner() - half) yield false;
                double angle = flat < 0.6 ? 0 : Math.acos(Math.clamp((to.x * facing.x + to.z * facing.z) / flat, -1, 1));
                yield angle <= cut.width();
            }
            case ROUND, SLAM -> flat <= cut.reach() + half && (cut.shape() == Shape.SLAM || to.y < JUMP_CLEAR);
            case LANE, DASH -> off(foe.position(), at, laneEnd) <= cut.width() + half;
        };
    }

    /**
     * A blow of his reaches {@code foe}: a shield raised in the last moment turns it and jars him; one held up takes what isn't
     * armour-piercing, and a heavy blow knocks it aside. False if it was turned.
     */
    public boolean land(LivingEntity foe, float damage, boolean heavy, Vec3 from) {
        if (!foe.isAlive() || spared(foe)) return false;
        boolean shield = foe instanceof ServerPlayer p && guarding(p, from);
        if (shield && foe instanceof ServerPlayer p && turned(p, from)) return false;
        harm(foe, damage, heavy);
        if (shield && heavy && foe instanceof ServerPlayer p) p.disableShield();
        return true;
    }

    /** The string is over or broken off: his feet are his own again. */
    public void clearCuts() {
        cut = null;
        cuts = List.of();
        grounded();
    }

    // ------------------------------------------------------------------
    // His guard
    // ------------------------------------------------------------------

    /** A blow of {@code dealt} landed on him ({@code open}: in the breath after his own). */
    public void struck(float dealt, boolean charged, boolean open) { wear(dealt / whole() * (charged ? 1.5F : 1) * (open ? 1.5F : 1)); }

    /** Wears his guard by {@code share} of the whole. */
    public void wear(float share) {
        if (share <= 0 || broken > 0 || steady()) return;
        stance = Math.min(1, stance + share);
        stanceAt = ticks;
        if (stance >= 1) breakOpen();
        else showStance(stance);
    }

    public void tickStance() {
        if (broken > 0) {
            if (--broken == 0) { stance = 0; showStance(0); stoodUp(); }
            return;
        }
        if (stance <= 0 || ticks - stanceAt < stanceKeeps()) return;
        stance = Math.max(0, stance - stanceBack());
        showStance(stance);
    }

    /** Whether {@code p}'s shield is up against something at {@code from}. */
    public static boolean guarding(ServerPlayer p, Vec3 from) {
        if (!p.isBlocking()) return false;
        Vec3 to = from.subtract(p.position());
        Vec3 flat = new Vec3(to.x, 0, to.z);
        return flat.lengthSqr() < 0.04 || flat(p.getLookAngle()).dot(flat.normalize()) > 0;
    }

    /** A shield raised in the last {@link #GUARD_WINDOW} ticks turns the blow: no harm, and it jars him. */
    private boolean turned(ServerPlayer p, Vec3 from) {
        if (p.getTicksUsingItem() > GUARD_WINDOW) return false;
        Vec3 at = p.getEyePosition().add(0, -0.3, 0).add(flat(from.subtract(p.position())).scale(0.7));
        drawTurned(p, at, from);
        wear(GUARD_WEARS);
        return true;
    }

    /** A dodge that lets one of his blows by (combat/StyleMotion cancelled it): it wears him, once a blow. */
    @SubscribeEvent(priority = EventPriority.LOW, receiveCanceled = true)
    public static void slipped(LivingIncomingDamageEvent event) {
        if (!event.isCanceled() || !(event.getSource().getEntity() instanceof Duelist by) || !(event.getEntity() instanceof ServerPlayer p) || !StyleMotion.evading(p)) return;
        Duel f = by.duel();
        if (f == null || f.ticks - f.slipped.getOrDefault(p.getUUID(), -1000) < 6) return;
        f.slipped.put(p.getUUID(), f.ticks);
        f.drawSlipped(p);
        f.wear(DODGE_WEARS);
    }

    // ------------------------------------------------------------------
    // His feet
    // ------------------------------------------------------------------

    /** The fighter nearest him, or null. */
    public @Nullable ServerPlayer nearest() {
        ServerPlayer near = null;
        double best = Double.MAX_VALUE;
        for (ServerPlayer p : prefers(fighters())) { double d = p.distanceToSqr(body); if (d < best) { best = d; near = p; } }
        return near;
    }

    /** A new rest: which way round he goes, and whether this time he simply walks at you. */
    public void fresh() {
        if (level.random.nextInt(3) == 0) circling = -circling;
        stalking = level.random.nextInt(10) < 3;
    }

    /**
     * One tick between moves: he never stands and waits. He keeps {@code keeps} blocks between you, walks round you one way
     * and then the other, now and then comes straight at you, gives ground when you crowd him, and runs when you are past
     * {@code runs} or out of his sight. He walks by his own movement, set each tick, not by pathfinding, so he can go
     * sideways and face you; only a long approach is pathed. A push he is still riding is left alone, so he can be thrown.
     */
    public void circle(ServerPlayer near, double keeps, double pace, double runs) {
        double best = near.distanceTo(body);
        Vec3 v = body.getDeltaMovement();
        if (Math.hypot(v.x, v.z) > 0.32) return; // thrown: he rides it out
        if (best > runs || Math.abs(near.getY() - body.getY()) > 2.5 || !sees(near)) {
            body.getNavigation().moveTo(near, 1.25);
            return;
        }
        body.getNavigation().stop();
        turn(near, 18);
        if (body.horizontalCollision && ticks - turnedAt > 8) {
            circling = -circling;
            turnedAt = ticks;
            if (body.onGround()) body.setDeltaMovement(v.x, 0.42, v.z);
        } else if (ticks - turnedAt > 50 && level.random.nextInt(40) == 0) {
            circling = -circling;
            turnedAt = ticks;
        }
        Vec3 to = flat(near.position().subtract(body.position())), side = new Vec3(-to.z, 0, to.x).scale(circling);
        double in = Math.clamp((best - (stalking ? 3 : keeps)) * 0.1, -0.12, stalking ? 0.1 : 0.17), round = stalking ? 0.035 : pace;
        Vec3 step = to.scale(in).add(side.scale(round)), next = body.position().add(step.scale(8));
        // Off his ground: back toward its middle.
        if (!within(next, 2)) {
            if (ticks - turnedAt > 8) { circling = -circling; turnedAt = ticks; }
            step = flat(anchor().subtract(body.position())).scale(0.14);
        }
        body.setDeltaMovement(step.x, body.getDeltaMovement().y, step.z);
        body.hasImpulse = true;
    }

    /** Whether nothing solid stands between him and {@code p}. */
    protected boolean sees(ServerPlayer p) {
        return level.clip(new net.minecraft.world.level.ClipContext(body.getEyePosition(), p.getEyePosition(), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, body)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
    }

    /** Someone eating or drinking within {@code reach} of him, at most once in {@code every} ticks: he means to come at once. True as he notices. */
    public boolean greed(List<ServerPlayer> fighters, double reach, int every) {
        if (greedy != null && (ticks - greedAt > 30 || !fighters.contains(greedy))) greedy = null;
        if (ticks - greedAt < every) return false;
        for (ServerPlayer p : fighters) {
            if (!p.isUsingItem() || p.getTicksUsingItem() < 6 || p.distanceTo(body) > reach) continue;
            UseAnim use = p.getUseItem().getUseAnimation();
            if (use != UseAnim.EAT && use != UseAnim.DRINK) continue;
            greedy = p;
            greedAt = ticks;
            return true;
        }
        return false;
    }

    /** Puts him at {@code to}, sent this tick. */
    public void place(Vec3 to) {
        body.teleportTo(to.x, to.y, to.z);
        body.setDeltaMovement(Vec3.ZERO);
        body.fallDistance = 0;
        body.hasImpulse = true;
    }

    /** Planted: no push slides him while he coils. */
    public void still() {
        Vec3 v = body.getDeltaMovement();
        body.setDeltaMovement(0, Math.min(0, v.y), 0);
    }

    /** All of him faces {@code way}. */
    public void face(Vec3 way) {
        float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        body.setYRot(yaw);
        body.setYHeadRot(yaw);
        body.yBodyRot = yaw;
        body.setXRot(0);
    }

    /** Turns to face {@code t}, at most {@code degrees} this tick. */
    public void turn(@Nullable LivingEntity t, double degrees) {
        if (t == null) return;
        Vec3 now = Vec3.directionFromRotation(0, body.getYHeadRot());
        face(toward(now, flat(t.position().subtract(body.position())), Math.toRadians(degrees)));
    }

    public void sound(Vec3 at, SoundEvent sound, float volume, float pitch) { level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch); }

    /** {@code v} on the ground, a block long (north if it has no way to go). */
    public static Vec3 flat(Vec3 v) {
        double l = Math.hypot(v.x, v.z);
        return l < 1e-4 ? new Vec3(0, 0, 1) : new Vec3(v.x / l, 0, v.z / l);
    }

    /** {@code from} turned toward {@code to} by at most {@code most} radians, on the ground. */
    public static Vec3 toward(Vec3 from, Vec3 to, double most) {
        double a = Math.atan2(from.z, from.x), d = Math.atan2(to.z, to.x) - a;
        while (d > Math.PI) d -= 2 * Math.PI;
        while (d < -Math.PI) d += 2 * Math.PI;
        a += Math.clamp(d, -most, most);
        return new Vec3(Math.cos(a), 0, Math.sin(a));
    }

    /** How far {@code p} is from the line {@code a} to {@code b}, seen from above. */
    public static double off(Vec3 p, Vec3 a, Vec3 b) {
        double dx = b.x - a.x, dz = b.z - a.z, l = dx * dx + dz * dz;
        double k = l < 1e-6 ? 0 : Math.clamp(((p.x - a.x) * dx + (p.z - a.z) * dz) / l, 0, 1);
        return Math.hypot(p.x - a.x - dx * k, p.z - a.z - dz * k);
    }
}

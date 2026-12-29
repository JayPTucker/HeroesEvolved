package com.jayptucker.heroesevolved.signal;

import com.jayptucker.heroesevolved.combat.BossAnswers;
import com.jayptucker.heroesevolved.combat.BossGear;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.combat.BossRematch;
import com.jayptucker.heroesevolved.combat.BossScaling;
import com.jayptucker.heroesevolved.combat.Telegraphs;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.dungeon.Fought;
import com.jayptucker.heroesevolved.dungeon.Run;
import com.jayptucker.heroesevolved.dungeon.TrainPayload;
import com.jayptucker.heroesevolved.dungeon.Tunnel;
import com.jayptucker.heroesevolved.dungeon.TunnelGeometry;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.reborn.NineFifteen;
import com.jayptucker.heroesevolved.reborn.RedLamp;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.story.companion.CompanionEntity;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.sunborn.Daylight;
import com.jayptucker.heroesevolved.time.ProjectileTimeService;
import com.jayptucker.heroesevolved.time.TimeFlow;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

import static com.jayptucker.heroesevolved.dungeon.TunnelGeometry.*;
import static com.jayptucker.heroesevolved.keeper.KeeperGeometry.angle;
import static com.jayptucker.heroesevolved.keeper.KeeperGeometry.flat;
import static com.jayptucker.heroesevolved.keeper.KeeperGeometry.polar;
import static com.jayptucker.heroesevolved.keeper.KeeperGeometry.wrap;
import static com.jayptucker.heroesevolved.signal.SignalGeometry.*;

/**
 * The Signalman's fight, in the hall under the tunnel the 9:14 never came out of (docs/the-nine-fourteen.md). <b>One rule:</b> on red nothing arrives, on
 * clear all of it does. His arm says which, and he never does anything it hasn't said first. What is on its way to somebody while it is red stops where it
 * is: shots ({@link #holds}), his own blows ({@link HangingBlow}), the train ({@link Passing}), what has been done to him ({@link Hung}), and
 * everybody's own steps ({@link Steps}). As it clears, all of that goes on.
 * <ul>
 *   <li><b>One: on red.</b> The rule, one thing at a time.</li>
 *   <li><b>Two: both arms.</b> The hall is cut in two, and he changes the halves over.</li>
 *   <li><b>Three: it's going out.</b> Every time his arm dips the train behind him comes on.</li>
 * </ul>
 * At the end of it he is holding the train up, and {@link Rescue} takes over.
 */
public final class SignalFight extends Fought {
    /** What somebody has done to him that he hasn't felt yet: how much, by what, from which side of the seam, and how it is drawn. */
    private record Hung(DamageSource source, float amount, boolean west, Vec3 from, HungPayload.Hit drawn) {}
    /** Steps somebody is still leaving on one side of the seam. */
    private static final class Walk {
        final ServerPlayer whose;
        final List<Steps.Step> steps = new ArrayList<>();
        /** Where the last image could have been, and where they stood when it stopped. */
        Vec3 last, till;
        double gone;
        boolean stopped;
        Walk(ServerPlayer whose) { this.whose = whose; last = till = whose.position(); }
    }
    private static final class Cap {
        final Vec3 at;
        final int line, until;
        int lit = -1;
        Cap(Vec3 at, int line, int until) { this.at = at; this.line = line; this.until = until; }
    }
    /** Every one of them that is on, for {@link #holds}. */
    private static final Set<SignalFight> LIVE = Collections.newSetFromMap(new WeakHashMap<>());
    private static final int COLOUR = 0xFF7A5C;
    /** How deep he speaks (as {@code StoryActorEntity.voice} counts it). */
    private static final int VOICE = 62;

    final SignalmanEntity him;
    private final double floor;
    final Passing light;
    private final BossGear.Read gear = new BossGear.Read();
    private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("dungeon.heroesevolved.tunnel.signalman.bar"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
    private final ArrayDeque<float[]> recent = new ArrayDeque<>();
    private final Map<UUID, Float> strengths = new HashMap<>();
    private final Set<UUID> hit = new HashSet<>();
    private final Set<String> told = new HashSet<>();
    private final Map<ResourceLocation, Integer> again = new HashMap<>();

    // What hangs in the red.
    private final List<Hung> hung = new ArrayList<>();
    private final List<Map<UUID, Walk>> walks = List.of(new HashMap<>(), new HashMap<>());
    private final List<Steps> home = new ArrayList<>();
    private final List<HangingBlow> blows = new ArrayList<>();
    private final List<Cap> caps = new ArrayList<>();
    private boolean changed;

    private float average = 1, weight = 1;
    private int tier, lastHurt, clock, began, windup, part = 1;
    private SignalAct act = SignalAct.WALK;
    /** When his arm next has something else to say, when it began to say this, how often it has, and until when all that hung is still landing. */
    private int next = 70, armAt, cycle, landing;
    private final boolean[] red = new boolean[2];
    private int taps, tapped, rustedUntil, rootedUntil, lockedUntil, steady, dips, dipUntil, capsAt, line = 1, moved, secondBell, thrown;
    private boolean due, turned, stepped, fooled, had, over, staged;
    private Vec3 mark = Vec3.ZERO;
    private double swept;
    private @Nullable Rescue rescue;
    /** Who has beaten him, once it is over but for the film of it. */
    private @Nullable List<ServerPlayer> beat;

    private SignalFight(Run run, SignalmanEntity him) {
        super(run, IN_THE_HALL);
        this.him = him;
        floor = run.world(0., FEET, 0.).y;
        light = new Passing(run, true, this::arrives);
    }

    /** He is walking his line, with his back to them. */
    public static @Nullable SignalFight begin(Run run) {
        SignalmanEntity him = ModEntities.SIGNALMAN.get().create(run.level);
        if (him == null) return null;
        SignalFight f = new SignalFight(run, him);
        him.fight = f;
        Vec3 at = Vec3.atBottomCenterOf(run.marked("spawn:signalman").getFirst());
        him.moveTo(at.x, at.y, at.z, -90, 0);
        him.face(-90);
        f.size();
        him.setHealth(him.getMaxHealth());
        run.level.addFreshEntity(him);
        LIVE.add(f);
        Tunnel.train(run, TrainPayload.FIRST);
        return f;
    }

    boolean owns(SignalmanEntity e) { return e == him && (run.fight() == this || clock == 0); }
    boolean owns(HangingBlow b) { return blows.contains(b) && (run.fight() == this || clock == 0); }
    public SignalmanEntity him() { return him; }
    public SignalAct act() { return act; }
    public int part() { return part; }
    public int age() { return clock - began; }
    public int dips() { return dips; }
    public Passing light() { return light; }
    public List<HangingBlow> blowsUp() { return List.copyOf(blows); }
    public @Nullable Rescue rescue() { return rescue; }
    /** The line he keeps to: 0 the north one, 1 the south. */
    public int line() { return line; }
    public Vec3 place(double x, double z) { return run.world(x, FEET, z); }
    List<ServerPlayer> fighters() { return run.fighters(room); }

    // ------------------------------------------------------------------
    // The party
    // ------------------------------------------------------------------

    float blows() { return BossScaling.blowScale(average) * BossRematch.blows(tier) * (1 + .1F * (part - 1)); }
    /** How many ticks a blow that takes {@code ticks} has here: a weaker party sees it for longer. */
    private int paced(int ticks) { return Math.round(ticks * BossScaling.windupScale(average)); }
    float average() { return average; }

    private void size() {
        List<ServerPlayer> in = fighters();
        for (ServerPlayer p : in) strengths.merge(p.getUUID(), BossScaling.strength(p, BASELINE), Math::max);
        BossScaling.companions(in, strengths);
        weight = 0;
        for (float s : strengths.values()) weight += s;
        weight = Math.max(.5F, weight);
        float sum = 0;
        for (ServerPlayer p : in) sum += BossScaling.strength(p, BASELINE);
        if (!in.isEmpty()) { average = sum / in.size(); tier = Math.max(tier, BossRematch.tier(in, BossRematch.Boss.SIGNALMAN)); }
        double health = HEALTH * BossScaling.healthScale(weight) * BossRematch.health(tier);
        var attribute = him.getAttribute(Attributes.MAX_HEALTH);
        if (attribute == null || health <= attribute.getValue() && clock > 0) return;
        float share = him.getHealth() / Math.max(1, him.getMaxHealth());
        attribute.setBaseValue(health);
        him.setHealth((float) health * share);
    }

    // ------------------------------------------------------------------
    // Each tick
    // ------------------------------------------------------------------

    /** He goes only by his own ending: gone any other way, nobody has beaten him, and nothing that follows from it would ever happen. */
    @Override public boolean elsewhere() { return beat != null; }
    @Override public boolean lost() { return !over && beat == null && him.isRemoved() || super.lost(); }

    @Override public boolean tick() {
        if (over) return true;
        // Bent time holds him: his fight waits, and so does what his arm says.
        if (TimeFlow.skips(run.level, BlockPos.containing(him.position()))) { him.waits(); return false; }
        clock++;
        ticks++;
        List<ServerPlayer> in = fighters();
        if (clock % 10 == 0 && beat == null) bars(in);
        if (rescue != null) {
            if (beat == null) {
                if (!rescue.tick()) return false;
                // All of it has gone by him; and what is left to see is outside.
                beat = winners();
                bar.removeAllPlayers();
                him.setInvisible(true);
                // (It is the end of Hugh's story: anybody who comes back for another go at him has seen it.)
                if (RedLamp.theirs(run.level.getServer())) NineFifteen.begin(run, beat);
            }
            if (!NineFifteen.tick()) return false;
            over = true;
            Tunnel.beaten(run, beat);
            return true;
        }
        if (clock % 20 == 0) size();
        gear.tick(clock);
        // Left alone he mends, no further than his part began.
        float full = him.getMaxHealth() * (part == 1 ? 1 : part == 2 ? PART_TWO : PART_THREE);
        if (clock - lastHurt > IDLE && clock % 20 == 0 && him.getHealth() < full) him.setHealth(Math.min(full, him.getHealth() + him.getMaxHealth() * IDLE_HEAL));
        if (in.isEmpty()) return false;
        if (clock == 24) speaks("You're on the line.");
        powers(in);
        signals(in);
        goesRed();
        steps(in);
        blowsFall(in);
        trains(in);
        caps(in);
        does(in);
        knocked();
        if (changed || clock % 40 == 0) tellHung();
        return false;
    }

    // ------------------------------------------------------------------
    // What his arm says
    // ------------------------------------------------------------------

    /** Whether it is red at {@code at}: whoever has Sunborn has their own light round them, and it isn't red in that. */
    boolean redAt(Vec3 at) { return rescue == null && red[west(at) ? 0 : 1] && !day(at); }
    private boolean west(Vec3 at) { return at.x - run.corner.getX() < SEAM; }
    private boolean day(Vec3 at) {
        for (ServerPlayer p : fighters()) if (BossLocks.has(p, NewPowers.SUNBORN) && flat(p.position(), at) < DAY && Daylight.DAYLIGHT.of(p) > Daylight.DAYLIGHT.capacity(p) * DAY_LEFT) return true;
        return false;
    }
    /** Whether {@code shot} is somewhere it is red now, or would be with its next step: it stops there, and keeps all it has ({@code time/ProjectileTimeService}). */
    public static boolean holds(Projectile shot, Vec3 end) {
        for (SignalFight f : LIVE) {
            if (f.run.level != shot.level() || !f.red[0] && !f.red[1]) continue;
            AABB hall = f.run.box(IN_THE_HALL);
            if (!hall.contains(shot.position()) || !f.redAt(shot.position()) && !(hall.contains(end) && f.redAt(end))) continue;
            // What is thrown out of daylight arrives when it is thrown.
            if (shot.getOwner() instanceof ServerPlayer p && f.day(p.position())) continue;
            return true;
        }
        return false;
    }

    private void arm(Aspect to) {
        Aspect was = him.says();
        if (was == to) return;
        him.says(to);
        armAt = clock;
        if (to.any()) bell(1);
        else if (to == Aspect.CLEAR) bell(2);
        // They stop where they are as it begins to drop, not as it lands: that is the time there is to be a step to the side.
        for (int side = 0; side < 2; side++) if (!to.red(side == 0)) for (Walk w : walks.get(side).values()) w.stopped = true;
    }
    private void bell(int times) {
        Vec3 at = him.position().add(0, 3, 0);
        sound(at, SoundEvents.BELL_BLOCK, 2.4F, times == 1 ? .8F : 1.1F);
        if (times > 1) secondBell = clock + 4;
    }

    /** Whether his arm is busy with something other than saying anything. */
    private boolean busy() { return act.swings() || act == SignalAct.TAKES || act == SignalAct.CRACKS || act == SignalAct.CLIPS; }

    private void signals(List<ServerPlayer> in) {
        if (secondBell == clock) sound(him.position().add(0, 3, 0), SoundEvents.BELL_BLOCK, 2.4F, 1.1F);
        if (rustedUntil > 0 && clock >= rustedUntil) { rustedUntil = 0; him.rust(0); next = clock + 20; }
        if (staged || clock < 60 || rustedUntil > 0) return;
        if (busy()) { next = Math.max(next, clock + 12); return; }
        if (part == 3) { holdsOn(); return; }
        if (clock < next) return;
        if (part == 1) one(); else two();
    }
    private void one() {
        switch (him.says()) {
            case NONE -> {
                arm(Aspect.RED);
                taps = TAPS[0];
                // The first time there is only the rule to learn.
                due = cycle > 0 && cycle % 3 != 0;
                cycle++;
                next = clock + GOES_UP + RED_ONE;
                if (cycle == 1) speaks("Nine-fourteen. And a second. It's always been nine-fourteen and a second.");
                tell("red", null);
            }
            case RED -> { arm(Aspect.CLEAR); next = clock + CLEAR; }
            default -> { arm(Aspect.NONE); next = clock + RESTS; if (run.level.random.nextInt(3) == 0) line = 1 - line; }
        }
    }
    /** One half and the other, and then all of it at once with the train due; and then he lets it hang for a moment. */
    private void two() {
        int beat = cycle++ % 5, halves = cycle > 5 ? HALVES_SOON : HALVES;
        switch (beat) {
            case 0, 1 -> { arm(beat == 0 ? Aspect.WEST : Aspect.EAST); taps = TAPS[1]; next = clock + halves; tell("halves", null); }
            case 2 -> { arm(Aspect.RED); taps = 0; due = true; next = clock + GOES_UP + RED_TWO; }
            case 3 -> { arm(Aspect.CLEAR); next = clock + CLEAR; }
            default -> { arm(Aspect.NONE); next = clock + RESTS; capsAt = clock + 6; }
        }
    }
    /** All he has left is keeping it up. */
    private void holdsOn() {
        if (him.says() == Aspect.RED) {
            if (clock >= lockedUntil && red[0] && --steady <= 0) dip();
        } else if (clock >= dipUntil && clock >= next) {
            if (dips >= DIPS) { caught(); return; }
            arm(Aspect.RED);
            taps = TAPS[2];
            steady = STEADY;
            capsAt = clock + 200;
        }
    }
    private void dip() {
        dips++;
        arm(Aspect.CLEAR);
        dipUntil = clock + DIP + DIP_MORE * dips;
        ServerPlayer stops = null;
        for (ServerPlayer p : fighters()) {
            double x = p.getX() - run.corner.getX();
            if (BossLocks.has(p, NewPowers.HEAVYWEIGHT) && x > nose() - STOPS && x < nose() + 2 && Math.abs(p.getZ() - run.corner.getZ() - MZ) < BORE && PlayerEnergyService.drain(p, STOPS_COST)) stops = p;
        }
        if (stops != null) { dips--; sound(stops.position(), SoundEvents.ANVIL_LAND, 2, .4F); CameraShakePayload.sendAround(run.level, stops.position(), 16, .5F, 10); tell("stopped", null); return; }
        comesOn();
        tell("dip", null);
    }
    /** Where the engine's front is now: it comes on two blocks for every dip. */
    public double nose() { return HALL_WAITS - dips * DIP_TAKES; }
    private void comesOn() {
        Tunnel.train(run, new TrainPayload(TrainPayload.Hang.HELD, (float) (dips * DIP_TAKES), 10, 0));
        Vec3 at = run.world(nose(), FEET + 1, MZ);
        sound(at, SoundEvents.WARDEN_SONIC_BOOM, 2.4F, .5F);
        sound(at, SoundEvents.ANVIL_LAND, 2, .45F);
        sound(at, SoundEvents.GENERIC_EXPLODE.value(), 1.4F, .5F);
        CameraShakePayload.sendAround(run.level, at, 40, .55F, 12);
        for (ServerPlayer p : fighters()) {
            double x = p.getX() - run.corner.getX();
            if (x < nose() - .6 || x > HALL_END + 1) continue;
            him.strike(p, FALL_HURT, false);
            push(p, new Vec3(-.9 - .12 * Math.min(8, x - nose()), .35, 0));
        }
    }
    /** The train is there. Nobody dies of it: the light catches all of them, and they are where they were. */
    private void caught() {
        dips = 0;
        letGo();
        arm(Aspect.NONE);
        next = clock + 70;
        him.setHealth(him.getMaxHealth() * PART_THREE);
        Tunnel.train(run, new TrainPayload(TrainPayload.Hang.HELD, 0, 24, 0));
        List<BlockPos> stands = run.marked("spawn:hall");
        int i = 0;
        for (ServerPlayer p : fighters()) {
            Vec3 at = Vec3.atBottomCenterOf(stands.get(i++ % stands.size()));
            him.strike(p, FALL_HURT, false);
            p.teleportTo(run.level, at.x, at.y, at.z, -90, 0);
            Dungeons.rightly(p, at);
        }
        Vec3 at = run.world(130., FEET, MZ);
        him.teleportTo(at.x, at.y, at.z);
        him.face(90);
        sound(run.world(SEAM, FEET, MZ), SoundEvents.TOTEM_USE, 1, .5F);
        say("signalman.caught");
    }

    /** What has gone red since the last tick, and what has cleared. */
    private void goesRed() {
        for (int side = 0; side < 2; side++) {
            boolean now = him.red(side == 0);
            if (now == red[side]) continue;
            red[side] = now;
            if (now) reddens(side); else clears(side);
        }
    }
    private void reddens(int side) {
        walks.get(side).clear();
        if (side == 0 || !red[0]) sound(run.world(side == 0 ? 110. : 130., FEET + 2, MZ), SoundEvents.BEACON_DEACTIVATE, 2, .5F);
        if (part == 2 && taps > 0 && him.says().split() && moved != armAt) { moved = armAt; weights(); }
    }
    /** All of it arrives. */
    private void clears(int side) {
        ProjectileTimeService.releaseInactive();
        landing = clock + LANDS_FOR;
        boolean any = false;
        for (Walk w : walks.get(side).values()) {
            if (w.steps.isEmpty()) continue;
            any = true;
            boolean his = BossLocks.has(w.whose, NewPowers.REDSHIFT);
            home.add(new Steps(w.whose.getId(), List.copyOf(w.steps), his ? him.position() : w.till, run.level.getGameTime(), his, 0));
        }
        walks.get(side).clear();
        List<Hung> now = new ArrayList<>();
        hung.removeIf(h -> { if (h.west != (side == 0)) return false; now.add(h); return true; });
        for (Hung h : now) lands(h.source, h.amount);
        if (any || !now.isEmpty()) {
            Vec3 at = run.world(side == 0 ? 110. : 130., FEET + 1.5, MZ);
            sound(at, SoundEvents.GENERIC_EXPLODE.value(), 1.4F, 1.4F);
            sound(at, SoundEvents.TRIDENT_THUNDER.value(), .9F, 1.5F);
            CameraShakePayload.sendAround(run.level, him.position(), 30, .15F + .05F * Math.min(8, now.size()), 7);
        }
        changed = true;
        if (due && !red[0] && !red[1] && light.phase() == PassingPayload.Phase.SINGS && him.says() == Aspect.CLEAR) { light.goes(); due = false; }
    }

    // ------------------------------------------------------------------
    // Your own steps
    // ------------------------------------------------------------------

    private void steps(List<ServerPlayer> in) {
        for (ServerPlayer p : in) {
            Vec3 at = p.position();
            int side = west(at) ? 0 : 1;
            if (!redAt(at) || BossLocks.has(p, NewPowers.SHADE)) continue;
            Walk w = walks.get(side).computeIfAbsent(p.getUUID(), id -> new Walk(p));
            if (w.stopped) continue;
            w.till = at;
            double d = at.distanceTo(w.last);
            // Whoever wasn't anywhere in between left nothing there.
            if (d > STEP * 2.2 && !BossLocks.has(p, NewPowers.REDSHIFT)) { w.last = at; continue; }
            if (d < STEP || w.steps.size() >= STEPS_MOST) continue;
            w.gone += d;
            Vec3 way = at.subtract(w.last);
            w.steps.add(new Steps.Step(w.last, (float) Math.toDegrees(Math.atan2(-way.x, way.z)), (float) w.gone));
            w.last = at;
            changed = true;
            sound(at, SoundEvents.AMETHYST_CLUSTER_STEP, .5F, .6F);
            tell("steps", p);
        }
        long now = run.level.getGameTime();
        for (int i = 0; i < home.size(); i++) {
            Steps s = home.get(i);
            int used = s.used();
            for (int n = 0; n < s.steps().size(); n++) {
                if ((used >> n & 1) != 0) continue;
                Vec3 at = s.at(n, now - s.home());
                if (at == null) { if (s.his()) { used |= 1 << n; lands(run.level.getEntity(s.owner()) instanceof ServerPlayer p ? run.level.damageSources().playerAttack(p) : run.level.damageSources().magic(), STEP_HIM * him.getMaxHealth()); } continue; }
                if (s.his()) continue;
                if (stepOn(in, at)) used |= 1 << n;
            }
            if (used != s.used()) { home.set(i, new Steps(s.owner(), s.steps(), s.till(), s.home(), s.his(), used)); changed = true; }
        }
        if (home.removeIf(s -> now - s.home() > s.lasts() + 2)) changed = true;
    }
    /** Somebody is in the way of one as it comes past {@code at}; one of whoever is several can stand there for them. */
    private boolean stepOn(List<ServerPlayer> in, Vec3 at) {
        for (ServerPlayer p : in) for (LivingEntity body : BossAnswers.bodies(p)) if (flat(body.position(), at) < STEP_WIDE && Math.abs(body.getY() - at.y) < 1.8) {
            body.hurt(him.damageSources().mobAttack(him), STEP_HURT);
            return true;
        }
        for (ServerPlayer p : in) {
            if (flat(p.position(), at) > STEP_WIDE || Math.abs(p.getY() - at.y) > 1.8) continue;
            if (!BossAnswers.spared(p, DODGE)) him.pierces(p, STEP_HURT);
            sound(p.position(), SoundEvents.PLAYER_ATTACK_STRONG, 1, .7F);
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------
    // His blows, hanging
    // ------------------------------------------------------------------

    /** Somewhere over {@code i} of them, or where they are going to be. */
    private Vec3 over(List<ServerPlayer> in, int i) {
        ServerPlayer p = in.get((i + cycle) % in.size());
        Vec3 at = p.position();
        if (i >= in.size()) { Vec3 way = p.getKnownMovement().multiply(1, 0, 1); at = at.add(way.lengthSqr() > .004 ? way.normalize().scale(1.6 + 1.4 * (i / in.size())) : polar(run.level.random.nextDouble() * 6.28, 2.4)); }
        return inside(at, 1);
    }
    /** {@code at} on the floor of the hall, no nearer its walls than {@code by}. */
    private Vec3 inside(Vec3 at, double by) {
        double x0 = run.corner.getX(), z0 = run.corner.getZ();
        return new Vec3(Mth.clamp(at.x, x0 + HALL + by, x0 + (part == 3 ? nose() - 1 : HALL_WAITS - 2)), floor, Mth.clamp(at.z, z0 + MZ - HALF + by, z0 + MZ + HALF - by));
    }
    private void blow(Vec3 mark, boolean weight) {
        int warns = paced(WEIGHT_FALLS);
        HangingBlow b = HangingBlow.over(this, run.level, mark, weight, warns);
        if (b == null) return;
        blows.add(b);
        sound(mark.add(0, 2, 0), weight ? SoundEvents.CHAIN_FALL : SoundEvents.ANVIL_PLACE, 1.4F, weight ? .6F : .5F);
        if (!redAt(mark)) Telegraphs.circle(run.level, mark, TAP, warns + FALLS);
    }
    private void weights() {
        List<ServerPlayer> in = fighters();
        if (in.isEmpty()) return;
        for (int i = 0; i < taps; i++) blow(over(in, i), true);
        taps = 0;
    }
    private void blowsFall(List<ServerPlayer> in) {
        long now = run.level.getGameTime();
        for (HangingBlow b : List.copyOf(blows)) {
            if (b.isRemoved()) { blows.remove(b); continue; }
            if (b.fallsAt() > 0) {
                if (now - b.fallsAt() < FALLS) continue;
                blows.remove(b);
                b.discard();
                sound(b.mark(), SoundEvents.ANVIL_LAND, 1.3F, .55F);
                if (b.sent()) { lands(run.level.damageSources().magic(), SENT_HOME * him.getMaxHealth()); sound(him.position(), SoundEvents.ANVIL_LAND, 1.6F, .8F); continue; }
                CameraShakePayload.sendAround(run.level, b.mark(), 10, .3F, 5);
                strikes(in, b.mark(), TAP, TAP_HURT);
            } else if (redAt(b.mark())) { b.held = true; b.loose = 0; }
            else if (b.held || ++b.loose >= b.warns()) b.falls();
        }
    }
    /** Somebody has broken {@code b} before it came down. */
    void broken(HangingBlow b, ServerPlayer by) { blows.remove(b); tell("broken", null); }
    /** A blow comes down on {@code at}. */
    private void strikes(List<ServerPlayer> in, Vec3 at, double wide, float hurt) {
        for (ServerPlayer p : in) {
            if (flat(p.position(), at) > wide + p.getBbWidth() / 2 || p.getY() > at.y + 2.2 || BossAnswers.spared(p, DODGE)) continue;
            him.strike(p, hurt, true);
            Vec3 away = p.position().subtract(at).multiply(1, 0, 1);
            push(p, (away.lengthSqr() < .01 ? polar(run.level.random.nextDouble() * 6.28, 1) : away.normalize()).scale(.55).add(0, .35, 0));
        }
        for (ServerPlayer p : in) for (LivingEntity body : BossAnswers.bodies(p)) if (flat(body.position(), at) <= wide && Math.abs(body.getY() - at.y) < 2.4) body.hurt(him.damageSources().mobAttack(him), hurt * blows());
    }

    // ------------------------------------------------------------------
    // The 9:14
    // ------------------------------------------------------------------

    private void trains(List<ServerPlayer> in) {
        SignalLever points = Tunnel.lever(run, 2);
        if (light.phase() == PassingPayload.Phase.RUNS) {
            double nose = light.nose() + run.corner.getX();
            caps.removeIf(c -> (light.lit() >> c.line & 1) != 0 && c.at.x > nose && (changed = true));
            light.tick();
            return;
        }
        if (!due) return;
        if (light.phase() == PassingPayload.Phase.QUIET) {
            if (!red[0] || !red[1]) { if (!him.says().any()) due = false; return; }
            turned = stepped = fooled = false;
            if (points != null) points.over(0);
            int lit = part == 1 ? 1 - line : run.level.random.nextInt(2);
            // In the second part both of them sing, and one is lying.
            light.sings(part == 1 ? 1 << lit : 3, 1 << lit, TRAIN_SINGS);
            tell("points", null);
            return;
        }
        // The red broke without it ever clearing: nobody has let it go.
        if (!red[0] || !red[1]) { light.quiet(); due = false; return; }
        if (light.age() < light.sings() - 1) light.tick();
        if (points != null && points.allOver() && !turned) {
            turned = true;
            light.turns(light.lit() == 1 ? 1 : 0);
            sound(run.world(SEAM, FEET, MZ), SoundEvents.ANVIL_USE, 1.6F, .5F);
        }
        if (part == 2 && !stepped && next - clock <= STEPS_ACROSS && clock >= rootedUntil) {
            // Off the middle of the hall at the last moment, on to whichever line he believes.
            stepped = true;
            int safe = light.lit() == 1 ? 1 : 0;
            line = fooled ? 1 - safe : safe;
        }
    }
    /** It has got to somebody. */
    private void arrives(LivingEntity e, int on) {
        if (e == him) { hitByIt(); return; }
        if (e instanceof HangingBlow b) { blows.remove(b); b.discard(); return; }
        if (e instanceof ServerPlayer p) {
            if (BossLocks.has(p, NewPowers.HEAVYWEIGHT) && BossLocks.usedWithin(p, 20) && PlayerEnergyService.drain(p, STOPS_COST)) {
                light.quiet();
                sound(p.position(), SoundEvents.ANVIL_LAND, 2, .4F);
                CameraShakePayload.sendAround(run.level, p.position(), 20, .7F, 12);
                tell("stopped", null);
                return;
            }
            if (BossAnswers.spared(p, DODGE)) return;
            him.strike(p, TRAIN_HURT, true);
        } else e.hurt(run.level.damageSources().magic(), TRAIN_HURT * 4);
        Passing.thrown(e);
    }
    private void hitByIt() {
        if (act == SignalAct.DOWN || busy() && act != SignalAct.OVER) return;
        speaks("That's not the right road. That's not the—");
        lands(run.level.damageSources().magic(), TRAIN_TAKES * him.getMaxHealth(), true);
        if (act == SignalAct.TAKES || act == SignalAct.CRACKS || rescue != null) return;
        down(HIT_BY_IT);
        thrown = 14;
    }
    private void down(int ticks) {
        to(SignalAct.DOWN, ticks, null);
        him.act(SignalAct.DOWN, ticks);
        taps = 0;
        due = false;
        arm(Aspect.NONE);
        sound(him.position(), SoundEvents.ANVIL_LAND, 1.8F, .6F);
        sound(him.position(), SoundEvents.ZOMBIE_VILLAGER_HURT, 1.4F, .5F);
        CameraShakePayload.sendAround(run.level, him.position(), 24, .6F, 10);
        tell("down", null);
    }
    /** More than a tenth of him in one second. */
    private void knocked() {
        if (busy() || rescue != null || part == 3) return;
        float sum = 0;
        for (float[] r : recent) if (clock - r[0] < 20) sum += r[1];
        if (sum > him.getMaxHealth() * KNOCKED) down(SignalGeometry.DOWN);
    }

    // ------------------------------------------------------------------
    // Brass caps on a rail
    // ------------------------------------------------------------------

    private void caps(List<ServerPlayer> in) {
        if (caps.isEmpty()) return;
        for (Cap c : List.copyOf(caps)) {
            if (clock > c.until) { caps.remove(c); changed = true; continue; }
            if (c.lit < 0) {
                if (in.stream().noneMatch(p -> flat(p.position(), c.at) < CAP_NEAR && p.getY() < floor + 1.2)) continue;
                c.lit = clock;
                changed = true;
                Telegraphs.circle(run.level, c.at, CAP, CAP_FUSE);
                tell("caps", null);
            }
            int age = clock - c.lit;
            if (age % 5 == 0 && age < CAP_FUSE) sound(c.at, SoundEvents.NOTE_BLOCK_HAT.value(), 1.4F, 1 + .04F * age);
            if (age < CAP_FUSE) continue;
            caps.remove(c);
            changed = true;
            sound(c.at, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 2, .8F);
            sound(c.at, SoundEvents.GENERIC_EXPLODE.value(), .9F, 1.7F);
            CameraShakePayload.sendAround(run.level, c.at, 12, .3F, 6);
            for (ServerPlayer p : in) {
                if (flat(p.position(), c.at) > CAP || p.getY() > floor + 2 || BossAnswers.spared(p, DODGE)) continue;
                him.strike(p, CAP_HURT, false);
                Vec3 away = p.position().subtract(c.at).multiply(1, 0, 1);
                push(p, (away.lengthSqr() < .01 ? polar(run.level.random.nextDouble() * 6.28, 1) : away.normalize()).scale(.8).add(0, .3, 0));
            }
            // Whatever of theirs was hanging near it isn't any more.
            hung.removeIf(h -> flat(h.from, c.at) < CAP_DROPS || flat(h.drawn.at(), c.at) < CAP_DROPS / 2);
            for (Projectile shot : run.level.getEntitiesOfClass(Projectile.class, AABB.ofSize(c.at, CAP_DROPS * 2, 5, CAP_DROPS * 2))) if (redAt(shot.position())) shot.discard();
        }
    }

    // ------------------------------------------------------------------
    // What he does
    // ------------------------------------------------------------------

    private void to(SignalAct what, int windup, @Nullable Vec3 at) {
        act = what;
        began = clock;
        this.windup = windup;
        if (at != null) mark = at;
        hit.clear();
        him.act(what, windup);
    }
    private void does(List<ServerPlayer> in) {
        int age = age();
        if (thrown > 0) { thrown--; him.move(MoverType.SELF, new Vec3(him.getX() - run.corner.getX() > HALL + 6 ? -.42 * thrown / 14 : 0, 0, 0)); }
        switch (act) {
            case WALK -> idles(in);
            case TAP -> {
                if (age == windup) { blow(mark, false); tapped = clock; }
                if (age >= windup + (part == 3 ? 5 : TAP_ENDS - TAP_LANDS)) to(SignalAct.WALK, 0, null);
            }
            case NECK, KNEE -> rounds(in, age);
            case OVER -> { if (age >= act.length) rests(); }
            case CLIPS -> { if (age == CLIP) clips(); if (age >= act.length) rests(); }
            case DOWN -> { if (age >= windup) rests(); }
            case TAKES -> takes(age);
            case CRACKS -> cracks(age);
            default -> { }
        }
    }
    private void rests() { to(SignalAct.WALK, 0, null); next = Math.max(next, clock + 24); }

    private void idles(List<ServerPlayer> in) {
        if (staged) return;
        walks(in);
        boolean holds = him.says().any();
        // In the red he gets ready.
        if (holds && taps > 0 && part != 2 && red[0] && clock - tapped > 6) {
            int n = TAPS[part == 3 ? 2 : 0] - taps;
            taps--;
            to(SignalAct.TAP, TAP_LANDS, over(in, n));
            turns(mark, 60);
            sound(him.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1, .5F);
            tell("taps", null);
            return;
        }
        if (holds || him.says() == Aspect.CLEAR || clock < 60) return;
        ServerPlayer near = nearest(in);
        if (near != null && flat(near.position(), him.position()) < REACH + .6 && next - clock > 0) {
            had = false;
            turns(near.position(), 180);
            to(SignalAct.NECK, paced(ROUND_TELL), him.position());
            Telegraphs.circle(run.level, him.position(), REACH, windup + ROUND / 2);
            sound(him.position(), SoundEvents.CHAIN_PLACE, 1.6F, .5F);
            tell("neck", null);
            next = clock + 12;
            return;
        }
        if (part > 1 && caps.isEmpty() && capsAt > 0 && clock >= capsAt) { capsAt = 0; to(SignalAct.CLIPS, 0, null); }
    }
    private @Nullable ServerPlayer nearest(List<ServerPlayer> in) { return in.stream().min(Comparator.comparingDouble(p -> flat(p.position(), him.position()))).orElse(null); }

    private void walks(List<ServerPlayer> in) {
        if (clock < rootedUntil) return;
        double x = him.getX() - run.corner.getX(), z = him.getZ() - run.corner.getZ();
        ServerPlayer near = nearest(in);
        if (near == null) return;
        if (part == 1) {
            // Along his own line, and over to it first. With a train due he stays on it.
            double goal = lineZ(line), to = Mth.clamp(near.getX() - run.corner.getX(), HALL + 7, HALL_WAITS - 6);
            if (Math.abs(z - goal) > .3) walks(new Vec3(x, 0, goal), WALKS[0], 8);
            else if (Math.abs(x - to) > 3.4) walks(new Vec3(to, 0, goal), WALKS[0], 6);
            else turns(near.position(), 5);
            if (him.says() == Aspect.NONE && clock % 34 == 0) sound(him.position(), SoundEvents.COPPER_HIT, .8F, .7F);
        } else if (part == 2) {
            // Between the halves, looking south, with a hand over each; and in the middle of the hall while a train is due.
            boolean all = him.says() == Aspect.RED || him.says() == Aspect.CLEAR;
            Vec3 to = !all ? new Vec3(MIDDLE.x, 0, MIDDLE.z) : stepped ? new Vec3(SEAM, 0, lineZ(line)) : new Vec3(SEAM, 0, MZ);
            if (Math.hypot(x - to.x, z - to.z) > .25) walks(to, all && stepped ? HURRIES : WALKS[1] * 1.5, 14);
            else him.face(approach(him.getYRot(), 0, 10));
        } else {
            Vec3 to = new Vec3(nose() - 6, 0, MZ);
            if (Math.hypot(x - to.x, z - to.z) > .4) walks(to, WALKS[2], 5); else turns(near.position(), 3);
        }
    }
    private void walks(Vec3 to, double step, float most) {
        Vec3 at = run.world(to.x, FEET, to.z), way = at.subtract(him.position()).multiply(1, 0, 1);
        turns(at, most);
        double d = way.length();
        if (d > 1e-3) him.move(MoverType.SELF, way.scale(Math.min(step, d) / d));
    }
    private static float approach(float from, float to, float most) { return from + Mth.clamp(Mth.wrapDegrees(to - from), -most, most); }
    private void turns(Vec3 at, float most) { him.face(approach(him.getYRot(), com.jayptucker.heroesevolved.keeper.KeeperGeometry.yaw(angle(him.position(), at)), most)); }

    // ---- neck and knee

    private void rounds(List<ServerPlayer> in, int age) {
        boolean low = act == SignalAct.KNEE;
        if (age == windup) { swept = armAngle(); sound(him.position(), SoundEvents.TRIDENT_RIPTIDE_2.value(), 1.4F, low ? .7F : .5F); }
        if (age > windup && age <= windup + ROUND) {
            double now = armAngle(), went = wrap(now - swept);
            for (ServerPlayer p : in) {
                double r = flat(p.position(), him.position()), off = wrap(angle(him.position(), p.position()) - swept);
                if (hit.contains(p.getUUID()) || r > REACH + p.getBbWidth() / 2 || r < .5 || off * went < 0 && Math.abs(off) > .12 || Math.abs(off) > Math.abs(went) + .12) continue;
                double feet = p.getY() - floor;
                if (low ? feet > KNEE_CLEARS : feet + p.getBbHeight() < NECK_AT || feet > NECK_AT + .4) continue;
                hit.add(p.getUUID());
                had = true;
                if (BossAnswers.spared(p, DODGE)) continue;
                him.strike(p, ROUND_HURT, false);
                push(p, p.position().subtract(him.position()).multiply(1, 0, 1).normalize().scale(.9).add(0, .36, 0));
                sound(p.position(), SoundEvents.TRIDENT_HIT, 1.2F, .6F);
            }
            swept = now;
        }
        if (age < windup + ROUND) return;
        // The other way, and low: always in that order, so that whoever has seen it once knows.
        if (!low && in.stream().anyMatch(p -> flat(p.position(), him.position()) < REACH + 2)) {
            to(SignalAct.KNEE, paced(ROUND_TELL), him.position());
            Telegraphs.circle(run.level, him.position(), REACH, windup + ROUND / 2);
            sound(him.position(), SoundEvents.CHAIN_PLACE, 1.6F, .7F);
            tell("knee", null);
        } else if (low && !had) { to(SignalAct.OVER, 0, null); sound(him.position(), SoundEvents.ANVIL_FALL, 1, .6F); tell("over", null); }
        else rests();
    }
    /** Which way the end of his arm is from him now, as the drawing has it. */
    private double armAngle() {
        double[] p = him.pose(0).is;
        double front = p[SignalPose.FRONT];
        Vec3 way = new Vec3(-Math.cos(front), 0, Math.sin(front)).yRot((float) Math.toRadians(-him.facing(0)));
        return Math.atan2(way.z, way.x);
    }

    // ---- three brass caps

    private void clips() {
        int on = him.getZ() - run.corner.getZ() < MZ ? 0 : 1;
        double x = Mth.clamp(him.getX() - run.corner.getX(), HALL + 6, HALL_WAITS - 8), z = lineZ(on) + (on == 0 ? RAIL : -RAIL);
        for (int i = 0; i < CAPS; i++) caps.add(new Cap(run.world(x + (i - 1) * 3.2, FEET, z), on, clock + CAP_LIVES));
        changed = true;
        sound(him.position(), SoundEvents.IRON_TRAPDOOR_CLOSE, 1.4F, 1.6F);
    }

    // ---- changing over

    /** Everything that hangs is let go of, and nobody feels any of it. */
    private void letGo() {
        for (HangingBlow b : blows) b.discard();
        blows.clear();
        hung.clear();
        home.clear();
        walks.forEach(Map::clear);
        caps.clear();
        taps = 0;
        due = turned = stepped = false;
        light.quiet();
        rustedUntil = rootedUntil = lockedUntil = 0;
        him.rust(0);
        changed = true;
    }
    private void nextPart() {
        letGo();
        arm(Aspect.NONE);
        cycle = 0;
        capsAt = 0;
        if (part == 1) { to(SignalAct.TAKES, 0, null); speaks("Both roads, then."); }
        else if (part == 2) { part = 3; him.part(3); to(SignalAct.CRACKS, 0, null); }
        else kneels();
    }
    private void takes(int age) {
        him.face(approach(him.getYRot(), 0, 12));
        if (age == 13) sound(him.position(), SoundEvents.ANVIL_LAND, 1.4F, .8F);
        if (age == TAKES_IT) sound(him.position().add(0, 4, 0), SoundEvents.CHAIN_BREAK, 2, .5F);
        if (age == SETS_IT) {
            part = 2;
            him.part(2);
            sound(him.position(), SoundEvents.ANVIL_USE, 1.8F, .6F);
            CameraShakePayload.sendAround(run.level, him.position(), 24, .4F, 8);
            say("signalman.part.2");
        }
        if (age >= TAKEN) { to(SignalAct.WALK, 0, null); next = clock + 6; }
    }
    private void cracks(int age) {
        if (age == 12) { sound(him.position(), SoundEvents.GLASS_BREAK, 2, .5F); sound(him.position(), SoundEvents.AMETHYST_BLOCK_BREAK, 2, .5F); }
        if (age == 24) { sound(him.position(), SoundEvents.ANVIL_LAND, 1.6F, .7F); CameraShakePayload.sendAround(run.level, him.position(), 24, .4F, 8); }
        if (age == 30) speaks("Leave it lit. Please leave it lit.");
        if (age < SignalGeometry.CRACKS) return;
        say("signalman.part.3");
        dips = 0;
        dipUntil = next = clock + 6;
        to(SignalAct.WALK, 0, null);
    }
    /** There is nothing left of him but the arm. */
    private void kneels() {
        him.setHealth(1);
        light.quiet();
        Speech.cut(fighters());
        bar.setName(Component.translatable("dungeon.heroesevolved.tunnel.signalman.bar.holds"));
        rescue = new Rescue(this);
    }

    // ------------------------------------------------------------------
    // What each of them can do about it
    // ------------------------------------------------------------------

    private static boolean aims(ServerPlayer p, Vec3 at, double within) {
        Vec3 to = at.subtract(p.getEyePosition());
        return to.length() < BossLocks.AIM_RANGE && to.normalize().dot(p.getLookAngle()) > Math.cos(within);
    }
    private void powers(List<ServerPlayer> in) {
        for (ServerPlayer p : in) {
            if (!BossLocks.usedWithin(p, 1)) continue;
            if (BossLocks.has(p, NewPowers.WORLDWALKING)) for (HangingBlow b : blows) if (!b.sent() && b.fallsAt() == 0 && flat(b.mark(), p.position()) < 3) {
                b.send();
                sound(b.mark(), SoundEvents.ENDERMAN_TELEPORT, 1, .7F);
                tell("sent", null);
                break;
            }
            SignalLever points = Tunnel.lever(run, 2);
            if (BossLocks.has(p, NewPowers.AURORA) && points != null && light.phase() == PassingPayload.Phase.SINGS && !turned && (aims(p, points.aimPoint(), .3) || aims(p, run.world(HALL_WAITS - 4, FEET + 1.5, MZ), .35))) { points.takes(60, 1); tell("rails", null); }
            if (BossLocks.has(p, NewPowers.MIRAGE) && light.phase() == PassingPayload.Phase.SINGS && !fooled && !BossAnswers.lies(p).isEmpty()) {
                fooled = true;
                if (part == 1) line = light.lit() == 1 ? 0 : 1;
                tell("fooled", null);
            }
            if (aims(p, him.position().add(0, 2, 0), .22)) answers(p);
        }
    }
    /** Rust and roots, on him. */
    private void answers(ServerPlayer p) {
        ResourceLocation power = BossLocks.has(p, NewPowers.ENTROPY) ? NewPowers.ENTROPY : BossLocks.has(p, NewPowers.OVERGROWTH) ? NewPowers.OVERGROWTH : null;
        if (power == null || busy() || rescue != null || clock < again.getOrDefault(power, 0)) return;
        if (part == 3) {
            if (him.says() != Aspect.RED) return;
            lockedUntil = clock + LOCKED;
            tell("locked", null);
        } else if (power.equals(NewPowers.ENTROPY)) {
            // Half way up it means nothing.
            if (!him.says().any()) return;
            rustedUntil = clock + LOCKED;
            him.rust(1);
            taps = 0;
            arm(Aspect.NONE);
            tell("rusted", null);
        } else {
            rootedUntil = clock + LOCKED;
            tell("rooted", null);
        }
        again.put(power, clock + POWER_AGAIN);
        sound(him.position(), power.equals(NewPowers.ENTROPY) ? SoundEvents.GRINDSTONE_USE : SoundEvents.ROOTED_DIRT_PLACE, 1.8F, .5F);
    }

    // ------------------------------------------------------------------
    // What is done to him
    // ------------------------------------------------------------------

    boolean hurt(DamageSource source, float amount) {
        if (rescue != null) return false;
        if (BossGear.unstoppable(source)) { part = 3; him.part(3); nextPart(); return true; }
        if (act == SignalAct.TAKES || act == SignalAct.CRACKS || clock < 20) return false;
        if (source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.DROWN) || source.is(DamageTypes.CRAMMING) || source.is(DamageTypes.FLY_INTO_WALL)
                || source.is(DamageTypeTags.IS_FIRE) && source.getEntity() == null) return false;
        Entity by = source.getEntity();
        if (by instanceof Player && !run.box(room).inflate(1).contains(by.position())) return false;
        boolean plain = BossLocks.plain(source);
        if (by instanceof ServerPlayer p && !plain) answers(p);
        amount *= act.open * (plain ? PLAIN : 1);
        if (!(by instanceof Player) && !(by instanceof CompanionEntity)) amount = Math.min(amount, NON_PLAYER_CAP);
        if (plain) gear.plainBlow(clock, amount, him.getMaxHealth() * SECOND_CAP);
        float cap = gear.cap(source) * (act == SignalAct.DOWN ? BARE : 1);
        amount = Math.min(amount, Math.max(HIT_FLOOR * cap, him.getMaxHealth() * HIT_CAP * cap));
        if (part == 3) steady -= HITS_COST;
        // On red it doesn't arrive.
        Vec3 from = by == null ? him.position() : by.position();
        if (redAt(from) || redAt(him.position()) && !day(from)) {
            if (hung.size() >= HUNG_MOST) return true;
            Vec3 way = him.position().subtract(from).multiply(1, 0, 1);
            way = way.lengthSqr() < .01 ? polar(run.level.random.nextDouble() * 6.28, 1) : way.normalize();
            Vec3 across = new Vec3(-way.z, 0, way.x);
            Vec3 at = him.position().subtract(way.scale(1.15 + .5 * run.level.random.nextDouble())).add(across.scale(run.level.random.nextDouble() - .5)).add(0, .9 + 1.7 * run.level.random.nextDouble(), 0);
            hung.add(new Hung(source, amount, redAt(from) ? west(from) : west(him.position()), from, new HungPayload.Hit(at, way, Mth.clamp(amount / 14, .35F, 1.6F))));
            changed = true;
            lastHurt = clock;
            sound(at, SoundEvents.AMETHYST_BLOCK_HIT, 1.4F, .6F + .05F * Math.min(20, hung.size()));
            tell("held", null);
            return true;
        }
        return lands(source, amount);
    }
    private boolean lands(DamageSource source, float amount) { return lands(source, amount, false); }
    /** It gets to him: as much of it as one second may take off him, five times that while what hung in the red comes in, and all of it for the train. */
    private boolean lands(DamageSource source, float amount, boolean all) {
        if (act == SignalAct.TAKES || act == SignalAct.CRACKS || rescue != null || amount <= 0) return false;
        float max = him.getMaxHealth();
        while (!recent.isEmpty() && clock - recent.peekFirst()[0] >= 20) recent.removeFirst();
        if (!all) {
            float cap = gear.cap(source) * (act == SignalAct.DOWN ? BARE : 1) * (clock < landing ? OWED : 1), sum = 0;
            for (float[] r : recent) sum += r[1];
            if (!recent.isEmpty() || clock < landing) amount = Math.min(amount, max * SECOND_CAP * cap - sum);
            if (amount <= 0) return false;
            recent.addLast(new float[] {clock, amount});
        }
        lastHurt = clock;
        float gate = part == 1 ? max * PART_TWO : part == 2 ? max * PART_THREE : 1;
        amount = Math.min(amount, him.getHealth() - gate);
        if (amount > 0 && !him.take(source, amount)) return false;
        if (him.getHealth() <= gate + .5F) nextPart();
        return true;
    }

    /** Who has beaten him: everyone in here as he goes, and whoever fought him and is about. */
    List<ServerPlayer> winners() {
        List<ServerPlayer> out = new ArrayList<>(run.fighters(room));
        for (UUID id : run.fought())
            if (run.level.getEntity(id) instanceof ServerPlayer p && !out.contains(p) && p.isAlive() && !p.isSpectator() && p.distanceToSqr(him) < 128 * 128) out.add(p);
        return out;
    }

    // ------------------------------------------------------------------
    // Small things
    // ------------------------------------------------------------------

    @Override public void stop() {
        super.stop();
        LIVE.remove(this);
        letGo();
        bar.removeAllPlayers();
        red[0] = red[1] = false;
        ProjectileTimeService.releaseInactive();
        tellHung();
        if (rescue != null) rescue.stop();
        if (beat != null && !over) NineFifteen.stop();
        if (!him.isRemoved()) him.discard();
        if (!over) Tunnel.train(run, TrainPayload.FIRST);
    }
    private void bars(List<ServerPlayer> in) {
        bar.setProgress(rescue != null ? rescue.left() : Mth.clamp(him.getHealth() / him.getMaxHealth(), 0, 1));
        for (ServerPlayer p : List.copyOf(bar.getPlayers())) if (!in.contains(p) && (rescue == null || !rescue.runs(p))) bar.removePlayer(p);
        for (ServerPlayer p : in) bar.addPlayer(p);
    }
    /** What hangs, to everybody near. */
    void tellHung() {
        changed = false;
        List<Steps> steps = new ArrayList<>(home);
        for (int side = 0; side < 2; side++) for (Walk w : walks.get(side).values()) if (!w.steps.isEmpty()) steps.add(new Steps(w.whose.getId(), List.copyOf(w.steps), w.till, -1, BossLocks.has(w.whose, NewPowers.REDSHIFT), 0));
        long shift = run.level.getGameTime() - clock;
        HungPayload now = new HungPayload(steps, hung.stream().map(Hung::drawn).toList(), caps.stream().map(c -> new HungPayload.Cap(c.at, c.lit < 0 ? -1 : c.lit + shift)).toList(), rescue == null ? List.of() : rescue.carried());
        float owes = 0;
        for (Hung h : hung) owes += h.amount;
        him.owed(Math.min(owes, him.getMaxHealth() * SECOND_CAP * OWED) / him.getMaxHealth());
        Vec3 middle = run.world(SEAM, FEET, MZ);
        for (ServerPlayer p : run.level.players()) if (p.distanceToSqr(middle) < 120 * 120) PacketDistributor.sendToPlayer(p, now);
    }
    static void push(ServerPlayer p, Vec3 v) { p.setDeltaMovement(v); p.hurtMarked = true; }
    void sound(Vec3 at, SoundEvent s, float volume, float pitch) { run.level.playSound(null, at.x, at.y, at.z, s, SoundSource.HOSTILE, volume, pitch); }
    void speaks(String line) {
        if (!told.add(line)) return;
        for (ServerPlayer p : fighters()) Speech.voice(p, Component.translatable("entity.heroesevolved.signalman").withStyle(c -> c.withColor(COLOUR)), VOICE, Component.literal(line), false);
    }
    /** Once in a fight, to everybody in here or to {@code only}. */
    void tell(String key, @Nullable ServerPlayer only) {
        if (!told.add(only == null ? key : key + only.getUUID())) return;
        if (only == null) say("signalman." + key);
        else only.displayClientMessage(Component.translatable("dungeon.heroesevolved.tunnel.signalman." + key).withStyle(ChatFormatting.AQUA), true);
    }
    void says(String key) { say("signalman." + key); }
    Run run() { return run; }
    /** Out of the dark, for whoever is holding him up. */
    void comes(int most) {
        if (standing() >= most) return;
        List<BlockPos> at = run.marked("spawn:hall");
        spawn(at.get(run.level.random.nextInt(at.size())), com.jayptucker.heroesevolved.dungeon.EndbornEntity.Kind.STRIDER, false);
    }
    int more() { return extra(); }
    void stopFoes() { super.stop(); }
    void act(SignalAct what) { to(what, 0, null); }
    void armTo(Aspect to) { arm(to); }

    @Override public String describe() {
        return String.format(Locale.ROOT, "The Signalman, part %d of 3: %.0f of %.0f health, %s, his arm says %s, %d of your blows hanging and %d of his%s, %d fighting him, rematch tier %d. %s", part, him.getHealth(), him.getMaxHealth(),
                act.name().toLowerCase(Locale.ROOT), him.says().name().toLowerCase(Locale.ROOT), hung.size(), blows.size(), part == 3 ? ", " + dips + " dips" : "", fighters().size(), tier, rescue != null ? rescue.describe() : gear.describe(fighters()));
    }

    // ------------------------------------------------------------------
    // For the console, tests and previews
    // ------------------------------------------------------------------

    /** The fight going on in that hall, or null. */
    public static @Nullable SignalFight of(@Nullable Run run) { return run != null && run.fight() instanceof SignalFight f ? f : null; }
    /** He thinks of nothing by himself: only what {@link #cast} and {@link #says} start. */
    public void stage(boolean now) { staged = now; }
    /** Past the moment he begins in. */
    public void wakes() { if (clock < 70) clock = 70; next = clock; }
    public boolean redNow(boolean west) { return red[west ? 0 : 1]; }
    public int hanging() { return hung.size(); }
    /** What a blow counts for against him now. */
    public float hurtFactor() { return act.open; }
    public List<Steps> goingHome() { return List.copyOf(home); }
    /** How many images of {@code p}'s are hanging. */
    public int left(ServerPlayer p) { int n = 0; for (var w : walks) if (w.get(p.getUUID()) instanceof Walk walk) n += walk.steps.size(); return n; }
    /** He is at that place in the blueprint, turned that way, at nothing, and nothing hangs. */
    public void stands(double x, double z, float yaw) {
        letGo();
        Vec3 at = run.world(x, FEET, z);
        him.teleportTo(at.x, at.y, at.z);
        him.face(yaw);
        to(SignalAct.WALK, 0, null);
    }
    public void says(Aspect now) { arm(now); }
    /** The 9:14 is due on the next red (staged: say red after). */
    public void trainDue(int on) { due = true; line = 1 - on; }
    /** On to his next part. */
    public void onward() {
        if (act == SignalAct.TAKES || act == SignalAct.CRACKS || rescue != null) return;
        him.setHealth(part == 1 ? him.getMaxHealth() * PART_TWO : part == 2 ? him.getMaxHealth() * PART_THREE : 1);
        nextPart();
    }
    /** He starts {@code what} now, at {@code p}: whether he can. */
    public boolean cast(SignalAct what, ServerPlayer p) {
        if (act == SignalAct.TAKES || act == SignalAct.CRACKS || rescue != null || !fighters().contains(p)) return false;
        switch (what) {
            case TAP -> { if (part == 2) return false; to(what, TAP_LANDS, inside(p.position(), 1)); }
            case NECK, KNEE -> { had = false; turns(p.position(), 180); to(what, ROUND_TELL, him.position()); }
            case CLIPS, OVER -> to(what, 0, null);
            case DOWN -> down(SignalGeometry.DOWN);
            default -> { return false; }
        }
        return true;
    }
    /** A counterweight over {@code p}. */
    public void drops(ServerPlayer p) { blow(inside(p.position(), 1), true); }
    /** His arm dips now. */
    public boolean dipsNow() { if (part != 3 || him.says() != Aspect.RED) return false; dip(); return true; }
}

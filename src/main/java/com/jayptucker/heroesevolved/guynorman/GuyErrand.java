package com.jayptucker.heroesevolved.guynorman;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.UUID;

/**
 * Guynorman on the one night he isn't out to fight anybody (docs/guynorman.md, "The night he comes to town"): he goes up a street from door
 * to door, knocks three times and asks whether she is in. Whoever is in there with him asking is pulled out to be looked at. Where nobody is, he
 * is sorry to have troubled them, and shuts the door. Whoever hits him has all of him, for a while, until he remembers what he was doing; and
 * a bell has him at once, because what he is waiting for is six o'clock.
 * <p>
 * It is the head of a {@link GuyFight}: the arm, its blades and its split are the fight's own, but he can't be beaten in it ({@link GuyFight#lose}).
 * Whose doors they are, what is said and what becomes of a door is the {@link Night}'s.
 */
public final class GuyErrand {
    /** A door he goes to: the middle of its sill, and the way out of it. At a {@code safe} one there is somebody he believes. */
    public record Call(Vec3 sill, Vec3 out, boolean safe) {
        /** Where he stands to knock at it. */
        public Vec3 stands() { return sill.add(out.scale(GuyGeometry.DOORSTEP)); }
    }

    /** Who the town is to him. */
    public interface Night {
        /** The places he walks by from {@code from} to {@code to}, that one last. */
        List<Vec3> way(Vec3 from, Vec3 to);
        void says(Said what);
        /** How long that stays up, in ticks. */
        int lasts(Said what);
        /** Somebody behind a safe door answers him. */
        void answers(int door);
        void swings(int door, boolean open);
        void breaks(int door);
        /** Whoever is in there still, the nearest to the door first. */
        List<LivingEntity> inside(int door);
        /** He has put {@code who} down again. */
        void letGo(LivingEntity who);
        /** Whoever has him counting, or null: nobody rings. */
        @Nullable ServerPlayer rings();
        /** How many strokes he has counted. */
        int strokes();
        /** {@code p} would have died of him, and is somewhere safe now. */
        void carried(ServerPlayer p);
    }
    /** What he says on his round. */
    public enum Said { ASKS, SORRY, NOT_MINE, WHERE_WAS_I }

    /** How long after his question he waits for an answer. */
    static final int WAITS = 50;
    /** Whoever hits him has him for so long after the last blow, for this long at the most, and then not again for a while. */
    static final int MINDS = 120, MINDS_MOST = 360, FORGETS = 200;
    /** Blocks a tick: along the street, and when a bell rings, faster with each stroke of it. */
    static final double WALKS = .15, COMES = .2, FASTER = .02;

    private final GuyFight f;
    private final Night night;
    private final List<Call> calls;
    /** The door he is at or on his way to. */
    private int door;
    private Deque<Vec3> way = new ArrayDeque<>();
    /** Where {@link #way} goes, and how long he has got nowhere on it. */
    private @Nullable Vec3 to;
    private int stuck, through;
    private @Nullable UUID angry;
    private int struck = -10_000, since = -10_000, forgets = -10_000;
    private @Nullable LivingEntity has;
    private boolean asked;
    /** How many doors he has been to. */
    private int been;

    GuyErrand(GuyFight f, List<Call> calls, int first, Night night) {
        this.f = f;
        this.calls = List.copyOf(calls);
        this.night = night;
        door = first;
    }

    public int door() { return door; }
    public int been() { return been; }
    /** Whether he is at a door now, and not on his way. */
    public boolean asks() { return f.act == GuyAct.KNOCK || f.act == GuyAct.ASK || f.act == GuyAct.SORRY || f.act == GuyAct.REACH; }
    Night night() { return night; }

    // ------------------------------------------------------------------
    // What next
    // ------------------------------------------------------------------

    /** He is standing there with nothing going on. */
    void thinks(List<ServerPlayer> in) {
        if (f.rest > 0) f.rest--;
        ServerPlayer rings = night.rings();
        if (rings != null) { comes(rings); return; }
        ServerPlayer hits = minds(in);
        if (hits != null) { keeps(hits); return; }
        if (angry != null) { angry = null; to = null; if (f.clock - forgets > 600) { forgets = f.clock; night.says(Said.WHERE_WAS_I); } }
        if (f.rest > 0) return;
        Call call = calls.get(door);
        if (!goes(call.stands(), WALKS)) return;
        f.turns(call.sill(), 8);
        if (f.off(call.sill()) > 3) return;
        asked = false;
        f.to(GuyAct.KNOCK, GuyGeometry.KNOCKS[0], null);
    }

    /** {@code by} has hit him. He leaves whatever door he was at. */
    void struck(ServerPlayer by) {
        if (f.clock < since + MINDS_MOST + FORGETS && f.clock >= since + MINDS_MOST) return;
        if (f.clock - since >= MINDS_MOST + FORGETS || angry == null) since = f.clock;
        angry = by.getUUID();
        struck = f.clock;
        if (f.act == GuyAct.KNOCK || f.act == GuyAct.ASK) f.to(GuyAct.STAND, 0, null);
    }
    private @Nullable ServerPlayer minds(List<ServerPlayer> in) {
        if (angry == null || f.clock - struck > MINDS || f.clock - since > MINDS_MOST) return null;
        for (ServerPlayer p : in) if (p.getUUID().equals(angry) && !p.isCreative()) return p;
        return null;
    }
    /** As in his fight, with whoever it is; and he doesn't follow them out of sight of the street. */
    private void keeps(ServerPlayer p) {
        f.turns(p.position(), 6);
        to = null;
        if (f.rest > 0) return;
        GuyAct next = GuyMoves.choose(f, p);
        if (next != null) { GuyMoves.begin(f, next, p); return; }
        double far = GuyGeometry.flat(p.position(), f.him.position());
        if (far > 3.4) steps(p.position(), Math.min(GuyGeometry.WALKS[0], far - 3.4));
    }

    /** Somebody rings, and it isn't six yet. He is on his way, and whatever he can throw is there before him. */
    private void comes(ServerPlayer p) {
        Vec3 at = p.position();
        double far = GuyGeometry.flat(at, f.him.position());
        if (far < 5.5 || f.off(at) > 90 && far < 9) {
            f.turns(at, 9);
            if (f.rest > 0) return;
            if (far < GuyGeometry.SLAM_NEAR - .3 && GuyMoves.ready(f, GuyAct.SHOVE, 70)) { GuyMoves.begin(f, GuyAct.SHOVE, p); return; }
            if (f.off(at) < 25) { GuyMoves.begin(f, GuyAct.SLAM, p); return; }
        } else if (far > 13 && far < 60 && f.rest <= 0 && GuyMoves.ready(f, GuyAct.HURL, 170)) {
            f.turns(at, 12);
            if (f.off(at) < 25) GuyMoves.begin(f, GuyAct.HURL, p);
            return;
        }
        if (far > 3.4) goes(at, COMES + FASTER * night.strokes());
    }

    // ------------------------------------------------------------------
    // On his feet
    // ------------------------------------------------------------------

    /** One step of his way to {@code goal}; true once he is there. */
    private boolean goes(Vec3 goal, double step) {
        if (to == null || to.distanceToSqr(goal) > 4) { to = goal; way = new ArrayDeque<>(night.way(f.him.position(), goal)); stuck = 0; }
        while (!way.isEmpty() && GuyGeometry.flat(way.peek(), f.him.position()) < (way.size() == 1 ? .2 : 1.2)) way.poll();
        if (way.isEmpty()) return true;
        Vec3 next = way.peek();
        f.turns(next, 9);
        if (f.off(next) < 70) steps(next, Math.min(step, GuyGeometry.flat(next, f.him.position())));
        return false;
    }
    /** A step, past whatever stands in it: nothing in a street holds him up for long. */
    private void steps(Vec3 next, double step) {
        GuyEntity him = f.him;
        Vec3 was = him.position(), by = GuyFight.flat(next.subtract(was), Vec3.ZERO).scale(step);
        if (through > 0) {
            through--;
            Vec3 on = f.ground(was.add(by));
            him.setPos(was.x + by.x, Math.abs(on.y - was.y) < 1.2 ? on.y : was.y, was.z + by.z);
            return;
        }
        him.move(MoverType.SELF, by);
        stuck = GuyGeometry.flat(him.position(), was) < step * .35 ? stuck + 1 : 0;
        if (stuck > 8) { stuck = 0; through = 24; }
    }

    // ------------------------------------------------------------------
    // At a door
    // ------------------------------------------------------------------

    /** Whether what he is in the middle of is the errand's, which knows how long it lasts. */
    boolean runs(GuyAct act) { return act.ordinal() >= GuyAct.KNOCK.ordinal(); }

    void tick(GuyAct act, int age) {
        Call call = calls.get(door);
        if (act != GuyAct.HEARS && age == 0) f.him.face(GuyFight.yaw(f.him.position(), call.sill()));
        switch (act) {
            case KNOCK -> {
                for (int at : GuyGeometry.KNOCKS) if (age == at) f.sound(call.sill().add(0, 1.6, 0), SoundEvents.WOOD_HIT, 2.4F, .7F);
                if (age >= act.length) f.to(GuyAct.ASK, GuyGeometry.BENDS, null);
            }
            case ASK -> {
                int asks = GuyGeometry.BENDS + 2, waits = asks + night.lasts(Said.ASKS) + WAITS;
                if (age == GuyGeometry.BENDS - 6) night.swings(door, true);
                if (age == asks) night.says(Said.ASKS);
                if (call.safe() && !asked && age == asks + night.lasts(Said.ASKS) + 4) { asked = true; night.answers(door); }
                if (age >= waits + (call.safe() ? 40 : 0)) {
                    has = call.safe() ? null : night.inside(door).stream().findFirst().orElse(null);
                    if (has == null) f.to(GuyAct.SORRY, GuyGeometry.SHUTS, null); else f.to(GuyAct.REACH, GuyGeometry.REACHES, null);
                }
            }
            case SORRY -> {
                if (age == 2) night.says(Said.SORRY);
                if (age == GuyGeometry.SHUTS) night.swings(door, false);
                if (age >= act.length + 6) done();
            }
            case REACH -> {
                if (age == GuyGeometry.REACHES) night.breaks(door);
                if (age >= GuyGeometry.HAS && age < GuyGeometry.LETS) pulls(call, age);
                if (age == GuyGeometry.LETS && has != null && has.isAlive()) {
                    puts(has, f.ground(call.stands().add(call.out().yRot(-1.2F).scale(3.1))));
                    if (has instanceof ServerPlayer p) f.hit(p, GuyGeometry.PULLS_HURT, false);
                    night.letGo(has);
                }
                if (age == GuyGeometry.LETS + 6 && has != null) night.says(Said.NOT_MINE);
                if (age >= act.length + 30) done();
            }
            case HEARS -> { if (age >= act.length) f.rests(); }
            default -> f.rests();
        }
    }
    /** Out through the doorway, in the arm. */
    private void pulls(Call call, int age) {
        if (has == null || !has.isAlive() || has.distanceToSqr(call.sill()) > 14 * 14) { has = null; return; }
        double k = GuyGeometry.smooth(GuyGeometry.HAS, GuyGeometry.LETS, age);
        Vec3 from = call.sill().subtract(call.out().scale(1.4)), out = call.stands().add(call.out().yRot(-1.2F).scale(3.1));
        puts(has, new Vec3(from.x + (out.x - from.x) * k, from.y + 1.9 * Math.sin(k * Math.PI) + (out.y - from.y) * k, from.z + (out.z - from.z) * k));
    }
    private static void puts(LivingEntity who, Vec3 at) {
        if (who.isSleeping()) who.stopSleeping();
        who.stopRiding();
        who.teleportTo(at.x, at.y, at.z);
        who.setDeltaMovement(Vec3.ZERO);
        who.fallDistance = 0;
    }
    /** Something else has him in the middle of it: whoever he had is out of his hand. */
    void lets() {
        if (has == null) return;
        LivingEntity who = has;
        has = null;
        if (who.isAlive() && f.age() >= GuyGeometry.HAS) { who.fallDistance = 0; night.letGo(who); }
    }
    private void done() {
        has = null;
        been++;
        door = (door + 1) % calls.size();
        to = null;
        f.rest = 14;
        f.to(GuyAct.STAND, 0, null);
    }

    /** The bell. The first stroke stops him wherever he is; after that he only comes faster. */
    public void hears() {
        to = null;
        if (f.stage != GuyFight.Stage.FIGHT || f.act != GuyAct.STAND && f.act != GuyAct.KNOCK && f.act != GuyAct.ASK) return;
        if (night.strokes() <= 1) f.to(GuyAct.HEARS, GuyGeometry.COUNTS, null);
        else if (f.act != GuyAct.STAND) f.to(GuyAct.STAND, 0, null);
    }
}

package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.motion.BodyPose;
import com.jayptucker.heroesevolved.motion.BodyRig;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.HangingCutsPayload;
import com.jayptucker.heroesevolved.shapeshift.ShapeDecoy;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.sword.Katana;
import com.jayptucker.heroesevolved.sword.KatanaMotion;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What Hiro's sword does in the hand of whoever owns Space-Time ({@link HiroSword}): a cut stays where it was made until the sword
 * is put away. It costs a second off the {@link Dial}, hangs for {@link #KEEPS} ticks where everyone can see it, and touches nobody.
 * Changing to another slot, or crouching and standing still, slides the sword home; at the click ({@link KatanaMotion#HOME}) every
 * cut hanging happens again, together, to whoever is standing in it by then. A cut that finds somebody brings its second home.
 *
 * <p>A cut is geometry, never an entity: a strip of the blade's own path, worked out here from {@link KatanaMotion} on the same bent
 * body the client draws ({@link BodyRig}), sent once and drawn from those points, so what is seen hanging is what is asked.
 */
public final class HangingCuts {
    public static final int KEEPS = 240, REMEMBERED = 600, MOST = 16;
    /** The first cuts one foe feels in full, and the share of each after them. */
    public static final int FULL = 4;
    public static final double AFTER = .25;
    /** How far a cut reaches past the blade drawn, from the shoulder: a sword's own blow lands well past its point. */
    private static final double REACH = 1.35;
    private static final int SAMPLES = 14, FINE = 48, STILL = 12;
    /** How far in front of the shoulder the edge is before it is cutting anything. */
    private static final double FRONT = .15;
    public static final int LANDS = (int) Math.ceil(KatanaMotion.HOME);
    /** Up the blade from the fist, in model pixels: where a cut's line starts, and its point. */
    private static final float INNER = 9, TIP = 20;

    /** Where a cut came from, for how it is drawn: a swing, the way of a fold, a ring, the spot left in a trade. */
    public enum Kind { SWING, FOLD, ROUND, STAND }

    /** One cut in the air: its near and far edges, point by point along the way the blade went. {@code paid}: a second went into it, which comes home if it lands. */
    public record Cut(int id, Kind kind, List<Vec3> inner, List<Vec3> tip, ServerLevel level, float damage, boolean paid, long made) {}
    private record Landed(Cut cut, long at) {}

    private static final class Sword {
        final ServerPlayer p;
        final List<Cut> cuts = new ArrayList<>();
        final List<Landed> landed = new ArrayList<>();
        boolean ready, first;
        int slot, still;
        long firstAt = -1000, landsAt = -1000, redraw = -1000;
        Vec3 at = Vec3.ZERO;
        Sword(ServerPlayer p) { this.p = p; }
    }
    private static final Map<UUID, Sword> SWORDS = new HashMap<>();
    private static int ids;

    private HangingCuts() {}

    private static Sword of(ServerPlayer p) {
        Sword s = SWORDS.get(p.getUUID());
        if (s == null || s.p != p) SWORDS.put(p.getUUID(), s = new Sword(p));
        return s;
    }
    private static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }

    /** The cuts {@code p} has in the air. */
    public static List<Cut> hanging(ServerPlayer p) { Sword s = SWORDS.get(p.getUUID()); return s == null || s.p != p ? List.of() : List.copyOf(s.cuts); }

    /** Whether this blow is the first cut out of the sheath: it takes a second even from somebody who has just lost one. */
    static boolean first(ServerPlayer p) {
        Sword s = SWORDS.get(p.getUUID());
        return s != null && s.p == p && s.first && HiroSword.aims(p) && (s.firstAt < 0 || now(p) - s.firstAt <= 3);
    }

    // ---- Leaving one

    /** Another cut of the sword's ({@link Katana#show}): it hangs where the edge went. */
    public static void swung(ServerPlayer p, ArmPose pose) {
        if (!KatanaMotion.cut(pose) || !HiroSword.aims(p)) return;
        Sword s = of(p);
        if (s.first && s.firstAt < 0) s.firstAt = now(p);
        List<Vec3> inner = new ArrayList<>(), tip = new ArrayList<>();
        sweep(p.position(), p.getYRot(), p.getXRot(), pose, p.getMainArm() == HumanoidArm.RIGHT ? 1 : -1, p.getOffhandItem().isEmpty(), inner, tip);
        if (!leave(p, Kind.SWING, inner, tip)) return;
        // The other you has the same sword: it cuts from its own side, and that one is on the house.
        ShapeDecoy other = SecondSelf.other(p);
        if (other == null || other.level() != p.level()) return;
        LivingEntity foe = StyleHits.foes(p, other.position(), 6).stream().min(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(other))).orElse(null);
        float yaw = foe == null ? p.getYRot() : TimeGeometry.facing(other.position(), foe)[0];
        other.face(yaw);
        other.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        List<Vec3> in = new ArrayList<>(), out = new ArrayList<>();
        sweep(other.position(), yaw, 0, pose, p.getMainArm() == HumanoidArm.RIGHT ? 1 : -1, true, in, out);
        hang(p, Kind.SWING, in, out, false, weight(p));
    }

    /** Leaves a cut if there is a second to pay for it. */
    private static boolean leave(ServerPlayer p, Kind kind, List<Vec3> inner, List<Vec3> tip) {
        if (inner.size() < 2 || of(p).cuts.size() >= MOST || !Dial.DIAL.one(p)) return false;
        hang(p, kind, inner, tip, true, weight(p));
        return true;
    }
    private static float weight(ServerPlayer p) { return (float) p.getAttributeValue(Attributes.ATTACK_DAMAGE); }
    private static void hang(ServerPlayer p, Kind kind, List<Vec3> inner, List<Vec3> tip, boolean paid, float damage) {
        hang(p, new Cut(++ids, kind, List.copyOf(inner), List.copyOf(tip), p.serverLevel(), damage, paid, now(p)));
    }
    private static void hang(ServerPlayer p, Cut cut) {
        of(p).cuts.add(cut);
        tell(p, cut.level, new HangingCutsPayload(p.getId(), HangingCutsPayload.HANG, List.of(new HangingCutsPayload.Line(cut.id, cut.kind.ordinal(), cut.inner, cut.tip))));
    }

    /** Folding Cut: the whole way they went. */
    static void fold(ServerPlayer p, Vec3 from, Vec3 to) {
        if (!HiroSword.aims(p) || from.distanceToSqr(to) < 1) return;
        Vec3 way = to.subtract(from);
        if (way.length() > 24) from = to.subtract(way.normalize().scale(24));
        List<Vec3> inner = new ArrayList<>(), tip = new ArrayList<>();
        int n = Math.max(2, (int) Math.ceil(from.distanceTo(to) * 1.5));
        for (int i = 0; i <= n; i++) {
            Vec3 at = from.lerp(to, i / (double) n);
            inner.add(at.add(0, .85, 0)); tip.add(at.add(0, 1.25, 0));
        }
        if (leave(p, Kind.FOLD, inner, tip)) TimeMoves.pose(p, ArmPose.KATANA_YOKO, KatanaMotion.CUT);
    }

    /** Round Cut: a ring of it, four blocks out from where time stopped for them. */
    static void round(ServerPlayer p) {
        if (!HiroSword.aims(p)) return;
        List<Vec3> inner = new ArrayList<>(), tip = new ArrayList<>();
        double from = Math.toRadians(p.getYRot());
        for (int i = 0; i <= 36; i++) {
            double a = from + i * Math.PI / 18;
            Vec3 out = new Vec3(-Math.sin(a), 0, Math.cos(a));
            inner.add(p.position().add(out.scale(3.5)).add(0, 1.05, 0)); tip.add(p.position().add(out.scale(4)).add(0, 1.15, 0));
        }
        if (leave(p, Kind.ROUND, inner, tip)) TimeMoves.pose(p, ArmPose.TIME_ROUND_CUT, 16);
    }

    /** Stand Here: down through the spot they are leaving, shoulder to hip. */
    static void stand(ServerPlayer p, Vec3 at) {
        if (!HiroSword.aims(p)) return;
        Vec3 right = StyleHits.right(StyleHits.level(p));
        List<Vec3> inner = new ArrayList<>(), tip = new ArrayList<>();
        for (int i = 0; i <= 8; i++) {
            double k = i / 8.0;
            Vec3 on = at.add(right.scale(.85 - 1.7 * k)).add(0, 2 - 1.75 * k, 0);
            inner.add(on.add(right.scale(-.14)).add(0, -.12, 0)); tip.add(on.add(right.scale(.14)).add(0, .12, 0));
        }
        leave(p, Kind.STAND, inner, tip);
    }

    /** Somebody else's sword leaves one (Sylar's, in the frozen city): only what is seen. Whose fight it is says what it does, and when it lands. */
    public static int left(ServerLevel level, LivingEntity by, List<Vec3> inner, List<Vec3> tip) {
        int id = ++ids;
        PacketDistributor.sendToPlayersNear(level, null, by.getX(), by.getY(), by.getZ(), 160,
                new HangingCutsPayload(by.getId(), HangingCutsPayload.HANG, List.of(new HangingCutsPayload.Line(id, Kind.FOLD.ordinal(), inner, tip))));
        return id;
    }
    /** That one lands ({@link #left}). */
    public static void lands(ServerLevel level, Vec3 at, LivingEntity by, int id) {
        PacketDistributor.sendToPlayersNear(level, null, at.x, at.y, at.z, 160,
                new HangingCutsPayload(by.getId(), HangingCutsPayload.LAND, List.of(new HangingCutsPayload.Line(id, 0, List.of(), List.of()))));
    }
    /** A cut at a place of its own (Ten Past Ten, which says itself what it does to whom): hangs and lands with the rest, and weighs nothing. */
    static void given(ServerPlayer p, Vec3 feet, float yaw, ArmPose pose) {
        List<Vec3> inner = new ArrayList<>(), tip = new ArrayList<>();
        sweep(feet, yaw, 0, pose, p.getMainArm() == HumanoidArm.RIGHT ? 1 : -1, true, inner, tip);
        hang(p, Kind.SWING, inner, tip, false, 0);
    }

    /**
     * Never Happened: {@code ticks} of the world were just taken back, but not these. Every cut that landed in them is hanging again.
     * Returns how many.
     */
    static int again(ServerPlayer p, int ticks) {
        Sword s = SWORDS.get(p.getUUID());
        if (s == null || s.p != p || !HiroSword.aims(p)) return 0;
        long since = now(p) - ticks;
        int n = 0;
        for (Landed l : List.copyOf(s.landed)) {
            if (l.at < since || l.cut.level != p.level()) continue;
            s.landed.remove(l);
            hang(p, new Cut(++ids, l.cut.kind, l.cut.inner, l.cut.tip, l.cut.level, l.cut.damage, false, now(p)));
            n++;
        }
        if (n > 0) TimeMoves.say(p, "time.heroesevolved.never_happened", n);
        return n;
    }

    // ---- The blade's own way through the air

    /** The near and far ends of the blade through one cut, for a body at {@code feet} facing {@code yaw} and looking {@code pitch} down. */
    public static void sweep(Vec3 feet, float yaw, float pitch, ArmPose pose, float main, boolean free, List<Vec3> inner, List<Vec3> tip) {
        // The thrust turns the blade over before it goes: only its going is a cut.
        float from = pose == ArmPose.KATANA_TSUKI ? 1.5F : KatanaMotion.SWING + .3F, to = KatanaMotion.THROUGH + .4F;
        double turn = Math.toRadians(yaw), down = Math.toRadians(pitch);
        Vec3 ahead = new Vec3(-Math.sin(turn), 0, Math.cos(turn)), right = new Vec3(-Math.cos(turn), 0, -Math.sin(turn));
        Vec3 shoulder = feet.add(right.scale(main * KatanaMotion.SHOULDER_X * BodyRig.PIXEL)).add(0, 22 * BodyRig.PIXEL, 0);
        // The arm brings it round from behind the head: only what goes past in front of them is the cut.
        List<Vec3> near = new ArrayList<>(), far = new ArrayList<>();
        for (int i = 0; i < FINE; i++) {
            float age = from + (to - from) * i / (FINE - 1);
            BodyPose body = KatanaMotion.body(pose, age);
            KatanaMotion.Frame frame = KatanaMotion.frame(pose, age, main, free);
            Quaternionf torso = BodyRig.torso(body, main);
            Quaternionf look = new Quaternionf().rotateX((float) down * (pose == ArmPose.KATANA_TSUKI ? 1 : .65F));
            Vector3f at = BodyRig.carry(torso, new Vector3f(0, BodyRig.LEG, 0), new Vector3f(-main * KatanaMotion.SHOULDER_X, KatanaMotion.SHOULDER_Y, 0)).add(BodyRig.moved(body, main));
            Quaternionf carried = BodyRig.share(torso, 1 - body.mainAim()).mul(look);
            Vector3f hand = new Quaternionf(carried).mul(frame.main()).transform(new Vector3f(0, KatanaMotion.FIST, 0)).add(at);
            Vector3f blade = new Quaternionf(carried).mul(frame.sword()).transform(new Vector3f(0, 1, 0));
            for (float up : new float[] {INNER, TIP}) {
                Vector3f m = new Vector3f(hand).fma(up, blade);
                Vec3 world = feet.add(right.scale(-m.x * BodyRig.PIXEL)).add(ahead.scale(-m.z * BodyRig.PIXEL)).add(0, (24 - m.y) * BodyRig.PIXEL, 0);
                (up == TIP ? far : near).add(shoulder.add(world.subtract(shoulder).scale(REACH)));
            }
        }
        int first = 0;
        while (first < FINE - SAMPLES && far.get(first).subtract(shoulder).dot(ahead) < FRONT) first++;
        for (int i = 0; i < SAMPLES; i++) {
            int at = Math.round(first + (FINE - 1 - first) * i / (float) (SAMPLES - 1));
            inner.add(near.get(at)); tip.add(far.get(at));
        }
    }

    /** Whether a body is standing in it. */
    public static boolean in(Cut cut, LivingEntity t) {
        AABB box = t.getBoundingBox().inflate(.15);
        for (int i = 0; i < cut.tip.size(); i++) {
            if (crosses(box, cut.inner.get(i), cut.tip.get(i))) return true;
            if (i > 0 && (crosses(box, cut.tip.get(i - 1), cut.tip.get(i)) || crosses(box, cut.inner.get(i - 1), cut.inner.get(i)))) return true;
        }
        return false;
    }
    private static boolean crosses(AABB box, Vec3 a, Vec3 b) { return box.contains(a) || box.contains(b) || box.clip(a, b).isPresent(); }

    // ---- Putting it away

    static void tick(MinecraftServer server) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (Katana.ready(p) || SWORDS.containsKey(p.getUUID())) of(p);
        for (Sword s : List.copyOf(SWORDS.values())) tick(s);
    }

    private static void tick(Sword s) {
        ServerPlayer p = s.p;
        long now = now(p);
        if (p.isRemoved()) { SWORDS.remove(p.getUUID(), s); return; }
        boolean ready = Katana.ready(p) && p.isAlive();
        if (ready && !s.ready) { s.first = true; s.firstAt = -1000; }
        if (!ready && s.ready && !s.cuts.isEmpty() && s.landsAt < 0) {
            if (s.slot != p.getInventory().selected && Katana.is(p.getInventory().getItem(s.slot)) && HiroSword.carries(p)) s.landsAt = now + LANDS;
            else if (!Katana.drawn(p)) drop(s);
        }
        if (s.first && s.firstAt >= 0 && now - s.firstAt > 3) s.first = false;
        s.ready = ready; s.slot = p.getInventory().selected;
        // Or on the spot: crouch, and don't move.
        boolean quiet = ready && p.isShiftKeyDown() && p.onGround() && !p.swinging && p.position().distanceToSqr(s.at) < 1e-4;
        s.at = p.position();
        s.still = quiet ? s.still + 1 : 0;
        if (s.still == STILL && !s.cuts.isEmpty() && s.landsAt < 0) home(s);
        if (s.redraw >= 0 && now >= s.redraw) {
            s.redraw = -1000;
            if (ready) { ArmPosePayload.show(p, ArmPose.KATANA_DRAW, KatanaMotion.DRAW); s.first = true; s.firstAt = -1000; }
        }
        if (s.landsAt >= 0 && now >= s.landsAt) { s.landsAt = -1000; land(s); }
        s.landed.removeIf(l -> now - l.at > REMEMBERED);
        List<Cut> gone = s.cuts.stream().filter(c -> now - c.made > KEEPS && s.landsAt < 0 || c.level != p.level()).toList();
        if (!gone.isEmpty()) { s.cuts.removeAll(gone); told(p, HangingCutsPayload.GONE, gone); }
    }

    /** Slides it home over the shoulder without letting go of it, and takes it out again. */
    private static void home(Sword s) {
        ArmPosePayload.show(s.p, ArmPose.KATANA_SHEATHE, KatanaMotion.SHEATHE);
        TimeMoves.sound(s.p, s.p.position().add(0, 1, 0), ModSounds.KATANA_SHEATHE.get(), .8F, 1);
        s.landsAt = now(s.p) + LANDS;
        s.redraw = now(s.p) + KatanaMotion.SHEATHE + 1;
    }
    /** The same, asked for by name (Ten Past Ten; tests and previews): lands in {@link #LANDS} ticks. */
    public static void putAway(ServerPlayer p) { Sword s = of(p); if (s.landsAt < 0) home(s); }

    /** The click: all of them, at once, to whoever is there now. */
    private static void land(Sword s) {
        ServerPlayer p = s.p;
        List<Cut> cuts = List.copyOf(s.cuts);
        s.cuts.clear();
        if (cuts.isEmpty() || !p.isAlive()) return;
        long now = now(p);
        told(p, HangingCutsPayload.LAND, cuts);
        Map<LivingEntity, List<Cut>> struck = new java.util.LinkedHashMap<>();
        for (Cut cut : cuts) {
            if (cut.damage <= 0) continue;
            s.landed.add(new Landed(cut, now));
            AABB reach = new AABB(cut.tip.getFirst(), cut.tip.getFirst());
            for (Vec3 at : cut.tip) reach = reach.minmax(new AABB(at, at));
            for (Vec3 at : cut.inner) reach = reach.minmax(new AABB(at, at));
            List<LivingEntity> found = cut.level.getEntitiesOfClass(LivingEntity.class, reach.inflate(.5), t -> StyleHits.hostile(p, t) && in(cut, t));
            for (LivingEntity t : found) struck.computeIfAbsent(t, k -> new ArrayList<>()).add(cut);
            // It found somebody: its second comes home.
            if (cut.paid && !found.isEmpty()) Seconds.gain(p, found.getFirst().getBoundingBox().getCenter());
        }
        Seconds.quietly(() -> struck.forEach((t, by) -> {
            double sum = 0;
            for (int i = 0; i < by.size(); i++) sum += by.get(i).damage * (i < FULL ? 1 : AFTER);
            Vec3 at = t.getBoundingBox().getCenter();
            StyleHits.hurt(p, t, (float) sum);
            TimeMoves.show(p, Piece.TIME_CUTS_LAND, at, at.add(0, t.getBbHeight() * .5, 0), Math.min(12, by.size()), t);
            t.level().playSound(null, t.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, net.minecraft.sounds.SoundSource.PLAYERS, 1, .8F);
        }));
        TimeMoves.sound(p, p.position().add(0, 1, 0), ModSounds.KATANA_HEAVY.get(), struck.isEmpty() ? .5F : 1, struck.isEmpty() ? 1.3F : .8F);
    }

    private static void drop(Sword s) {
        if (s.cuts.isEmpty()) return;
        List<Cut> cuts = List.copyOf(s.cuts);
        s.cuts.clear(); s.landsAt = -1000;
        told(s.p, HangingCutsPayload.GONE, cuts);
    }

    private static void told(ServerPlayer p, int what, List<Cut> cuts) {
        Map<ServerLevel, List<HangingCutsPayload.Line>> by = new HashMap<>();
        for (Cut c : cuts) by.computeIfAbsent(c.level, k -> new ArrayList<>()).add(new HangingCutsPayload.Line(c.id, c.kind.ordinal(), List.of(), List.of()));
        by.forEach((level, lines) -> tell(p, level, new HangingCutsPayload(p.getId(), what, lines)));
    }
    private static void tell(ServerPlayer p, ServerLevel level, HangingCutsPayload payload) {
        for (ServerPlayer viewer : level.players()) if (viewer == p || viewer.distanceToSqr(p) < 160 * 160) PacketDistributor.sendToPlayer(viewer, payload);
    }

    static void forget(ServerPlayer p) { Sword s = SWORDS.remove(p.getUUID()); if (s != null) drop(s); }
    static void clear() { SWORDS.clear(); }
}

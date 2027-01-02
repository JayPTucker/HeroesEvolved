package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.cryo.TemporaryBlocks;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.story.actor.SwordMotion;
import com.jayptucker.heroesevolved.story.actor.SwordMotion.Swing;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.OwnClock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.UUID;

/**
 * Nothing but a power holds him (the user, December 24, 2026): "Other mods, if he is stuck and cannot move, he can quite
 * literally control space and time - he can teleport out and get away from the player trying to use it to fight another one.
 * He might launch the player trying to use the item against him."
 *
 * <p>Each Sylar has one of these. {@link Meddling} refuses what another mod tries on him at the door and says so here
 * ({@link #attempt}); and every tick it asks whether he can move at all ({@link #watch}), whatever stopped him: his own
 * ticks missing, his feet going nowhere, or every way out walled up. Either way, as soon as he is between moves
 * ({@link Ring#idle}), the brass he sees everything as closes round him and comes apart ({@code SYLAR_UNBOUND}), he steps out
 * of the second he was in and into the next beside somebody else, and leaves whoever did it alone for a while
 * ({@link #prefers}). Half the time, and always the second time, they are thrown: a ring under their feet first
 * ({@link #FLING} ticks to get off it).</p>
 *
 * <p>Ours still hold him: a Super ({@code OwnClock}), a power's walls ({@code TemporaryBlocks}), ice, a dampener.</p>
 */
public final class Unbound {
    /** What getting loose has to know of the fight he is in; {@code SylarEntity.ring()} finds it (null: he isn't in one). */
    public interface Ring {
        /** Whom he can go for. */
        List<ServerPlayer> fighters();
        /** Between moves, on his feet, with nothing holding him: he would be walking if he could. */
        boolean idle();
        /** Whether he may stand at {@code at}. */
        boolean within(Vec3 at);
        /** The ground under {@code at}, or null where there is none to stand on. */
        @Nullable Vec3 floor(Vec3 at);
        /** Where he goes if nowhere better will do. */
        Vec3 middle();
    }

    /** How long before he answers another attempt, and before he tries again when he is really held. */
    public static final int AGAIN = 100, RETRY = 30;
    /** How long he can't move before he does something about it: his ticks missing; his feet going nowhere; walled in. */
    public static final int MISSED = 10, NOWHERE = 40, WALLED = 20;
    /** How long he leaves whoever did it alone, and keeps after whoever he stepped out beside. */
    public static final int SHUNS = 160, AFTER = 120;
    /** The throw: how long its ring takes to seat, how wide it is, and how he throws them (up, and away from him). */
    public static final int FLING = Piece.SYLAR_FLING_MARK.ticks;
    public static final double FLING_RADIUS = 1.7, FLING_REACH = 28, FLING_UP = 1.05, FLING_AWAY = 0.95;
    /** How long after he is out he turns on whoever did it. */
    private static final int TURNS = 9;
    /** A pen: nowhere {@link #PEN} blocks away that his feet could take him to. */
    static final double PEN = 7;
    /** How long he stands still before he asks whether his feet can leave at all, and how near somebody has to be for him to stand and wait. */
    private static final int ASKS = 20;
    private static final double NEAR = 9;
    /** More than he can jump: any less, straight up or down, and he is still where he was. */
    private static final double HOP = 1.5;
    private static final int PEN_CELLS = 220, SAYS_EVERY = 300, LINES = 4;

    private final SylarEntity s;
    /** What he is about to step out of: who did it (null: he can't tell), and whether he is truly held. */
    private boolean due, truly;
    private @Nullable ServerPlayer by;
    private long ready, dueAt, said = -1000;
    /** Whom he leaves alone, whom he is after, and until when. */
    private @Nullable UUID shunned, after;
    private long shunUntil, afterUntil;
    /** How often each of them has tried it. */
    private final Map<UUID, Integer> tries = new HashMap<>();
    /** Whoever last put a block down beside him, and when. */
    private @Nullable ServerPlayer builder;
    private long built = -1000;
    // Watching himself: his last tick and how many he has missed; where he has been standing and for how long; how long walled in.
    private int ticked, missed, nowhere, standing, walled, outs;
    private Vec3 stood = Vec3.ZERO;
    /** Open ground {@link #PEN} blocks from him, as {@link #penned} last found it; and whether he can't set out for it. */
    private @Nullable Vec3 way;
    private boolean rooted;
    /** The throw on its way. */
    private record Fling(ServerPlayer who, Vec3 at, long lands) {}
    private @Nullable Fling fling;
    /** Whom he is about to throw, once his arms are free again. */
    private @Nullable ServerPlayer throwing;
    private long throwAt;
    /** What his body is doing about it (null: nothing), and until when. */
    private @Nullable Swing gesture;
    private long gestureEnds;

    Unbound(SylarEntity s) { this.s = s; }

    private long now() { return s.level().getGameTime(); }

    // ------------------------------------------------------------------
    // The doors (asked by SylarEntity)
    // ------------------------------------------------------------------

    /** Whether to refuse something done to him from outside: another mod's, or ({@code game}) the game's own too. */
    boolean refuses(boolean game) {
        Meddling.Asker asker = Meddling.asker();
        if (asker == Meddling.Asker.OURS || asker == Meddling.Asker.GAME && !game) return false;
        attempt(null);
        return true;
    }

    /** Whether {@code effect} is one that would hold him back, from anything but a power. */
    boolean shrugs(MobEffectInstance effect, @Nullable Entity source) {
        if (!Meddling.slows(effect) || Meddling.asker() == Meddling.Asker.OURS) return false;
        if (Meddling.stops(effect)) attempt(source instanceof ServerPlayer p ? p : null);
        return true;
    }

    /** Whether to refuse {@code vehicle}: a seat that isn't ours. A boat or a cart is shoved off him. */
    boolean rides(Entity vehicle) {
        if (Meddling.ours(BuiltInRegistries.ENTITY_TYPE.getKey(vehicle.getType())) || Meddling.asker() == Meddling.Asker.OURS) return true;
        if (vehicle instanceof VehicleEntity) {
            vehicle.setDeltaMovement(SylarEntity.flat(vehicle.position().subtract(s.position())).scale(0.8).add(0, 0.25, 0));
            vehicle.hurtMarked = true;
        }
        ServerPlayer who = vehicle.getControllingPassenger() instanceof ServerPlayer p ? p : Meddling.behind(s, 16, 100);
        // (An empty cart he happened to brush against is nobody's trap.)
        if (who != null || !(vehicle instanceof VehicleEntity)) attempt(who);
        return false;
    }

    /** Somebody put a block down beside him. */
    void walled(ServerPlayer p) { builder = p; built = now(); }

    /** Something of another mod's was tried on him: he leaves, if he hasn't just done it. {@code who} is behind it (null: whoever used something last). */
    void attempt(@Nullable ServerPlayer who) {
        if (due || now() < ready || s.ring() == null) return;
        ask(who != null ? who : Meddling.behind(s, 32, 100), false);
    }
    private void ask(@Nullable ServerPlayer who, boolean held) {
        due = true; truly = held; by = who; dueAt = now();
    }

    // ------------------------------------------------------------------
    // Every server tick (Meddling.tick), whether or not his own runs
    // ------------------------------------------------------------------

    void tick() {
        if (!(s.level() instanceof ServerLevel level)) return;
        if (fling != null && now() >= fling.lands) thrown(level);
        if (throwing != null && now() >= throwAt) { ServerPlayer who = throwing; throwing = null; launch(who); }
        Ring ring = s.ring();
        if (gesture != null && (now() >= gestureEnds || !swords() && (ring == null || !ring.idle()))) rest();
        if (ring == null || !s.isAlive()) { due = false; missed = nowhere = standing = walled = 0; ticked = s.tickCount; return; }
        Meddling.strip(s);
        if (Meddling.held(s) || OwnClock.superHeld(s)) { missed = nowhere = standing = walled = 0; ticked = s.tickCount; return; }
        watch(level, ring);
        if (!due) return;
        // (An attempt he never got the time to answer is forgotten.)
        if (!truly && now() - dueAt > AGAIN) { due = false; return; }
        if (ring.idle() || missed >= MISSED) stepOut(level, ring);
    }

    /** Whether he can move, whatever is stopping him. */
    private void watch(ServerLevel level, Ring ring) {
        boolean nobodys = level.tickRateManager().isEntityFrozen(s) || !level.isPositionEntityTicking(s.blockPosition());
        missed = nobodys || s.tickCount != ticked ? 0 : missed + 1;
        ticked = s.tickCount;
        if (s.isNoAi() && s.quieted) return;
        boolean switchedOff = s.isNoAi();
        if (switchedOff) s.setNoAi(false);
        if (due || now() < ready) return;
        if (switchedOff || missed == MISSED) { ask(Meddling.behind(s, 32, 200), true); return; }
        if (!ring.idle()) return;
        // His feet: he means to go somewhere, and isn't going. (Hopping where he stands, as he does in a post box, is not going.)
        Vec3 gone = s.position().subtract(stood);
        if (gone.horizontalDistanceSqr() > 0.2 || Math.abs(gone.y) > HOP) { stood = s.position(); nowhere = standing = 0; rooted = false; }
        else {
            standing++;
            if (!s.getNavigation().isDone() || s.duel() != null) nowhere++;
            else if (rooted) nowhere = Math.max(nowhere + 1, standing);
        }
        if (now() % 10 == 0) {
            walled = penned(level, s.position(), ring.fighters()) ? walled + 10 : 0;
            rooted = standing >= ASKS && s.getNavigation().isDone() && rooted(level, ring.fighters());
        }
        if (nowhere >= NOWHERE && !powers(level) || walled >= WALLED)
            ask(now() - built < 600 && builder != null ? builder : Meddling.behind(s, 32, 200), true);
    }

    // ------------------------------------------------------------------
    // Penned in
    // ------------------------------------------------------------------

    private record Cell(int x, double y, int z, double far) {}

    /**
     * Whether he can't set out for open ground his feet could reach, with everybody too far off to wait for: he stands in
     * something his way of walking has no start from (another mod's fence, a fluid of theirs), or something has shortened how
     * far he looks for one. His navigation says it is done then, as it does when he stands because he means to, so it can't be
     * asked. Not when nobody can be reached, for from there he could still walk away; nor held up in the air, which is a power's.
     */
    private boolean rooted(ServerLevel level, List<ServerPlayer> fighters) {
        if (way == null || fighters.isEmpty() || !s.onGround() && !s.isInLiquid() && level.getBlockState(s.blockPosition()).isAir()) return false;
        for (ServerPlayer p : fighters) if (p.distanceTo(s) <= NEAR) return false;
        var path = s.getNavigation().createPath(way.x, way.y, way.z, 1);
        return path == null || path.getEndNode() == null || path.getEndNode().asVec3().distanceTo(s.position()) < 2;
    }

    /** Whether a power's own blocks are round his feet: those may keep him. (Not a floor of them.) */
    private boolean powers(ServerLevel level) {
        BlockPos feet = s.blockPosition();
        for (BlockPos at : BlockPos.betweenClosed(feet.offset(-1, -1, -1), feet.offset(1, 2, 1)))
            if (TemporaryBlocks.isTemporary(level, at) && (at.getY() >= feet.getY() || !level.getBlockState(at).isCollisionShapeFullBlock(level, at))) return true;
        return false;
    }

    /**
     * Whether his feet could take him nowhere {@link #PEN} blocks from {@code from}: a hole, a cage, a room with no way out.
     * Not if one of {@code fighters} is in there with him, nor if a power's own walls are what shuts him in: those may.
     */
    boolean penned(ServerLevel level, Vec3 from, List<ServerPlayer> fighters) {
        way = null;
        PriorityQueue<Cell> open = new PriorityQueue<>(Comparator.comparingDouble((Cell c) -> -c.far));
        Set<Long> seen = new HashSet<>();
        BlockPos start = BlockPos.containing(from);
        open.add(new Cell(start.getX(), from.y, start.getZ(), 0));
        seen.add(BlockPos.asLong(start.getX(), 0, start.getZ()));
        boolean power = false;
        for (int n = 0; !open.isEmpty(); n++) {
            Cell c = open.poll();
            if (c.far >= PEN) { way = new Vec3(c.x + .5, c.y, c.z + .5); return false; }
            if (n > PEN_CELLS) return false;
            for (ServerPlayer p : fighters) if (p.getBlockX() == c.x && p.getBlockZ() == c.z && Math.abs(p.getY() - c.y) < 2) return false;
            for (int i = 0; i < 4; i++) {
                int x = c.x + (i == 0 ? 1 : i == 1 ? -1 : 0), z = c.z + (i == 2 ? 1 : i == 3 ? -1 : 0);
                if (!seen.add(BlockPos.asLong(x, 0, z))) continue;
                double y = steps(level, x, c.y, z);
                if (!Double.isNaN(y)) { open.add(new Cell(x, y, z, Math.hypot(x + .5 - from.x, z + .5 - from.z))); continue; }
                seen.remove(BlockPos.asLong(x, 0, z)); // from somewhere higher he might
                for (int up = 0; up < 3 && !power; up++) power = TemporaryBlocks.isTemporary(level, BlockPos.containing(x + .5, c.y + up + .1, z + .5));
            }
        }
        return !power;
    }

    /** The height he would stand at in column {@code x}, {@code z}, coming from {@code y}: up a block, down three; NaN if he can't. */
    private double steps(ServerLevel level, int x, double y, int z) {
        for (double at = y + 1; at >= y - 3; at -= 0.5) {
            if (!fits(level, x + .5, at, z + .5)) { if (at < y) break; else continue; }
            if (at <= y - 3 || !fits(level, x + .5, at - 0.5, z + .5)) return at;
        }
        return Double.NaN;
    }
    private boolean fits(ServerLevel level, double x, double y, double z) {
        return level.noCollision(s, s.getDimensions(s.getPose()).makeBoundingBox(x, y + 0.01, z).deflate(0.05, 0, 0.05));
    }

    // ------------------------------------------------------------------
    // Out of it
    // ------------------------------------------------------------------

    /** He steps out, now: for the console and tests. False if he isn't in a fight. */
    public boolean stepOut(@Nullable ServerPlayer who) {
        Ring ring = s.ring();
        if (ring == null || !(s.level() instanceof ServerLevel level)) return false;
        ask(who, true);
        return stepOut(level, ring);
    }

    private boolean stepOut(ServerLevel level, Ring ring) {
        due = false;
        ServerPlayer who = by, next = next(ring, who);
        Vec3 to = spot(level, ring, next, who);
        if (to == null) { ready = now() + RETRY; return false; }
        ready = now() + (truly ? RETRY : AGAIN);
        missed = nowhere = standing = walled = 0;
        rooted = false;
        outs++;
        Vec3 from = s.position();
        s.stopRiding();
        s.setTicksFrozen(0);
        s.getNavigation().stop();
        SetPiecePayload.send(level, Piece.SYLAR_UNBOUND, from, s.getEyePosition(), s.getBbHeight(), null);
        s.sound(from, SoundEvents.CHAIN_BREAK, 1.2F, 0.6F);
        s.sound(from, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.2F, 0.6F);
        s.teleportTo(to.x, to.y, to.z);
        s.setDeltaMovement(Vec3.ZERO);
        s.fallDistance = 0;
        stood = to;
        Entity face = next != null ? next : who;
        if (face != null) face(face.position());
        gesture(Swing.SHED, 3, 20);
        SetPiecePayload.send(level, Piece.SYLAR_ARRIVE, to, to.add(0, 1.6, 0), 1, s);
        s.sound(to, ModSounds.TIME_BLINK.get(), 1, 0.7F);
        if (next != null && next != who) after(next, AFTER);
        boolean again = false;
        if (who != null) {
            shunned = who.getUUID();
            shunUntil = now() + SHUNS;
            again = tries.merge(who.getUUID(), 1, Integer::sum) > 1;
            SylarVoice.warn(who, "story.heroesevolved.sylar.warn.unbound");
            if (again || s.getRandom().nextBoolean()) { throwing = who; throwAt = now() + TURNS; }
        }
        if (now() - said >= SAYS_EVERY) {
            said = now();
            String line = "story.heroesevolved.sylar.say.unbound." + (1 + s.getRandom().nextInt(LINES));
            for (ServerPlayer p : audience()) SylarVoice.say(p, line);
        }
        return true;
    }

    /**
     * Whom he goes for instead: whoever is farthest from {@code who} (or from where he was held, if he can't tell who did it),
     * that he can fight; {@code who} themselves if there is nobody else.
     */
    private @Nullable ServerPlayer next(Ring ring, @Nullable ServerPlayer who) {
        ServerPlayer best = null;
        Entity from = who != null ? who : s;
        for (ServerPlayer p : ring.fighters()) {
            if (p == who || OwnClock.helpless(p)) continue;
            if (best == null || p.distanceToSqr(from) > best.distanceToSqr(from)) best = p;
        }
        return best != null ? best : who != null && ring.fighters().contains(who) ? who : null;
    }

    /** Whether nothing that can't be seen through stands between {@code from} and {@code to}. */
    private static boolean sees(Entity viewer, Vec3 from, Vec3 to) {
        var hit = viewer.level().clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, viewer));
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS || hit.getLocation().distanceToSqr(to) < 1;
    }

    /** Somewhere clear beside {@code next}, or well away from {@code who} with nobody else to go to: on his ground, and not in another pen. */
    private @Nullable Vec3 spot(ServerLevel level, Ring ring, @Nullable ServerPlayer next, @Nullable ServerPlayer who) {
        boolean alone = next == null || next == who;
        Vec3 round = next != null ? next.position() : ring.middle(), here = s.position(), fallback = null;
        for (int i = 0; i < 48; i++) {
            double angle = s.getRandom().nextDouble() * Math.PI * 2, r = (alone && next != null ? 8 : 3.5) + s.getRandom().nextDouble() * 3;
            Vec3 at = ring.floor(round.add(Math.cos(angle) * r, 0, Math.sin(angle) * r));
            if (at == null || !ring.within(at) || Math.abs(at.y - round.y) > 5 || at.distanceTo(here) < 2.5 || !SpeedService.safe(s, at) || penned(level, at, List.of())) continue;
            boolean good = (next == null || sees(s, at.add(0, 1.6, 0), next.getEyePosition())) && (who == null || who == next || at.distanceTo(who.position()) > 6);
            if (good) return at;
            if (fallback == null) fallback = at;
        }
        if (fallback != null) return fallback;
        Vec3 middle = ring.middle();
        return SpeedService.safe(s, middle) && !penned(level, middle, List.of()) ? middle : null;
    }

    private void face(Vec3 at) {
        Vec3 way = SylarEntity.flat(at.subtract(s.position()));
        float yaw = (float) Math.toDegrees(Math.atan2(-way.x, way.z));
        s.setYRot(yaw); s.setYHeadRot(yaw); s.yBodyRot = yaw;
    }

    // ------------------------------------------------------------------
    // The throw
    // ------------------------------------------------------------------

    /** The ring under {@code who}: it stays where they are now, so walking off it is the answer. */
    void launch(ServerPlayer who) {
        if (!(s.level() instanceof ServerLevel level) || s.ring() == null || who.isRemoved() || who.isSpectator() || who.level() != level || who.distanceTo(s) > FLING_REACH) return;
        fling = new Fling(who, who.position(), now() + FLING);
        Ring ring = s.ring();
        if (ring != null && ring.idle()) { face(who.position()); gesture(Swing.HOIST, FLING, FLING + 18); }
        SetPiecePayload.sendSeeded(level, Piece.SYLAR_FLING_MARK, who.position(), s.getEyePosition(), (float) FLING_RADIUS, null, 0, SylarEntity.colour(null));
        com.jayptucker.heroesevolved.combat.Telegraphs.circle(level, who.position(), FLING_RADIUS, FLING);
        s.sound(who.position(), SoundEvents.ILLUSIONER_PREPARE_BLINDNESS, 1, 0.8F);
    }

    private void thrown(ServerLevel level) {
        ServerPlayer p = fling.who;
        Vec3 at = fling.at;
        fling = null;
        if (!s.isAlive() || s.ring() == null || Meddling.held(s)) return; // a power has him: the ring just goes out
        if (!p.isAlive() || p.level() != level || Math.hypot(p.getX() - at.x, p.getZ() - at.z) > FLING_RADIUS + 0.3 || Math.abs(p.getY() - at.y) > 3) return;
        Ring ring = s.ring();
        Vec3 away = SylarEntity.flat(p.position().subtract(s.position()));
        // Never off his own ground: back across it instead.
        if (!ring.within(p.position().add(away.scale(12)))) away = SylarEntity.flat(ring.middle().subtract(p.position()));
        p.stopUsingItem();
        SylarEntity.push(p, away.scale(FLING_AWAY).add(0, FLING_UP, 0));
        SetPiecePayload.send(level, Piece.SYLAR_SHOVE, s.hand(), p.getBoundingBox().getCenter(), 1, s);
        SetPiecePayload.send(level, Piece.SYLAR_IMPACT, at, at.add(0, 1, 0), (float) FLING_RADIUS, null);
        s.sound(at, SoundEvents.WARDEN_SONIC_BOOM, 0.7F, 1.3F);
        CameraShakePayload.sendAround(level, at, 10, 0.5F, 8);
    }

    // ------------------------------------------------------------------
    // His body
    // ------------------------------------------------------------------

    /** Whether his fight moves his whole body itself, sword in hand or claws out: it goes on from whatever he does here. */
    private boolean swords() { return s.inheritance() || s.frozenCity(); }

    /** His whole body, for {@code ticks}: {@code windup} of them before it lets go. */
    private void gesture(Swing swing, int windup, int ticks) {
        s.swing(swing, windup);
        gesture = swing;
        gestureEnds = now() + ticks;
    }
    /** Whether his body is still in it: his fight leaves it alone between moves. */
    public boolean gesturing() { return gesture != null; }
    /** Back to how his fight has him stand, unless a move of his own has taken over. */
    private void rest() {
        if (SwordMotion.swing(s.swing()) == gesture) s.swing(s.frozenCity() ? Swing.GUARD : s.inheritance() ? Swing.PROWL : Swing.NONE, 1);
        gesture = null;
    }

    // ------------------------------------------------------------------
    // Whom he would rather have
    // ------------------------------------------------------------------

    /** He goes for {@code p} for the next {@code ticks}. */
    public void after(ServerPlayer p, int ticks) { after = p.getUUID(); afterUntil = now() + ticks; }

    /**
     * Whom he picks from among {@code fighters}: not somebody held still by a friend's stopped time, not whoever just tried
     * something on him while there is anyone else, and whoever he has made up his mind about. Never nobody.
     */
    public List<ServerPlayer> prefers(List<ServerPlayer> fighters) {
        if (fighters.size() < 2) return fighters;
        List<ServerPlayer> out = new ArrayList<>(fighters);
        out.removeIf(OwnClock::helpless);
        if (out.isEmpty()) out.addAll(fighters);
        long now = now();
        if (now < shunUntil && out.size() > 1) out.removeIf(p -> p.getUUID().equals(shunned));
        if (now < afterUntil) for (ServerPlayer p : out) if (p.getUUID().equals(after)) return List.of(p);
        return out;
    }

    /** Whoever hears him: the fighters, and with no fight on whoever is near. */
    public List<ServerPlayer> audience() {
        Ring ring = s.ring();
        if (ring != null && !ring.fighters().isEmpty()) return ring.fighters();
        List<ServerPlayer> out = new ArrayList<>();
        if (s.level() instanceof ServerLevel level) for (ServerPlayer p : level.players()) if (p.distanceTo(s) < 32) out.add(p);
        return out;
    }

    /** Nobody has tried anything, and nothing is on its way (the console). */
    void forget() { due = false; fling = null; throwing = null; by = builder = null; shunned = after = null; tries.clear(); missed = nowhere = walled = 0; ready = 0; }

    /** For tests and the console. */
    public int outs() { return outs; }
    public boolean flinging() { return fling != null; }

    /** The admin console's line. */
    public String status() {
        String line = outs == 0 ? "nothing has tried to hold him" : "stepped out of a trap " + outs + (outs == 1 ? " time" : " times");
        if (shunned != null && now() < shunUntil && s.getServer() != null) {
            ServerPlayer p = s.getServer().getPlayerList().getPlayer(shunned);
            line += ", leaving " + (p == null ? "whoever did it" : p.getScoreboardName()) + " alone for " + (shunUntil - now() + 19) / 20 + " s";
        }
        return line;
    }
}

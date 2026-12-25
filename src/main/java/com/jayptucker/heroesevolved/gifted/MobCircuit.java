package com.jayptucker.heroesevolved.gifted;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.electro.ElectroGeometry;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.CircuitPayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Electrokinesis's line, for anyone who isn't a player: a gifted mob, a renegade, Peter, the Sylar who reaches for every power.
 * The rule is the players' own ({@code electro/Circuit}): lightning joins foes on one line, and closing it strikes them all at
 * once, harder for each body on it. It is drawn by the same art from the same packet ({@link CircuitPayload}), so a player who
 * knows what a sagging indigo line means knows it here.
 *
 * <p>Getting off it: a line snaps when one length of it is stretched past {@link #STRETCH}, when its owner loses sight of
 * somebody on it for {@link #UNSEEN} ticks, and when its owner reels, is nullified or dies.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class MobCircuit {
    /** The most foes on one, how long it hangs there with nothing closing it, how far one length stretches, and how long out of sight it lasts. */
    public static final int MOST = 4, LASTS = 160, UNSEEN = 20;
    public static final double STRETCH = 13;
    /** Each body on it past the first is worth this much more to everybody's share. */
    public static final float EACH = .15F;

    private static final class Post {
        final LivingEntity body;
        int turns = 1, hidden;
        Post(LivingEntity body) { this.body = body; }
    }
    private static final class Line {
        final GiftedMob owner;
        final List<Post> posts = new ArrayList<>();
        int left = LASTS;
        /** Closing: ticks until it strikes, what each is dealt, and who has just been struck by something bigger. */
        int due = -1;
        float damage;
        Set<LivingEntity> spared = Set.of();
        Line(GiftedMob owner) { this.owner = owner; }
    }

    private static final Map<UUID, Line> LINES = new HashMap<>();

    private MobCircuit() {}

    /** Puts {@code t} on {@code g}'s line, after whoever was put on it last; somebody already there is wound once more. */
    static void link(GiftedMob g, LivingEntity t) {
        if (!t.isAlive() || t.level() != g.mob.level()) return;
        Line line = LINES.computeIfAbsent(g.mob.getUUID(), id -> new Line(g));
        if (line.due >= 0) return;
        line.left = LASTS;
        for (Post post : line.posts) if (post.body == t) { post.turns = Math.min(ElectroGeometry.MOST_TURNS, post.turns + 1); send(line, CircuitPayload.OPEN); return; }
        if (line.posts.size() >= MOST) line.posts.removeFirst();
        line.posts.add(new Post(t));
        send(line, CircuitPayload.OPEN);
    }

    /** Who is on it now. */
    public static List<LivingEntity> on(GiftedMob g) {
        Line line = LINES.get(g.mob.getUUID());
        return line == null ? List.of() : line.posts.stream().map(p -> p.body).toList();
    }

    /** Takes everyone farther than {@code reach} from its owner off it: the edge of the ring a Dead Short is drawn with. */
    static void within(GiftedMob g, double reach) {
        Line line = LINES.get(g.mob.getUUID());
        if (line != null && line.posts.removeIf(p -> p.body.distanceToSqr(g.mob) > reach * reach)) {
            if (line.posts.isEmpty()) drop(g); else send(line, CircuitPayload.OPEN);
        }
    }

    /**
     * Closes it: the white front leaves now, and everyone still on it is struck when it is back, {@link ElectroGeometry#CLOSE_FRONT}
     * ticks on, for {@code damage} and {@link #EACH} more for each other body. {@code spared} were struck by what closed it.
     */
    static void close(GiftedMob g, float damage, Set<LivingEntity> spared) {
        Line line = LINES.get(g.mob.getUUID());
        if (line == null || line.due >= 0 || line.posts.isEmpty()) return;
        line.due = ElectroGeometry.CLOSE_FRONT;
        line.damage = damage * (1 + EACH * (line.posts.size() - 1));
        line.spared = spared;
        send(line, CircuitPayload.CLOSING);
        MobMoves.sound(g.level(), g.mob.position(), ModSounds.ELECTRO_ZAP.get(), 1, 1.3F);
    }

    /** Lets it go: nobody is struck. */
    static void drop(GiftedMob g) {
        Line line = LINES.remove(g.mob.getUUID());
        if (line == null) return;
        line.posts.clear();
        send(line, CircuitPayload.OPEN);
    }

    /** How many are open now; and all of them let go, for the console. */
    public static int lines() { return LINES.size(); }
    public static int dropAll() { int n = LINES.size(); for (Line line : List.copyOf(LINES.values())) drop(line.owner); return n; }

    private static void send(Line line, int phase) {
        List<CircuitPayload.Post> posts = line.posts.stream().map(p -> new CircuitPayload.Post(p.body.getId(), p.body.getBoundingBox().getCenter(), p.turns, false)).toList();
        var mob = line.owner.mob;
        var payload = new CircuitPayload(mob.getId(), phase, false, posts);
        // Nobody tracks an owner who has left the world, and its line still has to go out for whoever was watching.
        if (mob.isRemoved()) PacketDistributor.sendToPlayersNear(line.owner.level(), null, mob.getX(), mob.getY(), mob.getZ(), 160, payload);
        else PacketDistributor.sendToPlayersTrackingEntity(mob, payload);
    }

    /** Whether its owner can still hold one up: here, standing, with its power on. */
    private static boolean holds(GiftedMob g) {
        return g.mob.isAlive() && !g.mob.isRemoved() && !g.staggered() && !Dampening.dampened(g.mob) && !GuardianDown.down(g.mob)
                && !com.jayptucker.heroesevolved.cryo.CryoService.isFrozen(g.mob);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (LINES.isEmpty()) return;
        for (Line line : List.copyOf(LINES.values())) {
            GiftedMob g = line.owner;
            if (!(g.mob.level() instanceof ServerLevel level) || level.getServer() != event.getServer()) continue;
            if (!holds(g)) { drop(g); continue; }
            // Its owner held in stopped time: the line hangs where it is.
            if (com.jayptucker.heroesevolved.time.TimeStopService.isStopped(g.mob)) continue;
            if (line.due >= 0) { if (--line.due <= 0) strike(line, level); continue; }
            if (--line.left <= 0) { drop(g); continue; }
            if (prune(line)) { if (line.posts.isEmpty()) drop(g); else send(line, CircuitPayload.OPEN); }
        }
    }

    /** Whoever died, ran out of its reach or got something solid between them is off it. */
    private static boolean prune(Line line) {
        boolean changed = false;
        Entity from = line.owner.mob;
        for (Post post : List.copyOf(line.posts)) {
            LivingEntity body = post.body;
            post.hidden = line.owner.mob.hasLineOfSight(body) ? 0 : post.hidden + 1;
            if (!body.isAlive() || body.isRemoved() || body.level() != from.level() || body.distanceToSqr(from) > STRETCH * STRETCH || post.hidden > UNSEEN) {
                line.posts.remove(post);
                changed = true;
                if (body.isAlive() && body.level() == from.level()) MobMoves.sound(line.owner.level(), body.position(), ModSounds.ELECTRO_ZAP.get(), .5F, 1.8F);
            } else from = body;
        }
        return changed;
    }

    /** The front is home: all of it at once. */
    private static void strike(Line line, ServerLevel level) {
        LINES.remove(line.owner.mob.getUUID());
        for (Post post : line.posts) {
            LivingEntity t = post.body;
            if (line.spared.contains(t) || !t.isAlive() || t.level() != level) continue;
            if (!MobMoves.hurt(line.owner, t, line.damage)) continue;
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 2));
            Vec3 at = MobMoves.chest(t);
            ElectroGeometry.show(level, Piece.ELECTRO_PULSE, at, at, .8, null);
            CameraShakePayload.sendAround(level, at, 6, .35F, 6);
        }
        Vec3 middle = line.posts.isEmpty() ? line.owner.mob.position() : line.posts.getFirst().body.position();
        MobMoves.sound(level, middle, ModSounds.ELECTRO_BOLT.get(), 1 + .2F * line.posts.size(), 1);
        // Spent: the stroke is still fading on every screen, and the waiting line must not come back under it.
        line.posts.clear();
        send(line, CircuitPayload.OPEN);
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) { LINES.clear(); }
}

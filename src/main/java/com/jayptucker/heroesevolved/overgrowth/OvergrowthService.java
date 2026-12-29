package com.jayptucker.heroesevolved.overgrowth;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Soaring;
import com.jayptucker.heroesevolved.newpower.Together;
import com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.Kind;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.ability.Targeting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.overgrowth.Bark.BARK;

/**
 * Overgrowth: what you plant goes on growing until you pick it. The one door in for the five core moves; each reads how
 * its key was pressed ({@link Press}) and starts the matching cast in {@link Burr}, {@link Tendril}, {@link Spring},
 * {@link Hedge} or {@link Tree}. Burr and Tendril together with three buds open is <b>Gone Wild</b> ({@link Wild}), and
 * Spring is how a wild one picks themselves.
 */
public final class OvergrowthService {
    /** What a planter is doing for as long as it lasts, sent with their bark ({@code Reserve.flags}) and drawn live. */
    public static final int FEEDING = 0, RUNNING = 1, DRIFTING = 2, WOODEN = 3, MAST = 4, IN_FLOWER = 5, COILING = 6, SPRINGING = 7, WALKING = 8;

    public enum Move {
        BURR("burr"), TENDRIL("tendril"), SPRING("spring"), HEDGE("hedge"), TREE("tree");
        public final String key;
        Move(String key) { this.key = "overgrowth_" + key; }
    }

    private static final Map<UUID, Integer> FLAGS = new HashMap<>();

    private OvergrowthService() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, "overgrowth_" + node); }

    static void flag(ServerPlayer p, int bit, boolean on) {
        int was = FLAGS.getOrDefault(p.getUUID(), 0), now = on ? was | 1 << bit : was & ~(1 << bit);
        if (now == was) return;
        FLAGS.put(p.getUUID(), now);
        BARK.sync(p, true);
    }
    static boolean flagged(ServerPlayer p, int bit) { return (FLAGS.getOrDefault(p.getUUID(), 0) >> bit & 1) != 0; }
    static int flags(ServerPlayer p) {
        return FLAGS.getOrDefault(p.getUUID(), 0) | (Soaring.riding(p, Soaring.Kind.RUNNER) ? 1 << RUNNING : 0) | (Garden.ripening(p) ? 1 << IN_FLOWER : 0);
    }

    // ---- The keys

    public static boolean canUse(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        if (!NewPowers.wields(p, NewPowers.OVERGROWTH) || p.isSpectator()) return false;
        // The wood has closed over them: nothing, unless they are Still in There.
        if (Wild.wooden(p) && !has(p, "still_in_there")) { say(p, "overgrowth.heroesevolved.wooden"); return false; }
        if (move == Move.SPRING && Garden.crop(p).isEmpty() && !LivingBridge.looking(p)) { say(p, "overgrowth.heroesevolved.nothing_planted"); return false; }
        return true;
    }

    /** Free, before any cost: marks the key as down, and is where Burr and Tendril together go wild and Spring picks the planter. */
    public static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        if (move == Move.SPRING && BARK.surging(p)) return BARK.endSurge(p);
        if ((move == Move.BURR && Press.held(p, Move.TENDRIL.key) || move == Move.TENDRIL && Press.held(p, Move.BURR.key)) && BARK.ready(p)) {
            Casts.stop(p, Burr.Sow.class); Casts.stop(p, Tendril.Reach.class);
            return BARK.surge(p, false);
        }
        return false;
    }

    public static boolean press(AbilityUseContext c, Move move) { return press(c.player(), move); }
    static boolean press(ServerPlayer p, Move move) {
        Press how = Press.of(p);
        boolean cast = switch (move) {
            case BURR -> Burr.press(p, how);
            case TENDRIL -> Tendril.press(p, how);
            case SPRING -> Spring.press(p, how);
            case HEDGE -> Hedge.press(p, how);
            case TREE -> Tree.press(p, how);
        };
        if (cast && how == Press.DODGE) Press.spend(p);
        return cast;
    }

    public static void release(ServerPlayer p, Move move) { Press.up(p, move.key); }

    // ---- Shared by the moves

    static int level(ServerPlayer p) { return NewPowers.level(p, NewPowers.OVERGROWTH); }
    static double damage(ServerPlayer p, double base) { return base * NewPowers.grown(level(p)) * BARK.strength(p); }
    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }
    static void say(ServerPlayer p, String key) { com.jayptucker.heroesevolved.ability.service.PowerFeedback.say(p, Component.translatable(key)); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) { p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound) { SetPiecePayload.sendSeeded(p.serverLevel(), piece, from, to, (float) scale, bound, 0, p.getRandom().nextInt(4096) << 8); }
    /** {@code seed}: the piece's own meaning in its low eight bits. */
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound, int seed) { SetPiecePayload.sendSeeded(p.serverLevel(), piece, from, to, (float) scale, bound, 0, seed); }
    static void shake(ServerPlayer p, Vec3 at, double radius, float strength, int ticks) { CameraShakePayload.sendAround(p.serverLevel(), at, radius, strength, ticks); }
    static Vec3 hand(ServerPlayer p) { return StyleHits.hand(p, 1, true); }
    static Vec3 ground(ServerPlayer p, Vec3 at) { return StyleOps.ground(p.serverLevel(), at); }
    /** The ground they look at, within {@code range} and no nearer than {@code least}. */
    static Vec3 aimed(ServerPlayer p, double range, double least) {
        Vec3 at = StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), range).subtract(p.getLookAngle().scale(.25));
        Vec3 flat = at.subtract(p.position()).multiply(1, 0, 1);
        if (flat.length() < least) at = p.position().add(StyleHits.level(p).scale(least)).add(0, .4, 0);
        return ground(p, at.add(0, .2, 0));
    }

    /** Whom a press means: whoever the last dodge slipped, else who they look at. One Root reaches past its range, beside any plant of theirs. */
    static LivingEntity target(ServerPlayer p, double range, Press how) {
        if (how == Press.DODGE) {
            LivingEntity evaded = Press.evaded(p);
            if (evaded != null && evaded.distanceToSqr(p) < range * range) return evaded;
        }
        LivingEntity seen = Targeting.livingEntityInSight(p, range, t -> Casts.foe(p, t));
        if (seen != null) return seen;
        seen = StyleHits.aimed(p, range, .9);
        if (seen != null || !oneRoot(p)) return seen;
        LivingEntity far = StyleHits.aimed(p, GrowthGeometry.LEFT, 1.2);
        return far != null && !Garden.near(p.level(), far.position(), range * .6).isEmpty() ? far : null;
    }
    /** Standing still beside a plant of theirs with One Root learned: the whole garden is one place. */
    static boolean oneRoot(ServerPlayer p) {
        return has(p, "one_root") && OvergrowthNodes.stood(p) >= 12 && Garden.of(p).stream().anyMatch(g -> g.distance(p.position()) < 3);
    }
    /** Where something planted at {@code at} is planted from: the feet, or with One Root the nearest plant to it. */
    static Vec3 rooted(ServerPlayer p, Vec3 at, double range) {
        Vec3 feet = ground(p, p.position().add(StyleHits.level(p).scale(.7)).add(0, .3, 0));
        if (p.position().distanceTo(at) <= range + 2 || !oneRoot(p)) return feet.distanceTo(p.position()) > 3 ? p.position() : feet;
        return Garden.of(p).stream().min(Comparator.comparingDouble(g -> g.distance(at))).map(g -> g.root).orElse(feet);
    }

    static Casts.Cast later(ServerPlayer p, int ticks, Runnable then) {
        return Casts.start(new Casts.Cast(p, NewPowers.OVERGROWTH) {
            @Override protected boolean loose() { return true; }
            @Override protected boolean tick() { if (age < ticks) return true; then.run(); return false; }
        });
    }

    /** A thorn's hurt: it doesn't shove them about. */
    static void prick(ServerPlayer p, LivingEntity t, double damage) {
        if (!Garden.foe(p, t)) return;
        Vec3 v = t.getDeltaMovement();
        Casts.hurt(p, t, damage);
        t.setDeltaMovement(v);
        t.hurtMarked = false;
    }
    /** Struck: hurt, and the struck face answers with leaves and a ring of splinters on its plane. */
    static void strike(ServerPlayer p, LivingEntity t, double damage, Vec3 from, double size) {
        if (!Garden.foe(p, t)) return;
        Casts.hurt(p, t, damage);
        answer(p, t, from, size);
    }
    static void answer(ServerPlayer p, LivingEntity t, Vec3 from, double size) {
        Vec3 c = Casts.centre(t), way = from.subtract(c);
        way = way.lengthSqr() < 1e-4 ? new Vec3(0, 1, 0) : way.normalize();
        Vec3 at = c.add(way.scale(t.getBbWidth() * .5));
        show(p, Piece.OG_STRUCK, at, at.add(way), size, null);
        sound(p, at, SoundEvents.CHERRY_WOOD_HIT, .8F, .8F + p.getRandom().nextFloat() * .3F);
    }
    static void haul(ServerPlayer p, Vec3 velocity) { StyleMotion.push(p, velocity); p.resetFallDistance(); StyleMotion.cushion(p, 60); }

    // ---- What other powers do to a garden

    /** Sunborn: whatever of theirs or a friend's a Sunspot touches is ripe at once. */
    public static void sunlit(ServerPlayer by, Vec3 at, double radius) {
        if (!Garden.any()) return;
        for (Plant g : Garden.near(by.level(), at, radius)) {
            if (g.ripe() || !g.kind.counted || !Garden.friend(g.p, by)) continue;
            while (!g.ripe() && g.feed()) { }
            show(g.p, Piece.OG_SPROUT, g.heart(), g.heart().add(0, 1, 0), 1.4, null);
            say(g.p, "overgrowth.heroesevolved.sunlit");
            Together.did(by, NewPowers.SUNBORN, g.p, NewPowers.OVERGROWTH, "full_sun");
        }
    }
    /** Aurora: burrs ride on her Lodes from beside a friend's plants, and every foe a Lode cuts is planted. */
    public static void cut(ServerPlayer aurora, LivingEntity foe) {
        if (!Garden.any() || !foe.isAlive()) return;
        for (Plant g : Garden.near(aurora.level(), aurora.position(), 6)) {
            if (!g.kind.counted || !Garden.friend(g.p, aurora)) continue;
            if (Burr.on(g.p, foe) != null) return;
            Burr burr = new Burr(g.p, foe, Burr.somewhere(g.p, foe));
            burr.counts = false;
            Garden.plant(burr);
            Together.did(aurora, NewPowers.AURORA, g.p, NewPowers.OVERGROWTH, "flying_seeds");
            return;
        }
    }

    // ---- The world ticking

    public static void tick(MinecraftServer server) {
        BARK.tick(server);
        Garden.tick(server);
        Wild.tick(server);
        OvergrowthNodes.tick(server);
        Runner.tick(server);
        Finds.tick(server);
    }

    public static void forget(ServerPlayer p) {
        Garden.forget(p);
        Wild.stop(p);
        Runner.forget(p);
        OvergrowthNodes.forget(p);
        WillowStyle.STYLE.forget(p);
        FLAGS.remove(p.getUUID());
        BARK.forget(p);
    }
    public static void clear() {
        Garden.clear(); Tendril.clear(); Wild.clear(); Runner.clear(); OvergrowthNodes.clear(); Finds.clear();
        FLAGS.clear();
        BARK.clear();
    }

    /** One shoot has come up between their fingers; then the whole place goes green at once, and it is on their side. */
    /** All of it goes green at once, round {@code at}: what {@link OvergrowthWakes} comes to. */
    static void greens(ServerPlayer p, Vec3 at) {
        show(p, Piece.OG_AWAKEN, at, at.add(0, 1, 0), 7, p);
        for (LivingEntity t : StyleHits.foes(p, at.add(0, 1, 0), 7)) {
            strike(p, t, damage(p, 5), at.add(0, 1, 0), 1.2);
            Casts.move(t, t.position().subtract(at).multiply(1, 0, 1).normalize().scale(.9).add(0, .45, 0));
            if (Burr.on(p, t) == null) Garden.plant(new Burr(p, t, Burr.somewhere(p, t)));
        }
        Hedge ring = Hedge.ring(p, ground(p, at.add(0, .3, 0)), GrowthGeometry.RING_WIDE + 1, false);
        ring.growth = GrowthGeometry.RIPE;
        Garden.plant(ring);
        Regrowth.round(p, at, 9);
        sound(p, at, SoundEvents.SPORE_BLOSSOM_PLACE, 1.6F, .7F);
        sound(p, at, SoundEvents.ROOTED_DIRT_BREAK, 1.6F, .5F);
        shake(p, at, 16, .35F, 10);
    }

    /** Whether a kind is one that anybody at all may use as they find it: a way across, a bough, a fruit. */
    static boolean open(Kind kind) { return kind == Kind.RUNNER || kind == Kind.LINE || kind == Kind.BOUGH || kind == Kind.TRELLIS || kind == Kind.FRUIT; }
}

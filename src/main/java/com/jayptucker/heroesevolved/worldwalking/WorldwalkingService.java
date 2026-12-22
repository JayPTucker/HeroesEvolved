package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.worldwalking.Shards.SHARDS;

/**
 * Worldwalking: Hiro's blade, broken into the bearer at the border of two worlds, so that what it cuts opens on the old
 * one. The one door in for the five core moves; each reads how its key was pressed ({@link Press}) and starts the matching
 * cast in {@link DrawingCut}, {@link StepAside}, {@link Sheathe}, {@link Exile} or {@link BorrowedGround}, or, with the
 * whole sword in hand, {@link WholeSword}. Drawing Cut and Step Aside together with every shard cracked is Shatterpoint.
 */
public final class WorldwalkingService {
    /** What a bearer is doing for as long as it lasts, sent with their shards and drawn live ({@code setpiece/WorldwalkingBody}). */
    public static final int DRAWN = 0, PIECES = 1, WALKING = 2, HANGING = 3, WHOLE = 4, GUARDING = 5, CHOOSING = 6, SKIPPING = 7, LISTENING = 8, UNBROKEN = 9, LOADED = 10, PLANTED = 11, HOLDING = 12;
    /** How long the shards stay in the hand as a blade after a cut. */
    public static final int DRAWN_TICKS = 100;

    public enum Move {
        CUT("drawing_cut"), STEP("step_aside"), SHEATHE("sheathe"), EXILE("exile"), GROUND("borrowed_ground");
        public final String key;
        Move(String key) { this.key = "worldwalking_" + key; }
    }

    private static final Map<UUID, Integer> FLAGS = new HashMap<>();
    /** Until when the blade stays drawn, and how many cuts have been made in a row (which way the next one falls). */
    private record Drawn(ServerPlayer p, long until) {}
    private static final Map<UUID, Drawn> DRAWN_UNTIL = new HashMap<>();
    private static final Map<UUID, Integer> CUTS = new HashMap<>();

    private WorldwalkingService() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, "worldwalking_" + node); }

    static void flag(ServerPlayer p, int bit, boolean on) {
        int was = FLAGS.getOrDefault(p.getUUID(), 0), now = on ? was | 1 << bit : was & ~(1 << bit);
        if (now == was) return;
        FLAGS.put(p.getUUID(), now);
        SHARDS.sync(p, true);
    }
    static boolean flagged(ServerPlayer p, int bit) { return (FLAGS.getOrDefault(p.getUUID(), 0) >> bit & 1) != 0; }
    static int flags(ServerPlayer p) { return FLAGS.getOrDefault(p.getUUID(), 0); }

    // ---- The keys

    public static boolean canUse(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        if (!NewPowers.wields(p, NewPowers.WORLDWALKING) || p.isSpectator()) return false;
        if (SHARDS.spent(p)) { say(p, "worldwalking.heroesevolved.in_pieces"); return false; }
        if (Walk.walking(p)) return move == Move.STEP;
        return true;
    }

    /** Free, before any cost: marks the key as down, and is where Drawing Cut and Step Aside together break on purpose. */
    public static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        if (move == Move.STEP && Walk.walking(p)) { Walk.leave(p); return true; }
        // Throwing out whoever is in there is the end of the exile that put them in: it costs nothing and never waits.
        if (move == Move.EXILE && Exile.throwOut(p)) return true;
        if (move == Move.CUT && Press.held(p, Move.STEP.key) || move == Move.STEP && Press.held(p, Move.CUT.key)) {
            if (SHARDS.surging(p)) { SHARDS.endSurge(p); return true; }
            if (SHARDS.ready(p)) {
                Casts.stop(p, DrawingCut.Cut.class); Casts.stop(p, StepAside.Scatter.class);
                return SHARDS.surge(p, false);
            }
        }
        return false;
    }

    public static boolean press(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        OldLand.use(p);
        if (WholeSword.drawn(p)) return WholeSword.press(p, move);
        Press how = Press.of(p);
        boolean cast = switch (move) {
            case CUT -> DrawingCut.press(p, how);
            case STEP -> StepAside.press(p, how);
            case SHEATHE -> Sheathe.press(p, how);
            case EXILE -> Exile.press(p, how);
            case GROUND -> BorrowedGround.press(p, how);
        };
        if (cast && how == Press.DODGE) Press.spend(p);
        return cast;
    }

    public static void release(ServerPlayer p, Move move) { Press.up(p, move.key); }

    // ---- Shared by the moves

    static int level(ServerPlayer p) { return NewPowers.level(p, NewPowers.WORLDWALKING); }
    /** A cut's damage: grown by Level, and by how much of the blade is home. */
    static double damage(ServerPlayer p, double base) { return base * NewPowers.grown(level(p)) * SHARDS.edge(p) * SHARDS.strength(p) * Heartbeat.edge(p); }
    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }
    static void say(ServerPlayer p, String key) { p.displayClientMessage(Component.translatable(key), true); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) { p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound) { SetPiecePayload.send(p.serverLevel(), piece, from, to, (float) scale, bound); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound, int seed) { SetPiecePayload.sendSeeded(p.serverLevel(), piece, from, to, (float) scale, bound, 0, seed); }
    static void shake(ServerPlayer p, Vec3 at, double radius, float strength, int ticks) { CameraShakePayload.sendAround(p.serverLevel(), at, radius, strength, ticks); }
    static Vec3 hand(ServerPlayer p, boolean main) { return StyleHits.hand(p, 1, main); }
    static Vec3 aim(ServerPlayer p, double range) { return StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), range); }
    /** Which way a hanging seam runs when nothing says: upright, leaning a little. */
    static Vec3 upright(ServerPlayer p) { return new Vec3(0, 1, 0).add(StyleHits.right(StyleHits.level(p)).scale(.35)).normalize(); }

    static Casts.Cast later(ServerPlayer p, int ticks, Runnable then) {
        return new Casts.Cast(p, NewPowers.WORLDWALKING) {
            @Override protected boolean loose() { return true; }
            @Override protected boolean tick() { if (age < ticks) return true; then.run(); return false; }
        };
    }

    /** The blade is in the hand: its pieces fly together there, and stay until it has been quiet a while. */
    static void draw(ServerPlayer p) { DRAWN_UNTIL.put(p.getUUID(), new Drawn(p, Reserve.now(p) + DRAWN_TICKS)); flag(p, DRAWN, true); }
    static void sheathed(ServerPlayer p) { DRAWN_UNTIL.remove(p.getUUID()); flag(p, DRAWN, false); }

    /** Which cut comes next in a run of them: up from the hip where the blade waits, down from the shoulder, then back across. */
    static int nextCut(ServerPlayer p) { int n = CUTS.merge(p.getUUID(), 1, Integer::sum); return (n - 1) % 3; }
    /** The slant each of those leaves, in degrees across the look, for a right-handed cut ({@link #slanted}). */
    static final double[] SLANTS = {-48, 52, 4};

    static double slanted(ServerPlayer p, double slant) { return p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? slant : -slant; }

    /** A blade's hit: hurt, and the pane of broken glass on the struck face. */
    static void strike(ServerPlayer p, LivingEntity t, double damage, Vec3 from) {
        if (!Casts.foe(p, t)) return;
        Vec3 at = Casts.centre(t), way = from.subtract(at);
        way = way.lengthSqr() < 1e-4 ? new Vec3(0, 1, 0) : way.normalize();
        Casts.hurt(p, t, damage);
        answer(p, at.add(way.scale(t.getBbWidth() * .5)), way, Math.clamp(t.getBbWidth() * .75, .45, 1.6));
        SHARDS.longer(p, !t.isAlive() && has(p, "breaking_point") ? 80 : 0);
    }
    static void answer(ServerPlayer p, Vec3 at, Vec3 normal, double size) {
        show(p, Piece.WW_STRUCK, at, at.add(normal.normalize()), size, null, p.getRandom().nextInt(900));
        sound(p, at, SoundEvents.GLASS_BREAK, .45F, 1.5F + p.getRandom().nextFloat() * .3F);
    }

    // ---- What the shards and seams tell

    static void cracked(ServerPlayer p, int now, int of) {
        sound(p, p.position(), SoundEvents.GLASS_BREAK, .5F, .6F + .5F * now / of);
        if (now >= of) say(p, "worldwalking.heroesevolved.all_cracked");
    }
    static void shatterpoint(ServerPlayer p) {
        pose(p, ArmPose.WW_SHATTERPOINT, 24);
        show(p, Piece.WW_BREAK, Shards.heart(p), Shards.heart(p).add(0, 1, 0), 2.2, p, 1);
        sound(p, p.position(), SoundEvents.GLASS_BREAK, 1.4F, .5F);
        sound(p, p.position(), SoundEvents.BEACON_ACTIVATE, .8F, 1.6F);
        shake(p, p.position(), 14, .3F, 8);
        Heartbeat.quicken(p);
    }
    /** Something went in {@code in} and came out of {@code out}. */
    /** Something went in one seam and came out of another: the panes ring, and it counts toward evolving. */
    static void passed(Seams.Seam in, Seams.Seam out) {
        rang(in, out);
        if (in != out) counted(in.owner);
    }
    /** One more thing sent through their seams: the Evolved trial. */
    static void counted(ServerPlayer p) { com.jayptucker.heroesevolved.progression.EvolutionTrials.advance(p, NewPowers.WORLDWALKING); }
    static void rang(Seams.Seam in, Seams.Seam out) {
        ServerPlayer p = in.owner;
        show(p, Piece.WW_PASS, in.at(), in.at().add(in.along), in.length, null, 0);
        show(p, Piece.WW_PASS, out.at(), out.at().add(out.along), out.length, null, 1);
        sound(p, in.at(), SoundEvents.AMETHYST_CLUSTER_BREAK, .8F, .7F);
        sound(p, out.at(), SoundEvents.AMETHYST_CLUSTER_BREAK, .8F, 1.3F);
    }
    static void swallowed(ServerPlayer p, Projectile shot) { sound(p, shot.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, .9F, .7F); }

    /** Which way something of {@code by}'s leaves {@code from}: at the foe the bearer means, else the way they look. */
    static Vec3 aimFrom(ServerPlayer p, Vec3 from, Entity by) {
        LivingEntity foe = StyleHits.foes(p, from, 28).stream().filter(t -> StyleHits.exposed(p, from, Casts.centre(t)))
                .min(Comparator.comparingDouble(t -> t.position().distanceTo(from) * (1.4 - Casts.centre(t).subtract(p.getEyePosition()).normalize().dot(p.getLookAngle())))).orElse(null);
        return foe != null ? Casts.centre(foe).add(0, foe.getBbHeight() * .15, 0).subtract(from) : p.getLookAngle();
    }

    // ---- The world ticking

    public static void tick(MinecraftServer server) {
        SHARDS.tick(server);
        OldLand.tick(server);
        Seams.tick(server);
        Walk.tick(server);
        Heartbeat.tick(server);
        WholeSword.tick(server);
        Doors.tick(server);
        Waymarks.tick(server);
        Glimpse.tick(server);
        Bearer.tick(server);
        for (Drawn d : java.util.List.copyOf(DRAWN_UNTIL.values())) if (Reserve.now(d.p) > d.until && !WholeSword.drawn(d.p)) { sheathed(d.p); CUTS.remove(d.p.getUUID()); }
        WorldwalkingNodes.tick(server);
    }

    public static void forget(ServerPlayer p) {
        Walk.stop(p);
        Exile.forget(p);
        WholeSword.forget(p);
        Doors.forget(p);
        Heartbeat.forget(p);
        WorldwalkingNodes.forget(p);
        ShardStyle.STYLE.forget(p);
        Seams.forget(p);
        OldLand.forget(p);
        FLAGS.remove(p.getUUID()); DRAWN_UNTIL.remove(p.getUUID()); CUTS.remove(p.getUUID());
        SHARDS.forget(p);
    }
    public static void clear() {
        Walk.clear(); Exile.clear(); BorrowedGround.clear(); WholeSword.clear(); Doors.clear(); Waymarks.clear(); Glimpse.clear(); Bearer.clear(); Heartbeat.clear(); WorldwalkingNodes.clear(); Seams.clear(); OldLand.clear();
        FLAGS.clear(); DRAWN_UNTIL.clear(); CUTS.clear();
        SHARDS.clear();
    }

    /** The shards tear out on their own and cut the blow away; for a moment, through the cut, home. */
    public static void awaken(ServerPlayer p) {
        SHARDS.fill(p);
        OldLand.use(p);
        draw(p);
        Vec3 way = StyleHits.level(p), at = p.getEyePosition().add(way.scale(2)).add(0, -.2, 0);
        for (LivingEntity t : StyleHits.foes(p, p.position().add(0, 1, 0), 6)) {
            strike(p, t, damage(p, 5), p.getEyePosition());
            Casts.move(t, t.position().subtract(p.position()).normalize().scale(1.1).add(0, .35, 0));
        }
        show(p, Piece.WW_BREAK, Shards.heart(p), Shards.heart(p).add(0, 1, 0), 2.6, p, 1);
        Seams.open(p, at, upright(p), 4.4, WorldwalkingGeometry.WIDEST, false, SHARDS.send(p), 200);
        sound(p, at, SoundEvents.GLASS_BREAK, 1.4F, .5F);
        sound(p, at, SoundEvents.TRIDENT_RIPTIDE_3.value(), .8F, 1.2F);
    }
}

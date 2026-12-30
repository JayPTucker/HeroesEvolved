package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.sounds.PowerCue;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Heavyweight: what you lift, you weigh. The one door in for the five core moves; each reads how its key was pressed
 * ({@link Press}) and starts the matching cast in {@link TakeHold}, {@link Hurl}, {@link ComeDown}, {@link Barge} or
 * {@link GotIt}. What they all ask is {@link Load#weight}. Take Hold and Hurl together, with every place full, is One More.
 */
public final class HeavyweightService {
    /** What a wielder is doing for as long as it lasts, sent with their weights and drawn live. */
    public static final int LIGHT = 0, SHIELD = 1, STRAIN = 2, BUCKLED = 3, SPIN = 4, CLIMB = 5, PLOUGH = 6, ROOF = 7, BARGE = 8, RIDE = 9,
            SOFT = 10, STEADY = 11, HOUSE = 12, END = 13, READY = 14, PIN = 15, FIST = 16, FIST_HOT = 17;

    public enum Move {
        HOLD("take_hold"), HURL("hurl"), DOWN("come_down"), BARGE("barge"), GOT("got_it");
        public final String key;
        Move(String key) { this.key = "heavyweight_" + key; }
    }

    private static final Map<UUID, Integer> FLAGS = new HashMap<>();

    private HeavyweightService() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, "heavyweight_" + node); }

    static void flag(ServerPlayer p, int bit, boolean on) {
        int was = FLAGS.getOrDefault(p.getUUID(), 0), now = on ? was | 1 << bit : was & ~(1 << bit);
        if (now == was) return;
        FLAGS.put(p.getUUID(), now);
        Weights.WEIGHTS.sync(p, true);
    }
    static int flags(ServerPlayer p) { return FLAGS.getOrDefault(p.getUUID(), 0); }

    // ---- The keys

    public static boolean canUse(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        if (!NewPowers.wields(p, NewPowers.HEAVYWEIGHT) || p.isSpectator()) return false;
        // A house takes both hands.
        if (WholeHouse.busy(p)) { say(p, "heavyweight.heroesevolved.house_hands"); return false; }
        // Under all of it there is only the ground; From the Knees keeps the hands.
        if (Weights.WEIGHTS.spent(p) && !(move == Move.HOLD && has(p, "from_the_knees"))) { say(p, "heavyweight.heroesevolved.buckled"); return false; }
        if (Load.heldBy(p) != null && move != Move.HURL) return Load.heldBy(p).kind == Load.Kind.FRIEND;
        return true;
    }

    /** Free, before any cost: marks the key as down, and is where Take Hold and Hurl together start or end One More. */
    public static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        if (WholeHouse.busy(p)) return false;
        if (move == Move.HOLD && ArmWrestle.pull(p)) return true;
        if (move == Move.DOWN && ComeDown.again(p)) return true;
        if (move == Move.HOLD && Press.held(p, Move.HURL.key) || move == Move.HURL && Press.held(p, Move.HOLD.key)) {
            if (Weights.WEIGHTS.surging(p)) { Weights.WEIGHTS.endSurge(p); return true; }
            if (Weights.WEIGHTS.ready(p)) {
                Casts.stop(p, TakeHold.Pull.class); Casts.stop(p, Hurl.Whirl.class); Casts.stop(p, Hurl.Throw.class);
                return Weights.WEIGHTS.surge(p, false);
            }
        }
        return move == Move.HURL && ClapCloud.clap(p);
    }

    public static boolean press(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press how = Press.of(p);
        boolean cast = switch (move) {
            case HOLD -> TakeHold.press(p, how);
            case HURL -> Hurl.press(p, how);
            case DOWN -> ComeDown.press(p, how);
            case BARGE -> Barge.press(p, how);
            case GOT -> GotIt.press(p, how);
        };
        if (cast && how == Press.DODGE) Press.spend(p);
        return cast;
    }
    public static void release(ServerPlayer p, Move move) { Press.up(p, move.key); }

    // ---- Shared by the moves

    static int level(ServerPlayer p) { return NewPowers.level(p, NewPowers.HEAVYWEIGHT); }
    /** A blow of {@code base}, with what they weigh behind it. */
    static double damage(ServerPlayer p, double base) { return damage(p, base, Load.weight(p)); }
    static double damage(ServerPlayer p, double base, double weight) { return base * NewPowers.grown(level(p)) * (1 + HeavyweightGeometry.BLOW * weight); }
    /** How much further a shove goes with that weight behind it. */
    static double shove(double weight) { return 1 + .07 * Math.min(12, weight); }

    /** Foes near a point, never what is on your own shoulder. */
    static List<LivingEntity> foes(ServerPlayer p, Vec3 at, double radius) {
        List<LivingEntity> out = new java.util.ArrayList<>(StyleHits.foes(p, at, radius));
        out.removeIf(t -> Load.holds(p, t));
        return out;
    }

    /** One blow, drawn as the slabs that landed: {@code weight} of them, one after another. */
    static void strike(ServerPlayer p, LivingEntity t, double damage, Vec3 along, double weight) {
        Casts.hurt(p, t, damage);
        Vec3 at = Casts.centre(t);
        show(p, Piece.HEAVY_SMACK, at, at.add(along.lengthSqr() < 1e-6 ? new Vec3(0, 1, 0) : along.normalize()), Math.clamp(t.getBbHeight() / 1.9, .6, 2.5), null, (int) Math.round(Math.clamp(weight, 0, 16)));
    }
    /** Where the ground gives way under something heavy: a dent, its rim up, everyone in it thrown. */
    static void dent(ServerPlayer p, Vec3 at, double radius, double weight) { dent(p, at, radius, weight, false); }
    /** {@code bare}: only what it does to the ground. The slabs land on the middle of it, and somebody may be standing there to be seen. */
    static void dent(ServerPlayer p, Vec3 at, double radius, double weight, boolean bare) {
        Vec3 floor = Ground.floor(p.serverLevel(), at, 3);
        show(p, Piece.HEAVY_DENT, floor, floor, radius, null, (int) Math.round(Math.clamp(weight, 0, 16)) | (bare ? HeavyweightGeometry.BARE : 0));
        thud(p, floor, weight);
        shake(p, floor, radius + 14, (float) Math.clamp(.25 + weight * .07, .25, 1.1), 7 + (int) Math.min(6, weight));
    }
    /** What weight sounds like: no crack, no boom, a door slammed far underground. */
    static void thud(ServerPlayer p, Vec3 at, double weight) {
        float w = (float) Math.clamp(weight, 0, 12);
        sound(p, at, cue(PowerCue.IMPACT), .8F + w * .06F, 1.12F - w * .035F);
    }

    static SoundEvent cue(PowerCue cue) { return com.jayptucker.heroesevolved.sounds.ModSounds.POWER_CUES.get(PowerCue.event("heavyweight", cue)).get(); }
    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }
    static void say(ServerPlayer p, String key) { if (key != null && !key.isEmpty()) com.jayptucker.heroesevolved.ability.service.PowerFeedback.say(p, Component.translatable(key)); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) { p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound) { SetPiecePayload.send(p.serverLevel(), piece, from, to, (float) scale, bound); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound, int seed) { SetPiecePayload.sendSeeded(p.serverLevel(), piece, from, to, (float) scale, bound, 0, seed); }
    static void shake(ServerPlayer p, Vec3 at, double radius, float strength, int ticks) { CameraShakePayload.sendAround(p.serverLevel(), at, radius, strength, ticks); }
    static Vec3 aim(ServerPlayer p, double range) { return StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), range); }
    /** Between the two hands, out in front. */
    static Vec3 hands(ServerPlayer p) { return StyleHits.hand(p, 1, true).add(StyleHits.hand(p, 1, false)).scale(.5); }

    /** A held player kicking to get off: both feel it. */
    static void struggles(Load.Held h) {
        sound(h.owner, h.middle(), SoundEvents.PLAYER_ATTACK_WEAK, .8F, .8F);
        shake(h.owner, h.middle(), 3, .2F, 3);
    }

    /** What is held changed: the way they stand under it changes with it. */
    static void changed(ServerPlayer p) { Burden.refresh(p); }

    // ---- The world ticking

    public static void tick(MinecraftServer server) {
        Load.tick();
        GotIt.tick();
        Weights.WEIGHTS.tick(server);
        Burden.tick(server);
        HeavyweightNodes.tick(server);
        Ground.tick();
        for (ServerLevel level : server.getAllLevels()) { Stored.tick(level); WholeHouse.tick(level); }
    }

    /** Something far too big was coming down on them, and they put their hands up: it lands round them, not on them. */

    public static void forget(ServerPlayer p) {
        Load.forget(p);
        FLAGS.remove(p.getUUID());
        Burden.forget(p);
        HeavyweightNodes.forget(p);
        TakeHold.forget(p); GotIt.forget(p); ComeDown.forget(p);
        GrapplerStyle.STYLE.forget(p);
        Handholds.forget(p);
        Weights.WEIGHTS.forget(p);
    }

    public static void clear() {
        Handholds.clear(); TakeHold.clear(); GotIt.clear(); ComeDown.clear();
        Load.clear(); Stored.clear(); FLAGS.clear(); Burden.clear(); HeavyweightNodes.clear(); Weights.WEIGHTS.clear(); Ground.clear(); WholeHouse.clear();
    }
}

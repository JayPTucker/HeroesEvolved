package com.jayptucker.heroesevolved.entropy;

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
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntConsumer;

import static com.jayptucker.heroesevolved.entropy.EntropyGeometry.*;

/**
 * Entropy: what it touches gets old, and goes on getting old after the hand is gone ({@link Places} is where every edge
 * has got to, {@link Surfaces} the same for the ground and walls). The one door in for the five core moves; each reads how
 * its key was pressed ({@link Press}) and starts the matching cast in {@link Handprint}, {@link BareHand}, {@link GiveWay},
 * {@link HandItOn} or {@link OldGround}. Handprint and Bare Hand together, with every streak full, are Gone Grey ({@link Grey}).
 */
public final class EntropyService {
    /** What a wielder is doing for as long as it lasts, sent with their Grey and drawn live. */
    public static final int KEEPING = 0, PALMS = 1, LEANING = 2, WALKING = 3, KNEELING = 4, SCRAP = 5, STATUE = 6, SPOIL = 7, CLIMBING = 8, WAITING = 9, STEPPING = 10;

    public enum Move {
        PRINT("handprint", 1), HAND("bare_hand", 0), GIVE("give_way", 0), PASS("hand_it_on", 0), GROUND("old_ground", 2);
        public final String key;
        /** Streaks a press takes, whichever way it is pressed; Hand It On's differ and are asked for by the move itself. */
        public final int streaks;
        Move(String key, int streaks) { this.key = "entropy_" + key; this.streaks = streaks; }
    }

    private static final Map<UUID, Integer> FLAGS = new HashMap<>();

    private EntropyService() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, "entropy_" + node); }

    static void flag(ServerPlayer p, int bit, boolean on) {
        int was = FLAGS.getOrDefault(p.getUUID(), 0), now = on ? was | 1 << bit : was & ~(1 << bit);
        if (now == was) return;
        FLAGS.put(p.getUUID(), now);
        Grey.GREY.sync(p, true);
    }
    public static boolean flagged(ServerPlayer p, int bit) { return (FLAGS.getOrDefault(p.getUUID(), 0) & 1 << bit) != 0; }
    static int flags(ServerPlayer p) { return FLAGS.getOrDefault(p.getUUID(), 0); }

    // ---- The keys

    public static boolean canUse(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        if (!NewPowers.wields(p, NewPowers.ENTROPY) || p.isSpectator()) return false;
        // Taken Apart: the hands are down. It doesn't need them.
        if (TakenApart.waiting(p)) return false;
        if (move == Move.PRINT && Spoils.held(p) == null && !Grey.GREY.has(p, 1) && !HiddenHands.free(p)) { say(p, "entropy.heroesevolved.clean"); return false; }
        if (move == Move.GROUND && !Grey.GREY.has(p, move.streaks)) { say(p, "entropy.heroesevolved.clean"); return false; }
        return true;
    }

    /** Free, before any cost: marks the key as down, and is where Handprint and Bare Hand together start or end Gone Grey, or give it away. */
    public static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        if (move == Move.PRINT && Press.held(p, Move.HAND.key) || move == Move.HAND && Press.held(p, Move.PRINT.key)) {
            if (Grey.GREY.surging(p)) {
                LivingEntity foe = StyleHits.aimed(p, REACH + .6, .8);
                if (foe != null && Places.ages(p, foe)) return Grey.GREY.give(p, foe);
                // Too soon to be anything but the two keys that began it.
                if (Grey.now(p) - Grey.GREY.pool(p).surgeAt < 12) return true;
                Grey.GREY.endSurge(p);
                return true;
            }
            if (Grey.GREY.ready(p) || grace(p)) {
                Casts.stop(p, Handprint.Lay.class); Casts.stop(p, BareHand.Catch.class);
                // The first of the two keys has already given a streak to its print.
                Grey.GREY.pool(p).amount = Grey.GREY.capacity(p);
                return Grey.GREY.surge(p, false);
            }
        }
        return false;
    }
    /** The first key of the pair took a streak a moment ago: that still counts as full. */
    private static boolean grace(ServerPlayer p) {
        var pool = Grey.GREY.pool(p);
        return !Grey.GREY.surging(p) && !Places.worn(p) && pool.amount >= Grey.GREY.capacity(p) - 1 - 1e-6 && Grey.now(p) - pool.spentAt <= 6;
    }

    public static boolean press(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press how = Press.of(p);
        Dust.stir(p);
        boolean cast = switch (move) {
            case PRINT -> Handprint.press(p, how);
            case HAND -> BareHand.press(p, how);
            case GIVE -> GiveWay.press(p, how);
            case PASS -> HandItOn.press(p, how);
            case GROUND -> OldGround.press(p, how);
        };
        if (cast && how == Press.DODGE) Press.spend(p);
        return cast;
    }

    public static void release(ServerPlayer p, Move move) { Press.up(p, move.key); }

    /** Takes {@code n} streaks for a move that has just landed, or says the arms are clean. */
    static boolean pay(ServerPlayer p, int n) {
        if (!Grey.GREY.has(p, n)) { say(p, "entropy.heroesevolved.clean"); return false; }
        Grey.GREY.spend(p, n);
        return true;
    }

    // ---- Shared by the moves

    /** One thing done once, {@code ticks} from now, unless the wielder is stopped first. */
    static class Later extends Casts.Cast {
        final int at; final IntConsumer each; final boolean loose;
        Later(ServerPlayer p, int at, boolean loose, IntConsumer each) { super(p, NewPowers.ENTROPY); this.at = at; this.each = each; this.loose = loose; }
        @Override protected boolean tick() { each.accept(age); return age < at; }
        @Override protected boolean loose() { return loose; }
    }
    static void later(ServerPlayer p, int ticks, Runnable what) { Casts.start(new Later(p, ticks, false, age -> { if (age == ticks) what.run(); })); }
    /** As {@link #later}, but nothing done to the wielder stops it: it is already on its way. */
    static void after(ServerPlayer p, int ticks, Runnable what) { Casts.start(new Later(p, ticks, true, age -> { if (age == ticks) what.run(); })); }
    static void each(ServerPlayer p, int ticks, IntConsumer what) { Casts.start(new Later(p, ticks, true, what)); }

    /** Whoever the eye is on within {@code reach}, and which of the four places it is on. */
    public record Look(LivingEntity body, Place place, Vec3 at) {}
    static Look look(ServerPlayer p, double reach) {
        Vec3 eye = p.getEyePosition(), aim = p.getLookAngle();
        LivingEntity t = StyleHits.aimed(p, reach, .55);
        return t == null ? null : on(t, eye, aim);
    }
    static Look on(LivingEntity t, Vec3 eye, Vec3 aim) {
        var box = t.getBoundingBox();
        Vec3 to = eye.add(aim.scale(12)), at = box.clip(eye, to).orElse(null);
        if (at == null) {
            Vec3 c = box.getCenter();
            double s = Math.max(0, c.subtract(eye).dot(aim));
            Vec3 near = eye.add(aim.scale(s));
            at = new Vec3(Mth.clamp(near.x, box.minX, box.maxX), Mth.clamp(near.y, box.minY, box.maxY), Mth.clamp(near.z, box.minZ, box.maxZ));
        }
        Vec3 level = new Vec3(aim.x, 0, aim.z).normalize(), side = new Vec3(-level.z, 0, level.x);
        double up = (at.y - box.minY) / Math.max(.1, box.getYsize()), out = at.subtract(box.getCenter()).dot(side) / Math.max(.1, t.getBbWidth() * .5);
        return new Look(t, Place.at(up, out), at);
    }

    static int level(ServerPlayer p) { return NewPowers.level(p, NewPowers.ENTROPY); }
    static double damage(ServerPlayer p, double base) { return base * NewPowers.grown(level(p)); }
    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }
    static void say(ServerPlayer p, String key) { p.displayClientMessage(Component.translatable(key), true); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) { p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound) { SetPiecePayload.send(p.serverLevel(), piece, from, to, (float) scale, bound); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound, int seed) { SetPiecePayload.sendSeeded(p.serverLevel(), piece, from, to, (float) scale, bound, 0, seed); }
    static void shake(ServerPlayer p, Vec3 at, double radius, float strength, int ticks) { CameraShakePayload.sendAround(p.serverLevel(), at, radius, strength, ticks); }
    static Vec3 hand(ServerPlayer p, boolean main) { return StyleHits.hand(p, 1, main); }

    // ---- The world ticking

    public static void tick(MinecraftServer server) {
        Grey.GREY.tick(server);
        Places.tick(server);
        Surfaces.tick(server);
        Remains.tick(server);
        EntropyNodes.tick(server);
        GettingAround.tick(server);
        HiddenHands.tick(server);
        Dust.tick(server);
        Spoils.tick(server);
        Stripped.tick(); TreadLightly.tick();
    }

    /** The awakening: whoever was swinging at them. The blade first, and then whatever else they had on. */
    public static void awaken(ServerPlayer p) {
        Grey.GREY.fill(p);
        for (LivingEntity t : StyleHits.foes(p, p.position(), 5)) {
            Places.ripen(p, t, Place.HOLDS);
            later(p, 12, () -> Places.breaks(p, t, 15, .5));
            Casts.move(t, t.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(.5).add(0, .15, 0));
        }
        show(p, Piece.ENT_CATCH, p.position().add(p.getLookAngle().scale(.7)).add(0, 1.3, 0), p.position().add(p.getLookAngle().scale(2)).add(0, 1.3, 0), 1.4, p);
        sound(p, p.position(), net.minecraft.sounds.SoundEvents.ITEM_BREAK, 1, .6F);
    }

    public static void forget(ServerPlayer p) {
        FLAGS.remove(p.getUUID());
        Places.forget(p); Surfaces.forget(p); Remains.forget(p); EntropyNodes.forget(p); GettingAround.forget(p); HiddenHands.forget(p); Dust.forget(p); Spoils.forget(p); Stripped.forget(p); TreadLightly.forget(p); MothEaten.forget(p);
        OpenHandStyle.STYLE.forget(p);
        Grey.GREY.forget(p);
    }

    public static void clear() {
        FLAGS.clear(); Places.clear(); Surfaces.clear(); Remains.clear(); EntropyNodes.clear(); GettingAround.clear(); HiddenHands.clear(); Dust.clear(); Spoils.clear(); Stripped.clear(); TreadLightly.clear(); MothEaten.clear();
        Grey.GREY.clear();
    }
}

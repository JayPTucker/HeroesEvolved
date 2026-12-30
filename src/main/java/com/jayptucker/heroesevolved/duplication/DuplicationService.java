package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntConsumer;

/**
 * Duplication: there is one of them, in more than one body. {@link Selves} keeps the bodies and the one number their hearts
 * are; {@link Hands} is what they all do because the player did it; {@link Feet} where they walk. This is the one door in
 * for the five core moves: each reads how its key was pressed ({@link Press}) and starts the matching cast in
 * {@link StepOut}, {@link AllTogether}, {@link ChangePlaces}, {@link FoldIn} or {@link Scatter}. Step Out and All Together
 * at once, when enough of them has gathered, are a {@link FullHouse}.
 */
public final class DuplicationService {
    /** What a wielder is doing for as long as it lasts, sent with how many of them are folded in and drawn live. */
    public static final int POINTING = 0, LOOKING = 1, CLIMBING = 2, HOUSE = 3, BESIDE_YOURSELF = 4, WALL = 5, LIFTING = 6, RUNNING = 7, NOW = 8, TOWER = 9, EYES = 10, FIGHTING = 11, STEPPING = 12, ALONE = 13, SHIELDED = 14;

    public enum Move {
        STEP("step_out"), ALL("all_together"), CHANGE("change_places"), FOLD("fold_in"), SCATTER("scatter");
        public final String key;
        Move(String key) { this.key = "duplication_" + key; }
    }

    private static final Map<UUID, Integer> FLAGS = new HashMap<>();

    private DuplicationService() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, "duplication_" + node); }
    public static boolean wields(ServerPlayer p) { return NewPowers.wields(p, NewPowers.DUPLICATION); }

    static void flag(ServerPlayer p, int bit, boolean on) {
        int was = FLAGS.getOrDefault(p.getUUID(), 0), now = on ? was | 1 << bit : was & ~(1 << bit);
        if (now == was) return;
        FLAGS.put(p.getUUID(), now);
        FullHouse.HOUSE.sync(p, true);
    }
    public static boolean flagged(ServerPlayer p, int bit) { return (flags(p) & 1 << bit) != 0; }
    static int flags(ServerPlayer p) { return FLAGS.getOrDefault(p.getUUID(), 0); }

    // ---- The keys

    public static boolean canUse(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        if (!wields(p) || p.isSpectator()) return false;
        if (move == Move.SCATTER && FullHouse.HOUSE.spent(p)) { Selves.of(p).refuse("beside"); return false; }
        return true;
    }

    /** Free, before any cost: marks the key as down; Step Out and All Together together open the house, or send everybody home. */
    public static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        if (move == Move.STEP && Press.held(p, Move.ALL.key) || move == Move.ALL && Press.held(p, Move.STEP.key)) {
            if (FullHouse.HOUSE.surging(p)) { if (FullHouse.HOUSE.age(p) > 12) FullHouse.HOUSE.endSurge(p); return true; }
            if (FullHouse.HOUSE.ready(p)) {
                Casts.stop(p, StepOut.Out.class); Casts.stop(p, AllTogether.Blow.class);
                return FullHouse.HOUSE.surge(p, false);
            }
        }
        // Both ways at once: the second press is which of them they want to have been.
        if (move == Move.CHANGE && Casts.running(p, ChangePlaces.BothWays.class) instanceof ChangePlaces.BothWays both && both.age > 4) { both.choose(); return true; }
        return false;
    }

    public static boolean press(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press how = Press.of(p);
        Selves s = Selves.of(p);
        s.handsAt = s.now();
        boolean cast = switch (move) {
            case STEP -> StepOut.press(p, how);
            case ALL -> AllTogether.press(p, how);
            case CHANGE -> ChangePlaces.press(p, how);
            case FOLD -> FoldIn.press(p, how);
            case SCATTER -> Scatter.press(p, how);
        };
        if (cast && how == Press.DODGE) Press.spend(p);
        return cast;
    }

    public static void release(ServerPlayer p, Move move) { Press.up(p, move.key); }

    // ---- Shared by the moves

    /** One thing done once, {@code ticks} from now, unless the wielder is stopped first. */
    static class Later extends Casts.Cast {
        final int at; final IntConsumer each; final boolean loose;
        Later(ServerPlayer p, int at, boolean loose, IntConsumer each) { super(p, NewPowers.DUPLICATION); this.at = at; this.each = each; this.loose = loose; }
        @Override protected boolean tick() { each.accept(age); return age < at; }
        @Override protected boolean loose() { return loose; }
    }
    static void later(ServerPlayer p, int ticks, Runnable what) { Casts.start(new Later(p, ticks, false, age -> { if (age == ticks) what.run(); })); }
    /** As {@link #later}, but nothing done to the wielder stops it: it is already on its way. */
    static void after(ServerPlayer p, int ticks, Runnable what) { Casts.start(new Later(p, ticks, true, age -> { if (age == ticks) what.run(); })); }
    static void each(ServerPlayer p, int ticks, IntConsumer what) { Casts.start(new Later(p, ticks, true, what)); }

    static int level(ServerPlayer p) { return NewPowers.level(p, NewPowers.DUPLICATION); }
    static double damage(ServerPlayer p, double base) { return base * NewPowers.grown(level(p)); }

    /** A gesture of theirs, and a tenth of a second behind it the same from everyone copying: the one they are in moves first. */
    static void pose(ServerPlayer p, ArmPose pose, int ticks) {
        ArmPosePayload.show(p, pose, ticks);
        Selves s = Selves.known(p);
        if (s == null) return;
        for (One o : s.ones()) if (o.job.copies() && o.at().distanceToSqr(p.position()) < 32 * 32) after(p, 2, () -> { if (o.here()) o.pose(pose, ticks); });
    }
    /** A gesture that is only the one they are in. */
    static void mine(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }
    static void say(ServerPlayer p, String key) { com.jayptucker.heroesevolved.ability.service.PowerFeedback.say(p, Component.translatable(key)); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) { p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound, int seed) { SetPiecePayload.sendSeeded(p.serverLevel(), piece, from, to, (float) scale, bound, 0, seed); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound, int seed, int delay) { SetPiecePayload.sendSeeded(p.serverLevel(), piece, from, to, (float) scale, bound, delay, seed); }
    static void shake(ServerPlayer p, Vec3 at, double radius, float strength, int ticks) { CameraShakePayload.sendAround(p.serverLevel(), at, radius, strength, ticks); }

    /** How a fan opens: {@code n} shares of {@code all}. {@code kind} 0 a blow, 1 round themselves, 2 everybody. */
    static int fan(int n, int all, int kind) { return Math.clamp(n, 1, 16) - 1 | Math.clamp(all, 1, 16) - 1 << 4 | kind << 8; }

    /**
     * One who steps out for a moment and is gone again: a guest, never a body. It opens out at {@code from}, does
     * {@code pose} on its way over an arch {@code lift} high to {@code to}, and folds shut there.
     */
    static void guest(ServerPlayer p, Vec3 from, Vec3 to, double lift, ArmPose pose, int ticks, int delay) {
        show(p, Piece.DUP_GUEST, from, to, Math.max(.05, lift), p, guest(pose, ticks), delay);
    }
    /** {@code pose}'s place in the list, and the ticks it is there. */
    public static int guest(ArmPose pose, int ticks) { return pose.ordinal() | Math.clamp(ticks, 1, 255) << 12; }

    /** Into their pack, or at their feet if it is full. */
    static void give(ServerPlayer p, ItemStack stack) { if (!p.getInventory().add(stack) && !stack.isEmpty()) p.drop(stack, false); }

    // ---- The world ticking

    public static void tick(MinecraftServer server) {
        FullHouse.HOUSE.tick(server);
        Selves.tickAll(server);
        Hands.Bending.tick();
        DuplicationNodes.tick(server);
        GettingAround.tick(server);
        Homebody.tick(server);
        HiddenSelves.tick(server);
        DuplicationEvents.tick(server);
    }

    public static void forget(ServerPlayer p) {
        FLAGS.remove(p.getUUID());
        Selves.forget(p); DuplicationNodes.forget(p); GettingAround.forget(p); HiddenSelves.forget(p); DuplicationEvents.forget(p);
        TagStyle.STYLE.forget(p);
        FullHouse.HOUSE.forget(p);
    }

    public static void clear() {
        FLAGS.clear(); Selves.clear(); DuplicationNodes.clear(); GettingAround.clear(); HiddenSelves.clear(); DuplicationEvents.clear(); Hands.Bending.clear(); Hands.AsOne.clear(); Homebody.clear();
        FullHouse.HOUSE.clear();
    }
}

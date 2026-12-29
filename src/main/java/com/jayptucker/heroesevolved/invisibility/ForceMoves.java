package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.Comparator;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Invisibility's five keys, six presses each: gone, a wall, a shove, a ball, and all of it at once. Every one of them starts out
 * with something nobody has found ({@link Panes}).
 */
public final class ForceMoves {
    public enum Move {
        FADE("invisibility_fade"), LENS("invisibility_silent_step"), PUSH("invisibility_unseen_strike"), BUBBLE("invisibility_shroud"), NOVA("invisibility_ghost_protocol");
        public final String key;
        Move(String key) { this.key = key; }
    }
    private ForceMoves() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, node); }
    /** The power is awake in them, or an empath is carrying it. */
    static boolean mine(ServerPlayer p) {
        return !p.isSpectator() && (NewPowers.wields(p, ModAbilities.INVISIBILITY_ID) || MimicryService.isBorrowingInvisibility(p)) && !EclipseService.arePowersSuppressed(p);
    }
    public static int level(ServerPlayer p) { return NewPowers.level(p, ModAbilities.INVISIBILITY_ID); }

    // ---- The keys
    public static boolean canUse(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        if (!mine(p) || p.isPassenger() || !com.jayptucker.heroesevolved.ability.service.PowerRules.canAct(p) || Casts.running(p, Hands.class) != null) return false;
        Press how = Press.of(p);
        return switch (move) {
            case FADE -> InvisibilityService.isFaded(p) || (!Panes.shining(p) || refuse(p, "invisibility.heroesevolved.shining"))
                    && (!InvisibilityService.justFound(p) || refuse(p, "invisibility.heroesevolved.just_found")) && (how != Press.SNEAK || HiddenThings.aim(p) != null || refuse(p, "invisibility.heroesevolved.nothing_to_hide"));
            case LENS -> how != Press.DODGE || attacker(p, 6) != null || refuse(p, "invisibility.heroesevolved.nobody");
            case PUSH -> how != Press.DODGE || attacker(p, 8) != null || refuse(p, "invisibility.heroesevolved.nobody");
            case BUBBLE -> (how != Press.DODGE || attacker(p, 6) != null || refuse(p, "invisibility.heroesevolved.nobody"))
                    && (how != Press.SNEAK || ForceFieldService.friendInSight(p) != null || refuse(p, "invisibility.heroesevolved.no_friend"));
            case NOVA -> how != Press.DODGE || attacker(p, 6) != null || refuse(p, "invisibility.heroesevolved.nobody");
        };
    }
    static boolean refuse(ServerPlayer p, String why) { say(p, why); return false; }

    /** Free, before any cooldown: marks the key as down, starts and ends Nobody Here, comes back from a Fade, and closes what's holding somebody. */
    public static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        if (move == Move.FADE && Press.held(p, Move.LENS.key) || move == Move.LENS && Press.held(p, Move.FADE.key)) {
            if (Panes.PANES.surging(p)) {
                if (Reserve.now(p) - Panes.PANES.pool(p).surgeAt >= 12) Panes.PANES.endSurge(p);
                return true;
            }
            if (Panes.PANES.ready(p) && mine(p)) { Casts.stop(p, Hands.class); return Panes.PANES.surge(p, false); }
        }
        return switch (move) {
            case FADE -> InvisibilityService.isFaded(p) && InvisibilityService.fadedFor(p) > 5 && InvisibilityService.unfade(p);
            case LENS -> Lenses.again(p);
            case PUSH -> false;
            case BUBBLE -> ForceFieldService.holdingAny(p) && ForceFieldService.crush(p);
            case NOVA -> Novas.again(p);
        };
    }
    public static boolean press(AbilityUseContext c, Move move) { return press(c.player(), move, Press.of(c.player())); }
    /** {@code how} is asked for by name in the tests and the previews. */
    public static boolean press(ServerPlayer p, Move move, Press how) {
        boolean cast = switch (move) {
            case FADE -> InvisibilityService.press(p, how);
            case LENS -> Lenses.press(p, how);
            case PUSH -> Pushes.press(p, how);
            case BUBBLE -> Bubbles.press(p, how);
            case NOVA -> Novas.press(p, how);
        };
        if (cast && how == Press.DODGE) Press.spend(p);
        if (cast) MasteryService.markPowerUse(p, ModAbilities.INVISIBILITY_ID);
        return cast;
    }
    public static void release(ServerPlayer p, Move move) { Press.up(p, move.key); }

    // ---- Shared by the moves
    /** Something of theirs that goes on whatever happens to them: a pane in the air, a ring going up. */
    abstract static class Out extends Casts.Cast {
        Out(ServerPlayer p) { super(p, ModAbilities.INVISIBILITY_ID); }
        @Override protected boolean loose() { return true; }
        @Override protected boolean allowed() { return mine(p); }
        final boolean held(Move move) { return Press.held(p, move.key); }
    }
    /** Has their hands, so only one at a time. It stops if they're stopped. */
    abstract static class Hands extends Out {
        Hands(ServerPlayer p) { super(p); }
        @Override protected boolean loose() { return false; }
    }
    private static final class Later extends Out {
        final int at; final Runnable what;
        Later(ServerPlayer p, int at, Runnable what) { super(p); this.at = at; this.what = what; }
        @Override protected boolean tick() { if (age < at) return true; what.run(); return false; }
    }
    static void after(ServerPlayer p, int ticks, Runnable what) { Casts.start(new Later(p, ticks, what)); }

    // ---- Small things
    static int tier(ServerPlayer p) { return ForceFieldService.level(p); }
    static float most(ServerPlayer p) { return ForceGeometry.most(tier(p)); }
    static List<LivingEntity> foes(ServerPlayer p, Vec3 at, double radius) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(radius + 1),
                t -> t != p && t.isAlive() && ForceFieldService.foe(p, t) && t.getBoundingBox().getCenter().distanceTo(at) <= radius + t.getBbWidth() / 2);
    }
    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }
    static void say(ServerPlayer p, String key, Object... with) { com.jayptucker.heroesevolved.ability.service.PowerFeedback.say(p, Component.translatable(key, with)); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) { p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound) { SetPiecePayload.send(p.serverLevel(), piece, from, to, (float) scale, bound); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound, int seed) { SetPiecePayload.sendSeeded(p.serverLevel(), piece, from, to, (float) scale, bound, 0, seed); }
    static Vec3 forward(ServerPlayer p) { return Vec3.directionFromRotation(0, p.getYRot()); }
    static Vec3 hand(ServerPlayer p) { return StyleHits.hand(p, 1, true); }
    static Vec3 middle(LivingEntity t) { return t.getBoundingBox().getCenter(); }
    /** The ground straight under a point, or null if there's none in {@code down} blocks. */
    static Vec3 ground(ServerPlayer p, Vec3 at, double down) {
        var hit = p.level().clip(new ClipContext(at.add(0, .3, 0), at.add(0, -down, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
    }
    /** What they're looking at on the ground, or the ground under whoever they're looking at. */
    static Vec3 spot(ServerPlayer p, double reach) {
        LivingEntity foe = StyleHits.aimed(p, reach, .8);
        if (foe != null) { Vec3 g = ground(p, foe.position(), 6); return g == null ? foe.position() : g; }
        Vec3 eye = p.getEyePosition();
        var hit = p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return ground(p, hit.getLocation().subtract(p.getLookAngle().scale(.3)), 12);
    }
    /** Whoever slipped past them just now, or the foe they look at, or whoever is nearest. */
    static LivingEntity attacker(ServerPlayer p, double reach) {
        LivingEntity foe = Press.evaded(p);
        if (foe != null && foe.isAlive() && foe.distanceToSqr(p) <= reach * reach) return foe;
        foe = StyleHits.aimed(p, reach, 1);
        return foe != null ? foe : foes(p, p.position().add(0, .9, 0), reach).stream().min(Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
    }
}

package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;

/**
 * Sonic Resonance's five keys, six presses each: sing one, listen, turn one, a wall of it, and all of them at once. Everything they
 * sing sends a ring out from them as well ({@link Notes#voice}), so they're always one of the two.
 */
public final class SonicMoves {
    public enum Move {
        CRY("sonic_cry"), LISTEN("sonic_vault"), NOTE("sonic_note"), WALL("sonic_wall"), CRESCENDO("sonic_crescendo");
        public final String key;
        Move(String key) { this.key = key; }
    }
    private SonicMoves() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, node); }
    /** The power is awake in them, or an empath is carrying it. */
    static boolean mine(ServerPlayer p) {
        return !p.isSpectator() && PowerRules.canAct(p) && (NewPowers.wields(p, ModAbilities.SONIC_RESONANCE_ID) || MimicryService.isBorrowing(p, ModAbilities.SONIC_RESONANCE_ID));
    }
    public static int level(ServerPlayer p) { return NewPowers.level(p, ModAbilities.SONIC_RESONANCE_ID); }
    static int tier(ServerPlayer p) { return Math.max(1, MimicryService.workingTier(p, ModAbilities.SONIC_RESONANCE_ID)); }

    // ---- The keys
    public static boolean canUse(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        if (!mine(p) || p.isPassenger() || Casts.running(p, Hands.class) != null) return false;
        if (Notes.NOTES.spent(p)) return refuse(p, "sonic.heroesevolved.no_voice");
        if (move != Move.LISTEN && p.isUnderWater()) return refuse(p, "sonic.heroesevolved.under_water");
        Press how = Press.of(p);
        return switch (move) {
            case CRY -> how != Press.DODGE || attacker(p, SonicGeometry.IN_THE_FACE) != null || refuse(p, "sonic.heroesevolved.nobody");
            case LISTEN -> how != Press.SNEAK || Listening.voice(p) != null || refuse(p, "sonic.heroesevolved.no_voices");
            case NOTE -> how != Press.DODGE || attacker(p, 8) != null || refuse(p, "sonic.heroesevolved.nobody");
            case WALL -> true;
            case CRESCENDO -> how == Press.DODGE ? attacker(p, 8) != null || refuse(p, "sonic.heroesevolved.nobody")
                    : !Notes.left(p).isEmpty() || refuse(p, "sonic.heroesevolved.no_notes");
        };
    }
    static boolean refuse(ServerPlayer p, String why) { say(p, why); return false; }

    /** Free, before any cooldown: marks the key as down, starts and ends Encore, and pushes a wall that's already up. */
    public static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        if (move == Move.CRY && Press.held(p, Move.LISTEN.key) || move == Move.LISTEN && Press.held(p, Move.CRY.key)) {
            if (Notes.NOTES.surging(p)) {
                if (Notes.now(p) - Notes.NOTES.pool(p).surgeAt >= 12) Notes.NOTES.endSurge(p);
                return true;
            }
            if (Notes.NOTES.ready(p) && mine(p)) { Casts.stop(p, Hands.class); return Notes.NOTES.surge(p, false); }
        }
        return move == Move.WALL && Walls.again(p);
    }
    public static boolean press(AbilityUseContext c, Move move) { return press(c.player(), move, Press.of(c.player())); }
    /** {@code how} is asked for by name in the tests and the previews. */
    public static boolean press(ServerPlayer p, Move move, Press how) {
        boolean cast = switch (move) {
            case CRY -> Cries.press(p, how);
            case LISTEN -> Listening.press(p, how);
            case NOTE -> Turns.press(p, how);
            case WALL -> Walls.press(p, how);
            case CRESCENDO -> Crescendos.press(p, how);
        };
        if (cast && how == Press.DODGE) Press.spend(p);
        if (cast) { MasteryService.markPowerUse(p, ModAbilities.SONIC_RESONANCE_ID); if (move != Move.LISTEN) SonicHidden.noise(p); }
        return cast;
    }
    public static void release(ServerPlayer p, Move move) { Press.up(p, move.key); }

    // ---- Shared by the moves
    /** Something of theirs that goes on whatever happens to them: a wall, a note on its way. */
    abstract static class Out extends Casts.Cast {
        Out(ServerPlayer p) { super(p, ModAbilities.SONIC_RESONANCE_ID); }
        @Override protected boolean loose() { return true; }
        @Override protected boolean allowed() { return mine(p); }
        final boolean held(Move move) { return Press.held(p, move.key); }
    }
    /** Has their breath, so only one at a time. It stops if they're stopped. */
    abstract static class Hands extends Out {
        Hands(ServerPlayer p) { super(p); }
        @Override protected boolean loose() { return false; }
    }
    private static final class Later extends Out {
        final int at; final Runnable what;
        Later(ServerPlayer p, int at, Runnable what) { super(p); this.at = at; this.what = what; }
        @Override protected boolean tick() { if (age < at) return true; what.run(); return false; }
    }
    static void after(ServerPlayer p, int ticks, Runnable what) { if (ticks <= 0) what.run(); else Casts.start(new Later(p, ticks, what)); }

    // ---- Small things
    static List<LivingEntity> foes(ServerPlayer p, Vec3 at, double radius) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(radius + 1),
                t -> t != p && t.isAlive() && SonicService.canHit(p, t) && t.getBoundingBox().getCenter().distanceTo(at) <= radius + t.getBbWidth() / 2);
    }
    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }
    static void say(ServerPlayer p, String key, Object... with) { com.jayptucker.heroesevolved.ability.service.PowerFeedback.say(p, Component.translatable(key, with)); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) { p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }
    static Vec3 middle(LivingEntity t) { return t.getBoundingBox().getCenter(); }
    static Vec3 forward(ServerPlayer p) { return Vec3.directionFromRotation(0, p.getYRot()); }
    /** Held where they stand: a person, half as long; a boss, only slowed. */
    static void hold(LivingEntity t, int ticks) {
        if (Casts.boss(t)) { t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 1, false, false)); return; }
        int n = t instanceof ServerPlayer ? ticks / 2 : ticks;
        t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, n, 9, false, false));
        t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, n, 3, false, false));
        StyleHits.shove(t, new Vec3(0, Math.min(0, t.getDeltaMovement().y), 0));
        if (t instanceof Mob m) m.getNavigation().stop();
    }
    /** What they're looking at: a body, or a block, or as far as it goes. A little this side of it. */
    static Vec3 spot(ServerPlayer p, double reach) {
        LivingEntity foe = StyleHits.aimed(p, reach, .8);
        if (foe != null) return foe.position().add(0, 1, 0);
        Vec3 eye = p.getEyePosition(), aim = p.getLookAngle();
        var hit = p.level().clip(new ClipContext(eye, eye.add(aim.scale(reach)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS ? hit.getLocation() : hit.getLocation().subtract(aim.scale(.5)).add(0, .7, 0);
    }
    /** Whoever swung at them just now, or the foe they look at, or whoever is nearest. */
    static LivingEntity attacker(ServerPlayer p, double reach) {
        LivingEntity foe = Press.evaded(p);
        if (foe != null && foe.isAlive() && foe.distanceToSqr(p) <= reach * reach) return foe;
        foe = StyleHits.aimed(p, reach, 1);
        return foe != null ? foe : foes(p, p.position().add(0, .9, 0), reach).stream().min(Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
    }
}

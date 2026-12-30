package com.jayptucker.heroesevolved.radiation;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.PowerResources;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.intro.PowerIntroService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import java.util.Comparator;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The one door in for the five core moves. Each is a different way out for the same thing: hands ({@link Heat}), feet
 * ({@link RadiationLeap}), everywhere at once ({@link Pulses}), a line ({@link Beams}), and a piece of the {@link Core} itself
 * ({@link Masses}). They cost Core and nothing else, and {@link Vents} says what each is worth. Radiant Heat and Fission Leap
 * together, over ninety, is Red Line.
 */
public final class RadiationMoves {
    public enum Move {
        HEAT("radiation_radiant_touch"), LEAP("radiation_pulse"), PULSE("radiation_emp"), BEAM("radiation_meltdown_beam"), MASS("radiation_exploding_man");
        public final String key;
        Move(String key) { this.key = key; }
    }
    private RadiationMoves() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, node); }
    /** The power is awake in them, or an empath is carrying it. */
    static boolean mine(ServerPlayer p) {
        return !p.isSpectator() && (NewPowers.wields(p, ModAbilities.RADIATION_ID) || PowerResources.holds(p, PowerResources.Resource.CORE)) && !EclipseService.arePowersSuppressed(p);
    }
    public static int level(ServerPlayer p) { return NewPowers.level(p, ModAbilities.RADIATION_ID); }

    // ---- The keys
    public static boolean canUse(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        if (!mine(p) || p.isPassenger() || !PowerRules.canAct(p) || PowerIntroService.radiationChargeRemaining(p) > 0) return false;
        if (Core.kneeling(p)) return refuse(p, "radiation.heroesevolved.kneeling");
        if (RadiationService.voluntary(p)) return refuse(p, "radiation.heroesevolved.going");
        if (Casts.running(p, Hands.class) != null) return false;
        Press how = Press.of(p);
        return switch (how) {
            case DODGE -> move == Move.LEAP || attacker(p, 8) != null || refuse(p, "radiation.heroesevolved.nobody");
            case SNEAK -> move != Move.PULSE || Pulses.patient(p) != null || refuse(p, "radiation.heroesevolved.nobody_sick");
            default -> true;
        };
    }
    static boolean refuse(ServerPlayer p, String why) { say(p, why); return false; }

    /** Free, before any cooldown: marks the key as down, starts and ends Red Line, and answers a press while its move is waiting. */
    public static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        if (move == Move.HEAT && Press.held(p, Move.LEAP.key) || move == Move.LEAP && Press.held(p, Move.HEAT.key)) {
            if (Core.CORE.surging(p)) {
                if (Reserve.now(p) - Core.CORE.pool(p).surgeAt >= 12) Core.CORE.endSurge(p);
                return true;
            }
            if (Core.CORE.ready(p) && mine(p)) { Casts.stop(p, Hands.class); return Core.CORE.surge(p, false); }
        }
        return switch (move) {
            case LEAP -> RadiationLeap.again(p);
            case MASS -> (c.modifierHeld() || p.isShiftKeyDown()) && RadiationService.holdItIn(p) || Masses.again(p);
            default -> false;
        };
    }
    public static boolean press(AbilityUseContext c, Move move) { return press(c.player(), move, Press.of(c.player())); }
    /** {@code how} is asked for by name in the tests and the previews. */
    public static boolean press(ServerPlayer p, Move move, Press how) {
        boolean cast = switch (move) {
            case HEAT -> Heat.press(p, how);
            case LEAP -> RadiationLeap.press(p, how);
            case PULSE -> Pulses.press(p, how);
            case BEAM -> Beams.press(p, how);
            case MASS -> Masses.press(p, how);
        };
        if (cast && how == Press.DODGE) Press.spend(p);
        if (cast) MasteryService.markPowerUse(p, ModAbilities.RADIATION_ID);
        return cast;
    }
    public static void release(ServerPlayer p, Move move) { Press.up(p, move.key); }

    // ---- Shared by the moves
    /** Something of theirs that goes on whatever happens to them: a wave on its way, a piece in the air. */
    abstract static class Out extends Casts.Cast {
        Out(ServerPlayer p) { super(p, ModAbilities.RADIATION_ID); }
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

    // ---- Red Line
    static void redLine(ServerPlayer p) {
        pose(p, ArmPose.RAD_OPEN, 14);
        show(p, Piece.RAD_RING, p.position(), p.position().add(0, 1, 0), 7, p);
        sound(p, p.position(), SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, 1.4F, .6F);
        sound(p, p.position(), SoundEvents.BLAZE_SHOOT, 1, .5F);
        CameraShakePayload.sendAround(p.serverLevel(), p.position(), 16, .5F, 8);
    }
    /** What they didn't get rid of in time. */
    static void inTheirHands(ServerPlayer p) {
        Vec3 at = p.position().add(0, .9, 0);
        double damage = RadiationGeometry.worth(Core.MOST, level(p)) * 1.2;
        Vents.Thrown out = Vents.outward(p.position(), 1.1, .45);
        for (LivingEntity t : Vents.round(p, p.position(), RadiationGeometry.IN_HANDS)) { Vents.hurt(p, t, damage); RadiationSickness.give(t, p, 3); StyleHits.shove(t, out.by(t)); }
        show(p, Piece.RAD_BURST, at, at.add(0, 1, 0), RadiationGeometry.IN_HANDS, null);
        sound(p, at, SoundEvents.GENERIC_EXPLODE.value(), 1.8F, .7F);
        CameraShakePayload.sendAround(p.serverLevel(), at, 24, 1.1F, 12);
        // It was in their hands. It can't kill them.
        p.hurt(p.damageSources().magic(), Math.min(4, Math.max(0, p.getHealth() - 1)));
    }

    // ---- Small things
    static List<LivingEntity> foes(ServerPlayer p, Vec3 at, double radius) { return StyleHits.foes(p, at, radius); }
    static boolean friend(ServerPlayer p, Entity t) { return t == p || Allies.allied(p, t); }
    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }
    static void say(ServerPlayer p, String key, Object... with) { com.jayptucker.heroesevolved.ability.service.PowerFeedback.say(p, Component.translatable(key, with)); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) { p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound) { SetPiecePayload.send(p.serverLevel(), piece, from, to, (float) scale, bound); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound, int seed) { SetPiecePayload.sendSeeded(p.serverLevel(), piece, from, to, (float) scale, bound, 0, seed); }
    static Vec3 flat(Vec3 v, float yaw) { Vec3 f = v.multiply(1, 0, 1); return f.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, yaw) : f.normalize(); }
    static Vec3 forward(ServerPlayer p) { return flat(p.getLookAngle(), p.getYRot()); }
    /** Where it leaves them: between both palms, along the look. */
    static Vec3 palms(ServerPlayer p) { return RadiationGeometry.palms(p, 1); }
    /** The ground straight under a point, or null if there's none in {@code down} blocks. */
    static Vec3 ground(ServerPlayer p, Vec3 at, double down) {
        var hit = p.level().clip(new ClipContext(at.add(0, .3, 0), at.add(0, -down, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS ? null : hit.getLocation();
    }
    /** Whoever slipped past them just now, or the foe they look at, or whoever is nearest. */
    static LivingEntity attacker(ServerPlayer p, double reach) {
        LivingEntity foe = Press.evaded(p);
        if (foe != null && foe.isAlive() && foe.distanceToSqr(p) <= reach * reach) return foe;
        foe = StyleHits.aimed(p, reach, 1);
        return foe != null ? foe : foes(p, p.position().add(0, .9, 0), reach).stream().min(Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
    }

    // ---- The world ticking
    static void tick(MinecraftServer server) {
        Core.CORE.tick(server);
        RadiationSickness.tick();
        for (Reserve.Pool pool : Core.CORE.pools()) if (pool.player.isAlive()) { RadiationSkills.tick(pool.player); RadiationHidden.tick(pool.player); Partners.tick(pool.player); }
    }
    static void forget(ServerPlayer p) {
        Casts.forget(p, ModAbilities.RADIATION_ID);
        HotHandsStyle.STYLE.forget(p); RadiationHidden.forget(p); Partners.forget(p);
        Core.CORE.forget(p);
    }
    static void clear() { RadiationHidden.clear(); Partners.clear(); Core.CORE.clear(); }
}

package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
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

/**
 * The one door in for the five core moves. Each reads how its key was pressed ({@link Press}) and starts the matching move in
 * {@link Catches} (Ice Blast), {@link Cracks} (Crystal Prison), {@link Sculpts}, {@link Glides} or {@link Snows}: they choose what is
 * caught, turned or broken, and {@link Stills} does it. Ice Blast and Crystal Prison together, with every still they are allowed, are
 * Dead Calm ({@link Bands}).
 */
public final class CryoMoves {
    public enum Move {
        BLAST("cryo_frost_bolt"), SCULPT("cryo_flash_freeze"), RIDE("cryo_ice_wall"), PRISON("cryo_glacial_spikes"), WHITEOUT("cryo_blizzard");
        public final String key;
        Move(String key) { this.key = key; }
    }

    private CryoMoves() {}

    public static boolean has(ServerPlayer p, String node) { return SkillTreeService.has(p, node); }
    /** The power is awake in them, or an empath has it on loan. */
    public static boolean authorized(ServerPlayer p) {
        return PlayerAbilityService.getData(p).assignedPower().filter(e -> e.getKey().equals(ModAbilities.CRYOKINESIS_ID) && e.getValue().isUnlocked()).isPresent()
                || MimicryService.isBorrowingCryokinesis(p);
    }
    static boolean mine(ServerPlayer p) { return NewPowers.wields(p, ModAbilities.CRYOKINESIS_ID) && !p.isSpectator(); }
    public static int level(ServerPlayer p) { return NewPowers.level(p, ModAbilities.CRYOKINESIS_ID); }
    /** Whether nothing else has hold of the body. */
    public static boolean free(ServerPlayer p) { return PowerRules.canAct(p) && Casts.running(p, Busy.class) == null; }

    // ---- The keys

    public static boolean canUse(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        if (!mine(p) || !free(p)) return false;
        if (Bands.BANDS.spent(p)) return refuse(p, "cryo.heroesevolved.numb_hands");
        Press how = Press.of(p);
        return switch (move) {
            case BLAST -> !CryoBlastService.isStreaming(p);
            case PRISON -> how == Press.DODGE && attacker(p, 6) != null || Stills.aimed(p, how == Press.TAP ? CryoGeometry.CRACKS : 6, how == Press.SPRINT) != null || Sculpts.looked(p) != null
                    || com.jayptucker.heroesevolved.hydro.Waters.held(p, CryoGeometry.CRACKS) || refuse(p, "cryo.heroesevolved.no_still");
            case SCULPT -> !p.isPassenger();
            case RIDE -> CryoRideService.isRiding(p) || CryoRideService.canStart(p);
            case WHITEOUT -> !p.isPassenger() && (how != Press.SNEAK || !Snows.breakable(p).isEmpty() || refuse(p, "cryo.heroesevolved.no_still"));
        };
    }
    static boolean refuse(ServerPlayer p, String why) { say(p, why); return false; }

    /** Free, before any cost: marks the key as down, starts and ends Dead Calm, and answers a press while its move is running. */
    public static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        if (move == Move.BLAST && Press.held(p, Move.PRISON.key) || move == Move.PRISON && Press.held(p, Move.BLAST.key)) {
            if (Bands.BANDS.surging(p)) {
                // Too soon to be anything but the two keys that began it.
                if (Reserve.now(p) - Bands.BANDS.pool(p).surgeAt >= 12) Bands.BANDS.endSurge(p);
                return true;
            }
            if (Bands.BANDS.ready(p) && mine(p)) { Casts.stop(p, Busy.class); CryoBlastService.stop(p); return Bands.BANDS.surge(p, false); }
        }
        if (move == Move.RIDE && CryoRideService.isRiding(p)) { Glides.letGo(p); return true; }
        return false;
    }

    public static boolean press(AbilityUseContext c, Move move) { return press(c.player(), move, Press.of(c.player())); }

    /** {@code how} is asked for by name in the tests and the previews. */
    public static boolean press(ServerPlayer p, Move move, Press how) {
        boolean cast = switch (move) {
            case BLAST -> Catches.press(p, how);
            case PRISON -> Cracks.press(p, how);
            case SCULPT -> Sculpts.press(p, how);
            case RIDE -> Glides.press(p, how);
            case WHITEOUT -> Snows.press(p, how);
        };
        if (cast && how == Press.DODGE) Press.spend(p);
        if (cast) MasteryService.markPowerUse(p, ModAbilities.CRYOKINESIS_ID);
        return cast;
    }
    public static void release(ServerPlayer p, Move move) {
        Press.up(p, move.key);
        if (move == Move.BLAST) CryoBlastService.stop(p);
        if (move == Move.RIDE && CryoRideService.isRiding(p)) Glides.letGo(p);
    }

    // ---- Shared by the moves

    /** Something of theirs that goes on whatever happens to them: snow coming down, a front rolling. */
    abstract static class Chill extends Casts.Cast {
        Chill(ServerPlayer p) { super(p, ModAbilities.CRYOKINESIS_ID); }
        @Override protected boolean loose() { return true; }
        final boolean held(Move move) { return Press.held(p, move.key); }
    }
    /** Has the whole body. */
    abstract static class Busy extends Chill { Busy(ServerPlayer p) { super(p); } @Override protected boolean loose() { return false; } }

    private static final class Later extends Chill {
        final int at; final Runnable what;
        Later(ServerPlayer p, int at, Runnable what) { super(p); this.at = at; this.what = what; }
        @Override protected boolean tick() { if (age < at) return true; what.run(); return false; }
    }
    static void after(ServerPlayer p, int ticks, Runnable what) { Casts.start(new Later(p, ticks, what)); }

    /** What the ice does by itself: their own hand's work, so it grows with them. What was let go doesn't: that was somebody else's. */
    static float damage(ServerPlayer p, double base) { return (float) (base * NewPowers.grown(level(p)) * (Bands.BANDS.surging(p) ? 1.35 : 1)); }
    /** A blow of the ice's: cold, so it never counts as a punch. */
    static void hurt(ServerPlayer p, LivingEntity t, float damage) { t.invulnerableTime = 0; CryoService.coldHit(p, t, damage); }

    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ArmPosePayload.show(p, pose, ticks); }
    static void say(ServerPlayer p, String key, Object... with) { com.jayptucker.heroesevolved.ability.service.PowerFeedback.say(p, Component.translatable(key, with)); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) { p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity bound) { SetPiecePayload.send(p.serverLevel(), piece, from, to, (float) scale, bound); }
    static Vec3 flat(Vec3 look, float yaw) { Vec3 v = look.multiply(1, 0, 1); return v.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, yaw) : v.normalize(); }
    static Vec3 forward(ServerPlayer p) { return flat(p.getLookAngle(), p.getYRot()); }

    /** Whoever slipped past them just now, or the foe they look at, or whoever is nearest. */
    static LivingEntity attacker(ServerPlayer p, double reach) {
        LivingEntity foe = Press.evaded(p);
        if (foe != null && foe.isAlive() && foe.distanceToSqr(p) <= reach * reach) return foe;
        foe = StyleHits.aimed(p, reach, 1);
        return foe != null ? foe : StyleHits.foes(p, p.position().add(0, .9, 0), reach).stream().min(Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
    }

    /** Somebody has walked into a block of speed, or a snow angel. */
    static void touched(Still s) {
        if (Stills.now(s.owner) - (s.until - (s.kind == Still.Kind.SPEED ? CryoGeometry.SPEED : CryoGeometry.THING * 2)) < 20) return;
        for (LivingEntity t : s.level.getEntitiesOfClass(LivingEntity.class, s.box().inflate(.25), t -> t.isAlive() && !t.isSpectator())) {
            if (s.kind == Still.Kind.SPEED) {
                Vec3 way = flat(t.getLookAngle(), t.getYRot());
                StyleMotion.push(t, way.scale(s.pace).add(0, .12, 0));
                t.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 60, 3, false, true));
                if (t instanceof ServerPlayer runner) StyleMotion.cushion(runner, 60);
            } else {
                if (t == s.owner || !StyleHits.hostile(s.owner, t)) continue;
                hurt(s.owner, t, s.blow);
                StyleHits.shove(t, new Vec3(0, s.pace, 0));
            }
            sound(s.owner, s.at, SoundEvents.GLASS_BREAK, 1, 1.2F);
            Stills.burst(s);
            return;
        }
    }

    // ---- The world ticking

    public static void tick(MinecraftServer server) {
        CryoBlastService.tick(server.overworld().getGameTime());
        Stills.tick(server);
        Sculpts.tick(server);
        Snows.tick(server);
        CryoNodes.tick(server);
        Bands.BANDS.tick(server);
        Bands.BANDS.warm();
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (p.isSprinting() && (p.onGround() || p.isInWater()) && mine(p)) CryoService.rimeWalk(p);
    }
    public static void forget(ServerPlayer p) {
        Casts.forget(p, ModAbilities.CRYOKINESIS_ID);
        CryoBlastService.forget(p); CryoRideService.forget(p); CryoTechniqueService.forget(p); CryoStyle.STYLE.forget(p); StillEvents.forget(p);
        CryoNodes.forget(p); Snows.forget(p); Sculpts.forget(p); Stills.forget(p);
        Bands.BANDS.forget(p);
    }
    public static void clear() {
        CryoBlastService.clear(); CryoRideService.clear(); CryoTechniqueService.clear(); StillEvents.clear();
        CryoNodes.clear(); Snows.clear(); Sculpts.clear(); Stills.clear(); Bands.BANDS.clear();
    }
}

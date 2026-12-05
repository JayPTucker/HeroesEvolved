package com.jayptucker.heroesevolved.time.intro;

import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Pose;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity.Role;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.function.Supplier;

/**
 * Ground zero in the Space-Time vision's second act (December 2026), the real actors on the server: Ted Sprague glowing
 * in the plaza from the moment the visitors arrive, Peter Petrelli and Sylar fighting in the sky over him
 * ({@link SkyFight#VISION}), Peter hurling Sylar into the tower west of the plaza (a real crater, put back when the
 * fireball covers it) and diving in beside Ted; Peter flying off south when a visitor sends him for the man under the
 * slab by the market (the Last Day's Guynorman, closing the loop); Ted's last wave throwing everyone back before he
 * goes off; and once it has all run back, the moment before any of it: Sylar's hand on Ted, and the push that throws the
 * visitors out of the past. Who talks and when is {@link TimeIntroService}'s (the lines are {@link VisionTalks}).
 */
final class VisionFight {
    private static final SkyFight.Script S = SkyFight.VISION;
    /** Ticks from Peter taking off to being gone over the rooftops toward the market. */
    static final int PETER_FLIES = 36;
    /** Ted's wave: from leaving him to the light, in ticks. */
    static final int WAVE_LEAD = 30;
    /** How far Ted's wave reaches, and how hard it throws whoever it reaches (blocks a tick, and up). */
    static final double WAVE_REACH = 26, WAVE_THROW = 1.7, WAVE_LIFT = 0.55;
    /** Where Sylar stands at the beginning: at Ted's right shoulder, his palm laid on it. */
    static final Vec3 SYLAR_BESIDE = IntroBlast.CENTER.add(0.78, 0, 0.12);
    /** How hard Sylar's push throws a visitor (blocks a tick, and up). */
    static final double PUSH_THROW = 2.3, PUSH_LIFT = 0.75;

    private final ServerLevel city;
    private final String tag;
    private final Supplier<List<ServerPlayer>> viewers;
    private StoryActorEntity peter, sylar, ted;
    private final Vec3 impact;
    private BlockPos craterMin, craterMax;
    /** The act's tick Peter took off for the market, or -1. */
    private int peterGoing = -1;
    private Vec3 peterFrom;
    /** Whether Sylar has gone into the tower and Peter come down: once the clock passes them, even if it skipped them. */
    private boolean crashed, down;

    private VisionFight(ServerLevel city, String tag, Supplier<List<ServerPlayer>> viewers) {
        this.city = city;
        this.tag = tag;
        this.viewers = viewers;
        this.impact = findImpact(city);
        // Facing up the avenue, toward where the visitors come from, already burning.
        ted = StoryActorEntity.spawn(city, Role.TED, IntroBlast.CENTER, 180, tag);
        if (ted != null) ted.pose(Pose.GLOW);
        Vec3[] at = SkyFight.at(S, 0, impact);
        peter = StoryActorEntity.spawn(city, Role.PETER, at[0], 90, tag);
        sylar = StoryActorEntity.spawn(city, Role.SYLAR, at[1], 270, tag);
        for (StoryActorEntity flyer : new StoryActorEntity[] {peter, sylar}) if (flyer != null) { flyer.glide(flyer.position(), null); flyer.pose(Pose.HOVER); }
    }

    static VisionFight start(ServerLevel city, String tag, Supplier<List<ServerPlayer>> viewers) {
        return new VisionFight(city, tag, viewers);
    }

    /**
     * Where Sylar hits the tower: straight on from where Peter throws him, at the first solid block. The far view draws
     * the script's {@code impactGuess}; this is the same wall.
     */
    static Vec3 findImpact(ServerLevel city) {
        Vec3 from = SkyFight.at(S, S.throwAt() + SkyFight.GRAB + SkyFight.WIND, S.impactGuess())[1];
        Vec3 dir = S.impactGuess().subtract(from).normalize();
        BlockHitResult hit = city.clip(new ClipContext(from, from.add(dir.scale(48)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                CollisionContext.empty()));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getLocation().subtract(dir.scale(0.4)) : S.impactGuess();
    }

    Vec3 impact() { return impact; }
    StoryActorEntity peter() { return peter; }
    StoryActorEntity ted() { return ted; }
    StoryActorEntity sylar() { return sylar; }

    /** Whether Peter is down beside Ted, at the act's tick {@code t} (and hasn't gone yet). */
    boolean landed(int t) { return peter != null && peterGoing < 0 && t > S.landAt(); }

    /** The act's tick {@code t}: the sky fight, the landing, and Peter's flight south once he goes. */
    void tick(int t) {
        if (peterGoing >= 0) { flyOff(t - peterGoing); return; }
        if (t <= S.landAt()) fly(t);
        for (int k = 0; k < S.passes(); k++) {
            if (t == S.clashAt(k)) clash(k);
            if (t == S.clashAt(k) + 6 && !SkyFight.peterWins(k) && sylar != null && peter != null)
                SetPiecePayload.send(city, Piece.FLIGHT_SKYBURST, peter.position().add(0, 1, 0),
                        peter.position().add(peter.position().subtract(sylar.position()).normalize()).add(0, 1, 0), 3, null);
        }
        if (t == S.throwAt() + SkyFight.GRAB && peter != null) city.playSound(null, peter.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.HOSTILE, 3, 0.7F);
        if (t == S.throwAt() + SkyFight.GRAB + SkyFight.WIND && peter != null && sylar != null) {
            Vec3 from = sylar.position().add(0, 1, 0);
            SetPiecePayload.send(city, Piece.FLIGHT_SKYBURST, from, from.add(impact.subtract(from).normalize()), 5, null);
            city.playSound(null, sylar.blockPosition(), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.HOSTILE, 4, 0.6F);
        }
        if (t >= S.impactAt() && !crashed) { crashed = true; crash(); }
        if (t >= S.landAt() && !down && peter != null) {
            down = true;
            peter.land();
            peter.teleportTo(SkyFight.LANDING.x, SkyFight.LANDING.y, SkyFight.LANDING.z);
            peter.pose(Pose.IDLE);
            if (ted != null) peter.face(ted.getEyePosition());
            SetPiecePayload.send(city, Piece.FLIGHT_IMPACT, SkyFight.LANDING, SkyFight.LANDING.add(0, 1, 0), 1.8F, null);
            city.playSound(null, BlockPos.containing(SkyFight.LANDING), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.5F, 1.5F);
            shake(0.1F, 16);
        }
        // On the ground he keeps Ted in sight, his hands out to him, until someone talks to him.
        if (landed(t) && t % 20 == 0 && ted != null && peter.pose() == Pose.IDLE) peter.face(ted.getEyePosition());
    }

    private void fly(int t) {
        Vec3[] at = SkyFight.at(S, t, impact);
        int[] moves = SkyFight.moves(S, t);
        if (peter != null && t < S.landAt()) {
            Vec3 look = at[1] != null ? at[1] : IntroBlast.CENTER;
            peter.glide(at[0], look);
            peter.pose(pose(moves[0]));
        }
        if (sylar != null && at[1] != null) {
            sylar.glide(at[1], at[0]);
            sylar.pose(pose(moves[1]));
        }
    }

    private static Pose pose(int move) {
        return switch (move) {
            case 1 -> Pose.FLY;
            case 2 -> Pose.TUMBLE;
            case 3 -> Pose.STRIKE;
            case 4 -> Pose.REACH;
            default -> Pose.HOVER;
        };
    }

    /** Pass {@code k} meets: Peter's fist and a bolt of borrowed lightning, or Sylar's grip from across the sky. */
    private void clash(int k) {
        if (peter == null || sylar == null) return;
        Vec3 p = peter.position().add(0, 1.1, 0), q = sylar.position().add(0, 1.1, 0), mid = p.add(q).scale(0.5);
        if (SkyFight.peterWins(k)) {
            SetPiecePayload.send(city, Piece.FLIGHT_SKYBURST, mid, mid.add(q.subtract(p).normalize()), 4, null);
            SetPiecePayload.send(city, Piece.STORY_BOLT, p.add(peter.getLookAngle().scale(0.6)), q, 1.2F, null);
            city.playSound(null, BlockPos.containing(mid), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.HOSTILE, 3, 1.4F);
            city.playSound(null, BlockPos.containing(mid), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3, 1.3F);
        } else {
            SetPiecePayload.send(city, Piece.STORY_GRIP, p, sylar.getEyePosition(), 0.3F, peter);
            city.playSound(null, BlockPos.containing(mid), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 3, 0.6F);
        }
        shake(0.05F, 10);
    }

    /** Sylar into the tower: the wall caves in round him, glass and stone burst out, and he doesn't come out. */
    private void crash() {
        if (sylar != null) { sylar.discard(); sylar = null; }
        BlockPos centre = BlockPos.containing(impact);
        craterMin = centre.offset(-3, -3, -3);
        craterMax = centre.offset(3, 3, 3);
        BlockState first = null;
        for (BlockPos pos : BlockPos.betweenClosed(craterMin, craterMax)) {
            if (pos.getY() <= FractureCity.STREET_Y || pos.distSqr(centre) > 2.6 * 2.6) continue;
            BlockState state = city.getBlockState(pos);
            if (state.isAir() || state.getDestroySpeed(city, pos) < 0) continue;
            if (first == null) first = state;
            city.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
        Vec3 out = impact.subtract(S.centre()).multiply(-1, 0, -1).normalize();
        SetPiecePayload.send(city, Piece.FLIGHT_IMPACT, impact, impact.add(out), 3.2F, null);
        city.playSound(null, centre, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 6, 0.8F);
        city.playSound(null, centre, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 5, 0.7F);
        ParticleOptions rubble = new BlockParticleOption(ParticleTypes.BLOCK, first != null ? first : Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState());
        for (ServerPlayer viewer : viewers.get()) {
            city.sendParticles(viewer, ParticleTypes.EXPLOSION_EMITTER, true, impact.x, impact.y, impact.z, 1, 0, 0, 0, 0);
            city.sendParticles(viewer, rubble, true, impact.x, impact.y, impact.z, 120, 1.6, 1.6, 1.6, 0.4);
            city.sendParticles(viewer, ParticleTypes.CAMPFIRE_COSY_SMOKE, true, impact.x, impact.y, impact.z, 30, 1.2, 1.2, 1.2, 0.02);
        }
        shake(0.18F, 24);
    }

    /**
     * Peter goes for the man under the slab: up off the road in a burst of air and away south over the rooftops toward
     * the market, gone in {@link #PETER_FLIES} ticks (the Last Day's rescue is where he was going).
     */
    void peterGoes(int t) {
        if (peter == null || peterGoing >= 0) return;
        peterGoing = t;
        peterFrom = peter.position();
        peter.pose(Pose.FLY);
        SetPiecePayload.send(city, Piece.FLIGHT_SKYBURST, peterFrom.add(0, 0.4, 0), peterFrom.add(0, -1, 0), 3, null);
        city.playSound(null, BlockPos.containing(peterFrom), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.HOSTILE, 2.5F, 0.8F);
        shake(0.06F, 10);
    }

    /** Peter's flight south, {@code u} ticks after he took off: climbing out over the avenue, then gone. */
    private void flyOff(int u) {
        if (peter == null) return;
        if (u >= PETER_FLIES) { peter.discard(); peter = null; return; }
        double k = u / (double) PETER_FLIES;
        Vec3 at = peterFrom.add(0, 30 * (1 - (1 - k) * (1 - k)), 6 + 140 * k * k);
        peter.glide(at, at.add(0, 0, 4));
    }

    /**
     * Ted can't hold it: thrown up open in the light, a ring of heat bursts out of him across the plaza, and everyone it
     * reaches is thrown back off their feet. He goes off {@link #WAVE_LEAD} ticks later.
     */
    void wave(List<ServerPlayer> visitors) {
        if (ted == null) return;
        ted.pose(Pose.SURGE);
        Vec3 feet = ted.position();
        SetPiecePayload.send(city, Piece.RAD_SHOCK, feet.add(0, 0.2, 0), feet.add(0, 3, 0), (float) WAVE_REACH, null);
        SetPiecePayload.send(city, Piece.RAD_PULSE, feet.add(0, 1.2, 0), feet.add(0, 2.4, 0), 4, null);
        city.playSound(null, BlockPos.containing(feet), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 4, 0.6F);
        city.playSound(null, BlockPos.containing(feet), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3, 0.5F);
        for (ServerPlayer p : visitors) {
            if (p.level() != city || p.distanceToSqr(feet) > WAVE_REACH * WAVE_REACH) continue;
            throwFrom(p, feet, WAVE_THROW, WAVE_LIFT);
        }
        shake(0.3F, 30);
    }

    /** Throws {@code p} away from {@code from}, flat along the ground and up off it, and tells their client. */
    static void throwFrom(ServerPlayer p, Vec3 from, double speed, double lift) {
        Vec3 away = p.position().subtract(from).multiply(1, 0, 1);
        away = away.lengthSqr() < 1e-4 ? new Vec3(0, 0, -1) : away.normalize();
        p.setDeltaMovement(away.scale(speed).add(0, lift, 0));
        p.hurtMarked = true;
        p.fallDistance = 0;
        if (p.connection != null) p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(p));
    }

    /**
     * It has all run back to before anyone came: Peter not here yet, and Ted on his feet in the plaza, dazed, not yet
     * burning, with Sylar beside him and a hand on his shoulder. He brought him here.
     */
    void beginning() {
        if (peter != null) { peter.discard(); peter = null; }
        if (sylar != null) sylar.discard();
        if (ted == null) ted = StoryActorEntity.spawn(city, Role.TED, IntroBlast.CENTER, 180, tag);
        if (ted != null) {
            ted.land();
            ted.place(IntroBlast.CENTER, 180);
            ted.pose(Pose.IDLE);
        }
        sylar = StoryActorEntity.spawn(city, Role.SYLAR, SYLAR_BESIDE, 90, tag);
        if (sylar != null) {
            sylar.pose(Pose.HAND_ON_GLASS);
            if (ted != null) sylar.face(ted.getEyePosition().add(0, -0.25, 0));
        }
    }

    /**
     * Time comes back, and Sylar knows they're there: he turns on them, and his power throws every one of them off their
     * feet and away down the avenue.
     */
    void push(List<ServerPlayer> visitors) {
        if (sylar == null) return;
        ServerPlayer nearest = null;
        for (ServerPlayer p : visitors) if (p.level() == city && (nearest == null || p.distanceToSqr(sylar) < nearest.distanceToSqr(sylar))) nearest = p;
        if (nearest != null) sylar.face(nearest.getEyePosition());
        sylar.pose(Pose.STRIKE);
        Vec3 hand = sylar.position().add(0, 1.4, 0);
        for (ServerPlayer p : visitors) {
            if (p.level() != city) continue;
            SetPiecePayload.send(city, Piece.STORY_GRIP, hand, p.getEyePosition(), 0.4F, sylar);
            throwFrom(p, sylar.position(), PUSH_THROW, PUSH_LIFT);
        }
        city.playSound(null, sylar.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.HOSTILE, 4, 0.5F);
        city.playSound(null, sylar.blockPosition(), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.HOSTILE, 4, 0.5F);
        shake(0.28F, 20);
    }

    private void shake(float strength, int ticks) {
        for (ServerPlayer viewer : viewers.get()) PacketDistributor.sendToPlayer(viewer, new CameraShakePayload(strength, ticks));
    }

    /** The tower whole again (the fireball covers the moment), and nothing of the crater left for the next visit. */
    void restore() {
        if (craterMin == null) return;
        FractureCity.rebuild(city, craterMin.getX(), craterMin.getZ(), craterMax.getX(), craterMax.getZ());
        craterMin = craterMax = null;
    }

    void end() {
        for (StoryActorEntity who : new StoryActorEntity[] {peter, sylar, ted}) if (who != null) who.discard();
        peter = sylar = ted = null;
        restore();
    }
}

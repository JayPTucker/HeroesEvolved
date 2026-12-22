package com.jayptucker.heroesevolved.turning;

import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.combat.Telegraphs;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.radiation.NuclearShields;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * What the Director does with sunlight (docs/the-director.md). One idea: <b>noon</b>. Every mark is the Bureau's own sign, an
 * orange ring closing on the ground or a white line drawn across it, and it closes as the light lands. Its spot is fixed
 * when the mark appears, so moving beats it; his flash is beaten by looking away, and his noon by standing in a shadow.
 */
public final class NoonMoves {
    private NoonMoves() {}

    /** In a mark's seed: it is his, and goes if he is broken off ({@code NoonArt}). */
    public static final int HIS = 1 << 12;

    /** {@code windup}: ticks from the pose to the blow; {@code after}: how long he holds it before he can move on. */
    public enum Move {
        SWEEP(14, 5, 1), BACKSWEEP(10, 6, 1), THRUST(16, 20, 1), LINE(24, 12, 1), FOCUS(28, 12, 1), FLASH(30, 16, 1), NOON(72, 20, 1), WICK(24, 10, 3);
        public final int windup, after, phase;
        Move(int windup, int after, int phase) { this.windup = windup; this.after = after; this.phase = phase; }
        boolean melee() { return this == SWEEP || this == BACKSWEEP || this == THRUST; }
        /** Whether a charged blow while he winds it up breaks it. The staff's quick ones are over too soon. */
        boolean breakable() { return !melee(); }
    }

    /** One he is in the middle of. */
    static final class Cast {
        final Move move;
        final int windup;
        int age, again;
        ServerPlayer target;
        Vec3 from, facing;
        final List<Vec3> marks = new ArrayList<>();
        Cast(Move move, int windup, ServerPlayer target) { this.move = move; this.windup = windup; this.target = target; }
    }

    /** What he does next: near him his staff, further off his light, never the same twice running. */
    static Move choose(NoonFight f, ServerPlayer target) {
        double d = NoonGeometry.flat(target.position(), f.director.position());
        boolean high = target.getY() - f.director.getY() > 3;
        List<Move> can = new ArrayList<>();
        if (f.clock >= f.noonAt) return Move.NOON;
        if (f.phase >= Move.WICK.phase && f.clock >= f.wickAt) return Move.WICK;
        if (d < NoonGeometry.SWEEP && !high) { can.add(Move.SWEEP); can.add(Move.SWEEP); can.add(Move.SWEEP); if (f.clock >= f.flashAt) can.add(Move.FLASH); can.add(Move.FOCUS); }
        else { can.add(Move.LINE); can.add(Move.LINE); can.add(Move.FOCUS); can.add(Move.FOCUS); if (f.clock >= f.flashAt) can.add(Move.FLASH); }
        can.removeIf(m -> m == f.last && !m.melee());
        return can.get(f.level.random.nextInt(can.size()));
    }

    /** He starts: his pose, the mark at the spot it will land, and its sound. */
    static void begin(NoonFight f, Move move, ServerPlayer target) {
        DirectorEntity d = f.director;
        Cast c = f.cast = new Cast(move, move.melee() ? move.windup : Math.round(move.windup * f.windupScale()), target);
        f.last = move;
        d.getNavigation().stop();
        c.facing = level(target.position().subtract(d.position()));
        c.from = d.position();
        face(d, c.facing);
        d.moving(move, c.windup);
        switch (move) {
            case SWEEP, BACKSWEEP -> sound(f, SoundEvents.PLAYER_ATTACK_SWEEP, .6F, .6F);
            case THRUST -> { sound(f, SoundEvents.TRIDENT_RETURN, .9F, .7F); lane(f, c, d.position(), d.position().add(c.facing.scale(NoonGeometry.THRUST)), NoonGeometry.THRUST_HALF); }
            case LINE -> { lines(f, c); sound(f, SoundEvents.BEACON_ACTIVATE, 1.4F, 1.6F); }
            case FOCUS -> { c.again = f.phase - 1; rings(f, c, c.windup); sound(f, SoundEvents.AMETHYST_BLOCK_CHIME, 2, .6F); }
            case FLASH -> {
                f.flashAt = f.clock + 260;
                SetPiecePayload.sendSeeded(f.level, Piece.NOON_FLASH_MARK, d.glass(), target.getEyePosition(), 1, d, 0, c.windup);
                sound(f, SoundEvents.BEACON_POWER_SELECT, 1.6F, 1.7F);
                for (ServerPlayer p : f.fighters()) f.tell(p, "warn.flash");
            }
            case NOON -> {
                f.noonAt = f.clock + (f.phase == 1 ? 620 : f.phase == 2 ? 520 : 440);
                c.from = d.position().add(0, NoonGeometry.GLASS_HIGH + NoonGeometry.NOON_HIGH, 0);
                SetPiecePayload.sendSeeded(f.level, Piece.NOON_BURST_MARK, c.from, NoonGeometry.centre(f.site), (float) NoonGeometry.DOME, null, 0, c.windup);
                sound(f, SoundEvents.BEACON_ACTIVATE, 3, .5F);
                sound(f, SoundEvents.BELL_RESONATE, 2, .6F);
                Vec3 from = c.from;
                Telegraphs.area(f.level, NoonGeometry.centre(f.site), NoonGeometry.DOME, at -> !f.shadow(from, at.add(0, 1.5, 0)) && seen(f.level, from, at.add(0, 1.5, 0), null), c.windup);
                for (ServerPlayer p : f.fighters()) f.tell(p, "warn.noon");
            }
            case WICK -> {
                f.wickAt = f.clock + 380;
                SetPiecePayload.sendSeeded(f.level, Piece.NOON_WICK, d.glass(), target.position(), c.windup, target, 0, c.windup + NoonGeometry.WICK_POUR);
                sound(f, SoundEvents.CONDUIT_ACTIVATE, 2, 1.5F);
                for (ServerPlayer p : f.fighters()) f.tell(p, p == target ? "warn.wick" : "warn.wick_friend");
            }
        }
    }

    /** One tick of the move he is in; null once it is done. */
    static void tick(NoonFight f) {
        Cast c = f.cast;
        DirectorEntity d = f.director;
        c.age++;
        // The staff follows you until just before it falls; everything else is fixed where it was marked.
        if (c.move == Move.SWEEP && c.age < c.windup - 5 && c.target != null) c.facing = level(c.target.position().subtract(d.position()));
        if (c.move == Move.FLASH && c.age < c.windup && c.target != null) c.facing = level(c.target.position().subtract(d.position()));
        if (c.move == Move.WICK && c.target != null) c.facing = level(c.target.position().subtract(d.position()));
        face(d, c.facing);
        if (c.move.melee() && c.age == c.windup - 3) d.setDeltaMovement(c.facing.scale(c.move == Move.THRUST ? .75 : .42).add(0, d.getDeltaMovement().y, 0));
        if (c.age == c.windup) land(f, c);
        if (c.move == Move.WICK && c.age > c.windup) { pour(f, c); return; }
        if (c.age < c.windup + c.move.after) return;
        if (c.move == Move.SWEEP) { begin(f, Move.BACKSWEEP, c.target); return; }
        if (c.move == Move.BACKSWEEP && (f.phase > 1 || f.level.random.nextInt(3) > 0)) { begin(f, Move.THRUST, c.target); return; }
        done(f, c.move == Move.NOON ? NoonGeometry.SPENT_TICKS : 0);
    }

    private static void done(NoonFight f, int spent) {
        f.cast = null;
        f.wick = null;
        f.director.still();
        f.rest = Math.round((f.phase == 1 ? 30 : f.phase == 2 ? 22 : 16) * f.windupScale());
        if (spent > 0) { f.spent = spent; f.director.state(DirectorEntity.SPENT); }
    }

    static void cancel(NoonFight f) {
        if (f.cast == null) return;
        f.cast = null;
        f.wick = null;
        f.director.still();
    }

    private static void land(NoonFight f, Cast c) {
        DirectorEntity d = f.director;
        ServerLevel level = f.level;
        switch (c.move) {
            case SWEEP, BACKSWEEP -> {
                SetPiecePayload.sendSeeded(level, Piece.NOON_SWEEP, d.position().add(0, 1.2, 0), d.position().add(c.facing).add(0, 1.2, 0), (float) NoonGeometry.SWEEP, d, 0, c.move == Move.SWEEP ? 0 : 1);
                sound(f, SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, .8F);
                for (ServerPlayer p : f.fighters()) {
                    Vec3 to = p.position().subtract(d.position());
                    if (NoonGeometry.flat(p.position(), d.position()) > NoonGeometry.SWEEP || Math.abs(to.y) > 2.5 || level(to).dot(c.facing) < NoonGeometry.SWEEP_COS) continue;
                    f.hit(p, NoonGeometry.SWEEP_HURT, false);
                    push(p, c.facing.scale(.45).add(0, .15, 0));
                }
            }
            case THRUST -> {
                Vec3 end = c.from.add(c.facing.scale(NoonGeometry.THRUST));
                SetPiecePayload.send(level, Piece.NOON_LANE, d.position(), end, (float) NoonGeometry.THRUST_HALF, null);
                sound(f, SoundEvents.TRIDENT_THROW.value(), 1.3F, .8F);
                for (ServerPlayer p : f.fighters()) if (NoonGeometry.inLane(p.position(), d.position(), end, NoonGeometry.THRUST_HALF + .3)) {
                    f.hit(p, NoonGeometry.THRUST_HURT, true);
                    push(p, c.facing.scale(1).add(0, .35, 0));
                }
                CameraShakePayload.sendAround(level, end, 16, .25F, 6);
            }
            case LINE -> {
                for (int i = 0; i + 1 < c.marks.size(); i += 2) {
                    Vec3 a = c.marks.get(i), b = c.marks.get(i + 1);
                    SetPiecePayload.send(level, Piece.NOON_LANE, a, b, (float) NoonGeometry.LINE_HALF, null);
                }
                for (ServerPlayer p : f.fighters()) for (int i = 0; i + 1 < c.marks.size(); i += 2)
                    if (NoonGeometry.inLane(p.position(), c.marks.get(i), c.marks.get(i + 1), NoonGeometry.LINE_HALF)) { f.hit(p, NoonGeometry.LINE_HURT, true); p.igniteForSeconds(3); break; }
                sound(f, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 2, .7F);
                CameraShakePayload.sendAround(level, d.position(), 32, .3F, 8);
                // From the last phase, a second line crosses the first.
                if (f.phase == 3 && c.again == 0) { c.again = 1; c.age = c.windup - 18; c.marks.clear(); d.moving(c.move, 18); lines(f, c, 18); }
            }
            case FOCUS -> {
                for (Vec3 at : c.marks) {
                    SetPiecePayload.send(level, Piece.NOON_RING, at, at.add(0, 24, 0), (float) NoonGeometry.FOCUS, null);
                    level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 1.2F, .7F);
                }
                for (ServerPlayer p : f.fighters()) for (Vec3 at : c.marks)
                    if (NoonGeometry.flat(p.position(), at) <= NoonGeometry.FOCUS && Math.abs(p.getY() - at.y) < 6) { f.hit(p, NoonGeometry.FOCUS_HURT, true); p.igniteForSeconds(4); break; }
                CameraShakePayload.sendAround(level, d.position(), 32, .25F, 7);
                if (c.again-- > 0) { c.age = c.windup - 20; c.marks.clear(); d.moving(c.move, 20); rings(f, c, 20); }
            }
            case FLASH -> {
                Vec3 glass = d.glass();
                SetPiecePayload.send(level, Piece.NOON_FLASH, glass, glass, 1, d);
                sound(f, SoundEvents.FIREWORK_ROCKET_TWINKLE_FAR, 3, 1.4F);
                sound(f, SoundEvents.TRIDENT_THUNDER.value(), 1.2F, 1.8F);
                for (ServerPlayer p : f.fighters()) if (blinded(f, p, glass)) {
                    f.hit(p, NoonGeometry.FLASH_HURT, false);
                    f.gear.afflict(p, new MobEffectInstance(MobEffects.BLINDNESS, 70, 0), f.clock, () -> f.hit(p, NoonGeometry.FLASH_HURT, false));
                }
            }
            case NOON -> {
                SetPiecePayload.send(level, Piece.NOON_BURST, c.from, NoonGeometry.centre(f.site), (float) NoonGeometry.DOME, null);
                sound(f, SoundEvents.GENERIC_EXPLODE.value(), 3, .7F);
                sound(f, SoundEvents.BEACON_DEACTIVATE, 3, .6F);
                CameraShakePayload.sendAround(level, d.position(), 40, .6F, 14);
                for (ServerPlayer p : f.fighters()) noon(f, p, c.from);
            }
            case WICK -> { f.wick = c.target; f.wickLeft = NoonGeometry.WICK_POUR; }
        }
    }

    /** Whether {@code p} was looking at the glass as it went: turned away, behind something or in a mirror's shadow, they weren't. */
    static boolean blinded(NoonFight f, ServerPlayer p, Vec3 glass) {
        Vec3 to = glass.subtract(p.getEyePosition());
        return to.length() < NoonGeometry.FLASH && p.getLookAngle().dot(to.normalize()) > NoonGeometry.FLASH_COS
                && !f.shadow(glass, p.getEyePosition()) && seen(f.level, glass, p.getEyePosition(), p);
    }

    /** All of it at once: a shadow keeps it off, a shield holds it, a power used in the moment carries its user out, and a regenerator outlasts it. */
    static void noon(NoonFight f, ServerPlayer p, Vec3 glass) {
        if (f.shadow(glass, p.getEyePosition()) || !seen(f.level, glass, p.getEyePosition(), p)) return;
        BossLocks.Key key = BossLocks.key(p, BossLocks.Lock.UNBLOCKABLE);
        float hurt = NoonGeometry.NOON_HURT;
        if (key != null) switch (key.role()) {
            case BRACE, WALL -> { if (NuclearShields.canBrace(p) || BossLocks.usedWithin(p, NoonGeometry.DODGE)) { spared(f, p); return; } }
            case DODGE, STOP -> { if (BossLocks.usedWithin(p, NoonGeometry.DODGE)) { spared(f, p); return; } }
            case OUTLAST -> hurt = Math.min(hurt, Math.max(0, p.getHealth() - 4) / Math.max(1, f.blows() * 1.4F));
            default -> {}
        }
        if (hurt > 0) { f.hit(p, hurt, key == null || key.role() != BossLocks.Role.OUTLAST); p.igniteForSeconds(4); }
    }
    private static void spared(NoonFight f, ServerPlayer p) {
        SetPiecePayload.send(f.level, Piece.NOON_CRACK, p.getEyePosition(), p.getEyePosition(), 1, null);
        f.level.playSound(null, p.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1, 1.4F);
    }

    /** The light he pours into one of them, for as long as he can see them: into the shadows, or a blow at him, and it stops. */
    private static void pour(NoonFight f, Cast c) {
        ServerPlayer p = f.wick;
        if (p == null || !f.fighters().contains(p) || p.distanceTo(f.director) > NoonGeometry.WICK) { f.wickOver(); done(f, 0); return; }
        Vec3 glass = f.director.glass();
        if (f.shadow(glass, p.getEyePosition()) || !seen(f.level, glass, p.getEyePosition(), p)) {
            if (++f.wickDark > 6) { f.tell(p, "warn.wick_out"); f.wickOver(); done(f, 0); }
            return;
        }
        f.wickDark = 0;
        if (f.wickLeft % NoonGeometry.WICK_BEAT == 0) {
            f.hit(p, NoonGeometry.WICK_HURT, false);
            f.level.playSound(null, p.blockPosition(), SoundEvents.BEACON_AMBIENT, SoundSource.HOSTILE, 1.5F, 1 + .8F * (1 - f.wickLeft / (float) NoonGeometry.WICK_POUR));
        }
        // Full: the light goes off in them, onto whoever stands near. The ring round them says so for its last second and a half.
        if (f.wickLeft == 30) {
            SetPiecePayload.sendSeeded(f.level, Piece.NOON_RING_MARK, p.position(), p.position(), (float) NoonGeometry.WICK_BURST, p, 0, 30 | HIS);
        }
        if (--f.wickLeft > 0) return;
        SetPiecePayload.send(f.level, Piece.NOON_RING, p.position(), p.position().add(0, 24, 0), (float) NoonGeometry.WICK_BURST, null);
        f.level.playSound(null, p.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.5F, 1.2F);
        for (ServerPlayer x : f.fighters()) if (x.distanceTo(p) <= NoonGeometry.WICK_BURST) f.hit(x, NoonGeometry.WICK_END, true);
        f.wickOver();
        done(f, 0);
    }

    // ------------------------------------------------------------------
    // Marks
    // ------------------------------------------------------------------

    /** A line from him through whoever he is after (from the second phase, through each of them), on to the dome. */
    private static void lines(NoonFight f, Cast c) { lines(f, c, c.windup); }
    private static void lines(NoonFight f, Cast c, int ticks) {
        List<ServerPlayer> aims = f.phase == 1 ? List.of(c.target) : f.fighters().stream().limit(4).toList();
        for (ServerPlayer p : aims) {
            Vec3 from = f.ground(f.director.position()), dir = level(p.position().subtract(from));
            Vec3 to = from.add(dir.scale(NoonGeometry.DOME + 4));
            for (int i = 0; i < 40 && NoonGeometry.flat(to, NoonGeometry.centre(f.site)) > NoonGeometry.DOME; i++) to = to.subtract(dir.scale(.75));
            c.marks.add(from);
            c.marks.add(to);
            SetPiecePayload.sendSeeded(f.level, Piece.NOON_LANE_MARK, from, to, (float) NoonGeometry.LINE_HALF, null, 0, ticks | HIS);
            Telegraphs.lane(f.level, from, to, NoonGeometry.LINE_HALF, ticks);
        }
    }
    private static void lane(NoonFight f, Cast c, Vec3 a, Vec3 b, double half) {
        SetPiecePayload.sendSeeded(f.level, Piece.NOON_LANE_MARK, a, b, (float) half, null, 0, c.windup | HIS);
        Telegraphs.lane(f.level, a, b, half, c.windup);
    }
    /** A ring where each of them stands now. */
    private static void rings(NoonFight f, Cast c, int ticks) {
        for (ServerPlayer p : f.fighters()) ring(f, c.marks, f.ground(p.position()), NoonGeometry.FOCUS, ticks, HIS);
        if (c.again < f.phase - 1) sound(f, SoundEvents.AMETHYST_BLOCK_CHIME, 2, .8F);
    }
    static void ring(NoonFight f, List<Vec3> marks, Vec3 at, double r, int ticks, int whose) {
        marks.add(at);
        SetPiecePayload.sendSeeded(f.level, Piece.NOON_RING_MARK, at, at, (float) r, null, 0, ticks | whose);
        Telegraphs.circle(f.level, at, r, ticks);
    }

    // ------------------------------------------------------------------

    static boolean seen(ServerLevel level, Vec3 from, Vec3 to, ServerPlayer who) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, who == null ? net.minecraft.world.phys.shapes.CollisionContext.empty()
                : net.minecraft.world.phys.shapes.CollisionContext.of(who))).getType() == HitResult.Type.MISS;
    }
    static Vec3 level(Vec3 v) { Vec3 f = new Vec3(v.x, 0, v.z); return f.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : f.normalize(); }
    static void push(ServerPlayer p, Vec3 v) { p.setDeltaMovement(v); p.hurtMarked = true; }
    static void face(DirectorEntity d, Vec3 to) {
        float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
        d.setYRot(yaw); d.setYBodyRot(yaw); d.setYHeadRot(yaw);
    }
    private static void sound(NoonFight f, SoundEvent s, float volume, float pitch) { f.level.playSound(null, f.director.getX(), f.director.getY() + 1.5, f.director.getZ(), s, SoundSource.HOSTILE, volume, pitch); }
}

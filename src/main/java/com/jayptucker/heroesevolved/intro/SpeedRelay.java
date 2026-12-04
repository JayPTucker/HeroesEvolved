package com.jayptucker.heroesevolved.intro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.speed.SpeedUltimates;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Superspeed's awakening (Trello, November 2026: it used to carry the ward a hundred blocks away). In the space of a
 * breath the runner is everywhere at once, the way their Support Ultimate (Rescue Run) is:
 * <ul>
 *   <li><b>For an ally going down</b> (them first, then any other ally within {@link #RANGE}), it fetches each one
 *   to their side, healed, cleansed and quickened, and plucks every hostile shot out of the air.</li>
 *   <li><b>For themself</b> (the danger was their own, or a grant or the Formula woke it), it runs the same lap through whatever is threatening
 *   them instead: anything with under {@link #LETHAL} health left is cut down, anything tougher takes one hard blow
 *   and is thrown back.</li>
 * </ul>
 * Either way the runner stops in a gust that throws anyone close back, and everyone it touched (the runner too) gets
 * "How Did I Get Here?".
 * <p>
 * The runner watches it from outside, the way the Ultimate's camera shows it (Trello, December 2026: it played in first
 * person). While the power charges ({@link #charge}) the view swings from over their shoulder round to their side; when
 * it releases, the run's own path takes over from there, rises high behind them to watch the lap, and comes down to
 * the gust they stop in before it hands back ({@link #lapCam}). Both are paths in one frame, where the runner stood and
 * the flat way they faced as it began, so the second starts exactly where the first ends.
 */
final class SpeedRelay implements PowerIntroService.Rescue {
    /** Ticks between one friend (or foe) and the next, and before the first. */
    static final int STEP = 3, START = 2;
    /** How far it reaches for allies, and for threats when alone; how many of each it visits. */
    static final double RANGE = 32, THREAT_RANGE = 16;
    static final int MAX_ALLIES = 8, MAX_THREATS = 12;
    /** Threats with less health than this are cut down; tougher ones take {@link #BLOW} and are thrown. */
    static final float LETHAL = 50, BLOW = 10;
    static final ResourceLocation ADVANCEMENT = ResourceLocation.fromNamespaceAndPath("heroesevolved", "how_did_i_get_here");
    /** Ticks the charge's view holds past the release (the run's path takes over well before), and the run's past the gust. */
    static final int CHARGE_HOLD = 12, LINGER = 12;
    /** The view at the end of the charge, where the run's path begins: in the frame, back, right, up, and the height it looks at. */
    static final double SIDE_BACK = 1.2, SIDE_RIGHT = 3.4, SIDE_UP = 1.6, SIDE_LOOK = 1.15;

    private final ServerPlayer runner;
    private final LivingEntity ward;
    private final ServerLevel level;
    private final Vec3 origin, facing;
    private final List<LivingEntity> allies = new ArrayList<>(), threats = new ArrayList<>();
    private final boolean alone;
    private int age;
    private boolean done;

    SpeedRelay(ServerPlayer runner, LivingEntity ward) { this(runner, ward, null); }

    /** {@code facing} is the frame the charge's view was in (from {@link #charge}), or null to take the runner's look now. */
    SpeedRelay(ServerPlayer runner, LivingEntity ward, Vec3 facing) {
        this.runner = runner;
        this.ward = ward;
        this.level = runner.serverLevel();
        this.origin = runner.position();
        this.facing = facing != null ? facing : facing(runner);
        // An ally going down is fetched first, then any other ally near. The owner's own danger (or a grant) runs the
        // lap through the threats instead.
        if (ward != runner && ward.isAlive()) {
            allies.add(ward);
            List<LivingEntity> others = new ArrayList<>(level.getEntitiesOfClass(LivingEntity.class,
                    runner.getBoundingBox().inflate(RANGE), e -> e != ward && Danger.ally(runner, e)
                            && e.distanceToSqr(runner) <= RANGE * RANGE));
            others.sort(Comparator.comparingDouble(this::angle));
            for (LivingEntity other : others) if (allies.size() < MAX_ALLIES) allies.add(other);
        }
        alone = allies.isEmpty();
        if (alone) {
            List<LivingEntity> near = new ArrayList<>(Danger.threats(runner, ward, THREAT_RANGE));
            near.removeIf(t -> t instanceof Player);
            near.sort(Comparator.comparingDouble(this::angle));
            threats.addAll(near.subList(0, Math.min(MAX_THREATS, near.size())));
        } else {
            // Everything still fighting is suddenly moving through syrup: the runner's heartbeat has outpaced it.
            for (LivingEntity threat : Danger.threats(runner, ward, 12))
                threat.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 3));
        }
        ScreenTintPayload.send(runner, 0x40FFBE45, 30, ScreenTintPayload.Style.VIGNETTE);
        lapCam(origin, this.facing, (alone ? threats : allies).size(), alone).send(runner, 0);
        ArmPosePayload.show(runner, ArmPose.SPEED_ESCORT, 10);
        hide(true);
        AbilityEffects.send(level, Kind.SPEED_ZIP, origin, origin, 1);
        for (Projectile shot : StyleOps.incoming(runner, origin, 16)) {
            SetPiecePayload.sendSeeded(level, Piece.SPEED_ULT_DODGE, shot.position(), runner.getBoundingBox().getCenter(), .4F, runner, 0, 1);
            shot.discard();
        }
        level.playSound(null, runner.blockPosition(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, .6F, 1.7F);
        level.playSound(null, runner.blockPosition(), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.2F, 1.4F);
    }

    /** The flat way the runner faces (their look, or south if they look straight up or down). */
    static Vec3 facing(ServerPlayer runner) {
        Vec3 look = runner.getLookAngle().multiply(1, 0, 1);
        return look.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : look.normalize();
    }

    /**
     * The power is charging ({@code ticks} until it releases): the runner's view leaves their eyes for a path that swings
     * from over their shoulder round to their side. Returns the frame's facing, which the run keeps.
     */
    static Vec3 charge(ServerPlayer runner, int ticks) {
        Vec3 facing = facing(runner);
        chargeCam(runner.position(), facing, ticks).send(runner, ticks + CHARGE_HOLD);
        return facing;
    }

    /** The charge's path: over the shoulder (where the Rescue Run's begins), round to the runner's side by the release. */
    static Ultimates.Cam chargeCam(Vec3 origin, Vec3 facing, int ticks) {
        return Ultimates.Cam.of(origin, facing)
                .key(0, -3, 1.6, 2, 0, 0, 1.2)
                .key(ticks, -SIDE_BACK, SIDE_RIGHT, SIDE_UP, 0, 0, SIDE_LOOK);
    }

    /** The tick of the run its gust comes at, after {@code visits} friends fetched or foes struck. */
    static int gustTick(int visits) { return START + visits * STEP + 2; }

    /**
     * The run's path, from where the charge's ended: up high behind the runner while the lap goes out (higher for
     * allies up to {@link #RANGE} away than for threats close by), down to the gust, and home {@link #LINGER} ticks after.
     */
    static Ultimates.Cam lapCam(Vec3 origin, Vec3 facing, int visits, boolean alone) {
        int gust = gustTick(visits), rise = Mth.clamp(gust - 2, 5, 12);
        return Ultimates.Cam.of(origin, facing)
                .key(0, -SIDE_BACK, SIDE_RIGHT, SIDE_UP, 0, 0, SIDE_LOOK)
                .key(rise, alone ? -7 : -8, 0, alone ? 10 : 16, alone ? 3 : 2, 0, 0)
                .key(gust + 4, -5.5, 2.5, 3.5, 0, 0, 1)
                .until(gust + LINGER);
    }

    /** The awakening was cut short: the runner's view comes home now. */
    static void cut(ServerPlayer runner) { Ultimates.Cam.end(runner); }

    /** Who it fetched (allies) or ran through (threats), for tests. */
    List<LivingEntity> allies() { return allies; }

    List<LivingEntity> threats() { return threats; }

    boolean alone() { return alone; }

    private double angle(LivingEntity e) {
        Vec3 d = e.position().subtract(origin);
        return Mth.positiveModulo(Math.atan2(d.z, d.x) - Math.atan2(facing.z, facing.x), Math.PI * 2);
    }

    @Override
    public boolean tick() {
        if (done) return true;
        age++;
        runner.resetFallDistance();
        if (!runner.isAlive() || runner.level() != level) {
            finish();
            return true;
        }
        if (age % 8 == 0) hide(true);
        List<LivingEntity> route = alone ? threats : allies;
        int i = (age - START) / STEP;
        if (age >= START && (age - START) % STEP == 0 && i < route.size()) {
            LivingEntity visit = route.get(i);
            if (visit.isAlive() && visit.level() == level) {
                if (alone) strike(visit, i);
                else fetch(visit, i, route.size());
            }
        }
        if (age >= START + route.size() * STEP + 2) finish();
        return done;
    }

    @Override
    public void stop() { finish(); }

    /** The ward is fetched to the runner's side, not run away: a blast or a fall is still answered where it is. */
    @Override
    public boolean carries() { return false; }

    /** Runs to an ally and back with them, sets them down beside the runner (never in a wall) and patches them up. */
    private void fetch(LivingEntity friend, int i, int n) {
        Vec3 was = friend.position(), want = SpeedUltimates.RescueRun.spot(origin, i, n);
        Vec3 to = SpeedService.safe(friend, want) ? want : was;
        SetPiecePayload.sendSeeded(level, Piece.SPEED_ULT_RESCUE, origin, was, 1, runner, 0, i);
        if (to != was) {
            AbilityEffects.send(level, Kind.SPEED_ZIP, was, to, 1);
            if (friend instanceof ServerPlayer other) com.jayptucker.heroesevolved.combat.StyleHits.blink(other, to);
            else friend.teleportTo(to.x, to.y, to.z);
        }
        friend.resetFallDistance();
        friend.setDeltaMovement(Vec3.ZERO);
        StyleOps.heal(friend, 11);
        StyleOps.cleanse(friend);
        StyleOps.effect(friend, MobEffects.MOVEMENT_SPEED, 160, 1);
        StyleOps.effect(friend, MobEffects.DAMAGE_RESISTANCE, 160, 0);
        if (friend instanceof ServerPlayer saved) {
            saved.displayClientMessage(Component.translatable("intro.heroesevolved.superspeed.carried", runner.getDisplayName()), true);
            award(saved);
        }
        level.playSound(null, friend.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, .6F, 2);
    }

    /** Runs out to a threat and back: cuts it down if it is weak enough, otherwise one hard blow that throws it. */
    private void strike(LivingEntity threat, int i) {
        Vec3 at = threat.position();
        SetPiecePayload.sendSeeded(level, Piece.SPEED_ULT_RESCUE, origin, at, 1, runner, 0, i);
        AbilityEffects.send(level, Kind.SPEED_STRIKE, origin.add(0, 1, 0), threat.getBoundingBox().getCenter(), 1);
        threat.setLastHurtByPlayer(runner);
        if (lethal(threat)) {
            threat.hurt(runner.damageSources().playerAttack(runner), threat.getHealth() + threat.getAbsorptionAmount() + 100);
            if (threat.isAlive()) threat.kill();
        } else {
            threat.hurt(runner.damageSources().playerAttack(runner), BLOW);
            Vec3 away = at.subtract(origin).multiply(1, 0, 1);
            away = away.lengthSqr() < 1e-4 ? facing : away.normalize();
            threat.setDeltaMovement(away.scale(1.2).add(0, .45, 0));
            threat.hurtMarked = true;
        }
        level.playSound(null, threat.blockPosition(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, .9F, 1.4F);
    }

    /** Whether the lap cuts this threat down outright: under {@link #LETHAL} health, and never a boss. */
    static boolean lethal(LivingEntity threat) {
        return threat.getHealth() < LETHAL && !com.jayptucker.heroesevolved.expansion.Signatures.boss(threat);
    }

    private void finish() {
        if (done) return;
        done = true;
        hide(false);
        Vec3 at = runner.position();
        SetPiecePayload.send(level, Piece.SPEED_GUST, at, at.add(facing), 1.4F, null);
        for (LivingEntity t : StyleOps.foes(runner, at, 6)) {
            Vec3 away = t.position().subtract(at).multiply(1, 0, 1);
            away = away.lengthSqr() < 1e-4 ? facing : away.normalize();
            t.setDeltaMovement(away.scale(1.2).add(0, .4, 0));
            t.hurtMarked = true;
        }
        AbilityEffects.send(level, Kind.SPEED_BURST, at, runner.getEyePosition(), 1.2);
        level.playSound(null, runner.blockPosition(), SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.2F, .8F);
        ArmPosePayload.show(runner, ArmPose.SPEED_STILL, 14);
        runner.resetFallDistance();
        runner.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 2));
        runner.sendSystemMessage(Component.translatable("speed.heroesevolved.awakened"));
        award(runner);
    }

    private void hide(boolean on) {
        SetPiecePayload.sendSeeded(level, on ? Piece.ULT_HIDE : Piece.ULT_SHOW, runner.position(), runner.position(), 1, runner, 0, 0);
    }

    private static void award(ServerPlayer player) {
        if (player.getServer() == null) return;
        var advancement = player.getServer().getAdvancements().get(ADVANCEMENT);
        if (advancement != null) player.getAdvancements().award(advancement, "granted");
    }
}

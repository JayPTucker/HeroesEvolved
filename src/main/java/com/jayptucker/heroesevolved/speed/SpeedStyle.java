package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.ComboStyle;
import com.jayptucker.heroesevolved.combat.FightingStyles.Dodge;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Blur Boxing: every blow's thrown on the way past, and they don't stand in front of anybody. The jabs, three in one click. The pass,
 * right by its shoulder: it turns round to look, and it's coming along after them. The skid: they've stopped, and it hasn't. Low, it's
 * under its legs. The dodge is the Skid Turn, a hand flat on the ground; a blow it beats is Too Slow, six back from six sides, and
 * they're not there at the end of it.
 *
 * <p>The body really goes ({@link StyleMotion#skid}): nothing here teleports.</p>
 */
public final class SpeedStyle extends ComboStyle {
    public static final SpeedStyle STYLE = new SpeedStyle();
    /** How far the jabs reach, how far off the pass starts and how far on past it goes, and how far the skid's felt. */
    public static final double JAB_REACH = 4.5, PASS_REACH = 7, PAST = 2.4, SKID_REACH = 4.2;
    public static final int JAB_BLOWS = 3, BARRAGE_BLOWS = 6, PASS_TICKS = 5;
    /** Skids: the starting push (blocks a tick) and how long each runs. About 5 blocks sideways, 6.5 back, 8.5 back from level 2. */
    public static final double SIDE_PUSH = 1.8, BACK_PUSH = 2.1, LONG_BACK_PUSH = 2.4;
    public static final int SIDE_TICKS = 9, BACK_TICKS = 10, LONG_BACK_TICKS = 12;

    /** Ground being covered: where from, which way, and whether there's a mark on it at the end. */
    private record Going(long start, int ticks, Vec3 way, Vec3 from, double mark) {}
    private static final Map<UUID, Going> GOING = new HashMap<>();
    /** Who they last went by, and which shoulder it was. */
    private static final Map<UUID, UUID> PASSED = new HashMap<>();

    private SpeedStyle() { super(ModAbilities.SUPERSPEED_ID, "speed.heroesevolved.too_tired"); }

    @Override
    protected void throwMove(ServerPlayer p, Fighter f, Move move, int level, boolean loaded) {
        LivingEntity marked = loaded ? f.marked() : null;
        striking = true;
        try {
            if (marked != null && move != Move.LOW && marked.distanceToSqr(p) < 16 * 16) { tooSlow(p, marked, level); return; }
            switch (move) {
                case LEAD -> jabs(p, level);
                case REAR -> pass(p, level);
                case FINISHER -> skid(p, level);
                case LOW -> slide(p, level);
            }
        } finally { striking = false; }
    }
    private static boolean striking;
    /** One of their own blows is landing now: it carries what a punch thrown at a run does. */
    public static boolean striking() { return striking; }
    private static void go(ServerPlayer p, Vec3 way, double far, int ticks, double mark) {
        double push = Math.min(3.8, far / StyleMotion.skidReach(ticks));
        StyleMotion.skid(p, way.scale(push), ticks);
        GOING.put(p.getUUID(), new Going(now(p), ticks, way, p.position(), mark));
    }

    /** Three from the one shoulder, too quick to see. */
    private void jabs(ServerPlayer p, int level) {
        LivingEntity t = StyleHits.aimed(p, JAB_REACH, .55);
        Vec3 way = StyleHits.level(p), chest = StyleHits.chest(p).add(0, .2, 0);
        pose(p, ArmPose.SPEED_JABS, 9);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, .35F, 1.9F);
        Vec3 side = StyleHits.right(way);
        for (int i = 0; i < JAB_BLOWS; i++) {
            Vec3 at = t == null ? chest.add(way.scale(1.5)) : t.getBoundingBox().getCenter().add(0, t.getBbHeight() * (.28 - .14 * i), 0);
            SpeedMoves.show(p, Piece.WAKE_DASH, chest.add(side.scale(.3 - .3 * i)).add(way.scale(.5)), at.add(side.scale(.2 * (i - 1))), .3, null);
        }
        if (t == null) return;
        float each = .3F + .09F * level;
        for (int i = 0; i < JAB_BLOWS; i++) StyleHits.hurt(t, p.damageSources().playerAttack(p), each);
        StyleHits.shove(t, way.scale(.2).add(0, .06, 0));
        StyleHits.sound(p, t.position(), SoundEvents.PLAYER_ATTACK_STRONG, .6F, 1.7F);
    }

    /** By its shoulder and on past, and it comes along. */
    private void pass(ServerPlayer p, int level) {
        LivingEntity t = StyleHits.aimed(p, PASS_REACH, .8);
        Vec3 way = StyleHits.level(p), from = p.position();
        boolean left = now(p) / 3 % 2 == 0;
        pose(p, left ? ArmPose.SPEED_PASS_LEFT : ArmPose.SPEED_PASS_RIGHT, 11);
        StyleHits.sound(p, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), .45F, 1.8F);
        if (t == null) { go(p, way, 2.6, PASS_TICKS, 0); SpeedMoves.show(p, Piece.WAKE_DASH, from, from.add(way.scale(2.6)), .8, p); return; }
        boolean big = Wake.heavy(t);
        // To one side of it, and out behind it. Something too big to drag, they stop at its elbow.
        Vec3 to = t.position().subtract(from).multiply(1, 0, 1);
        Vec3 straight = to.lengthSqr() < 1e-4 ? way : to.normalize();
        Vec3 by = StyleHits.right(straight).scale((left ? -1 : 1) * (t.getBbWidth() / 2 + .55));
        Vec3 end = to.add(by).add(straight.scale(big ? .2 : PAST));
        go(p, end.normalize(), end.length(), PASS_TICKS, 0);
        SpeedMoves.show(p, Piece.WAKE_DASH, from, from.add(end), 1, p);
        StyleHits.hurt(p, t, .95F + .22F * level);
        StyleHits.sound(p, t.position(), SoundEvents.PLAYER_ATTACK_STRONG, .8F, 1.5F);
        PASSED.put(p.getUUID(), t.getUUID());
        if (!t.isAlive()) return;
        turn(t, from.add(end));
        if (!big) { Wake w = Wake.of(p); w.seize(t, false); w.pace = Math.max(w.pace, .9); w.way = end.normalize(); }
    }
    /** It looks round, to see where they went. */
    private static void turn(LivingEntity t, Vec3 at) {
        if (!(t instanceof Mob m)) return;
        Vec3 d = at.subtract(t.position());
        float yaw = (float) (Math.toDegrees(Math.atan2(d.z, d.x)) - 90);
        m.setYRot(yaw); m.setYHeadRot(yaw); m.setYBodyRot(yaw);
        m.getNavigation().stop();
    }

    /** They've stopped, and it hasn't. */
    private void skid(ServerPlayer p, int level) {
        Vec3 way = StyleHits.level(p), at = p.position();
        LivingEntity t = null;
        Wake w = Wake.has(p);
        UUID last = PASSED.remove(p.getUUID());
        if (last != null && p.serverLevel().getEntity(last) instanceof LivingEntity e && e.isAlive() && e.distanceToSqr(p) < 8 * 8) t = e;
        if (t == null) t = StyleHits.aimed(p, SKID_REACH + 2, .9);
        pose(p, ArmPose.SPEED_SKID_BLOW, 13);
        go(p, way, 1.5, 5, 1);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_KNOCKBACK, .8F, 1.2F);
        BlockState ground = p.level().getBlockState(BlockPos.containing(at.x, at.y - .2, at.z));
        if (!ground.isAir()) p.level().playSound(null, p.blockPosition(), ground.getSoundType().getHitSound(), SoundSource.PLAYERS, 1, .6F);
        SpeedMoves.show(p, Piece.WAKE_STOP, at.add(way), at.add(way.scale(5)), .6, p);
        if (t == null) return;
        // Whatever they've got behind them that isn't this one stays where it is: that's for the Full Stop.
        if (w != null) w.let(t);
        StyleHits.hurt(p, t, 1 + .2F * level);
        if (t.isAlive()) { StyleHits.shove(t, way.scale(Casts.boss(t) ? .3 : 1.15).add(0, .32, 0)); SpeedMoves.show(p, Piece.WAKE_THROWN, SpeedMoves.middle(t), SpeedMoves.middle(t).add(way.scale(5)), .7, t); }
        SpeedMoves.show(p, Piece.WAKE_HITS, SpeedMoves.middle(t), SpeedMoves.middle(t).add(way), .9, t);
        CameraShakePayload.sendAround(p.serverLevel(), t.position(), 10, .12F, 4);
    }

    /** Under its legs, and it comes down in what they're pulling. */
    private void slide(ServerPlayer p, int level) {
        Vec3 way = StyleHits.level(p), from = p.position();
        pose(p, ArmPose.SPEED_UNDER, 12);
        go(p, way, 4.2, 6, 1);
        SpeedMoves.show(p, Piece.WAKE_DASH, from, from.add(way.scale(4.2)), .7, p);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, .9F, .8F);
        int n = 0;
        for (LivingEntity t : StyleHits.foes(p, from.add(way.scale(2.1)), 3.4)) {
            Vec3 d = t.position().subtract(from);
            if (Math.abs(d.y) > 1.5 || d.dot(way) < -.5 || Math.abs(d.dot(StyleHits.right(way))) > 1.6 + t.getBbWidth() / 2) continue;
            StyleHits.hurt(p, t, .8F + .2F * level);
            if (!t.isAlive()) continue;
            t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, Casts.boss(t) ? 10 : 30, 2, false, false), p);
            if (n < 3 && !Wake.heavy(t)) { Wake w = Wake.of(p); w.seize(t, false); w.pace = Math.max(w.pace, .7); w.way = way; }
            else StyleHits.shove(t, new Vec3(0, .35, 0));
            if (++n >= 5) break;
        }
    }

    /** Six, from six sides, and then nobody. */
    private void tooSlow(ServerPlayer p, LivingEntity t, int level) {
        Vec3 c = t.position();
        SpeedMoves.show(p, Piece.WAKE_ROUND, c, p.position(), 2, t);
        for (int i = 0; i < BARRAGE_BLOWS; i++) StyleHits.hurt(t, p.damageSources().playerAttack(p), .18F + .06F * level);
        if (t.isAlive()) { StyleHits.shove(t, new Vec3(0, .4, 0)); turn(t, c.subtract(p.position()).add(c)); }
        pose(p, ArmPose.SPEED_ROUND, 12);
        StyleHits.sound(p, c, SoundEvents.PLAYER_ATTACK_CRIT, 1, 1.3F);
        CameraShakePayload.sendAround(p.serverLevel(), c, 10, .16F, 5);
        // Back out of it, looking at it, and well out of its reach.
        Vec3 away = p.position().subtract(c).multiply(1, 0, 1);
        double far = 5.5 - away.length();
        if (far > .5) go(p, away.lengthSqr() < 1e-4 ? StyleHits.level(p).reverse() : away.normalize(), far, 7, 1);
    }

    /** The Skid Turn: that way, at speed, and braking on one hand. Back's a knee, and it goes further from level 2. */
    @Override
    protected void dodgeMove(ServerPlayer p, Fighter f, Dodge dodge, Vec3 direction, boolean special, int level) {
        boolean back = dodge == Dodge.BACK;
        int ticks = back ? special ? LONG_BACK_TICKS : BACK_TICKS : SIDE_TICKS;
        StyleMotion.skid(p, direction.scale(back ? special ? LONG_BACK_PUSH : BACK_PUSH : SIDE_PUSH), ticks);
        GOING.put(p.getUUID(), new Going(now(p), ticks, direction, p.position(), back ? 1.3 : 1));
        pose(p, back ? ArmPose.SPEED_SKID_BACK : dodge == Dodge.LEFT ? ArmPose.SPEED_SKID_LEFT : ArmPose.SPEED_SKID_RIGHT, ticks + (back ? 8 : 6));
        SpeedMoves.show(p, Piece.WAKE_OFF, p.position(), p.position().add(direction), .6, p);
        StyleHits.sound(p, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), .5F, 1.8F);
    }

    /** The mark they leave, a stretch at a time, and the ground's say in it at the end. */
    @Override
    protected void tickFighter(ServerPlayer p, Fighter f, long now) {
        Going g = GOING.get(p.getUUID());
        if (g == null) return;
        int age = (int) (now - g.start);
        if (age < g.ticks - 1 && (age < 2 || StyleMotion.dashing(p))) return;
        GOING.remove(p.getUUID());
        if (g.mark <= 0 || !p.onGround()) return;
        Vec3 at = p.position();
        if (at.subtract(g.from).horizontalDistance() > 1.2) SpeedMoves.show(p, Piece.WAKE_SKID, g.from.lerp(at, .35), at, g.mark, null);
        BlockState ground = p.level().getBlockState(BlockPos.containing(at.x, at.y - .2, at.z));
        if (!ground.isAir()) p.level().playSound(null, p.blockPosition(), ground.getSoundType().getHitSound(), SoundSource.PLAYERS, .9F, .7F);
        StyleHits.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, .45F, .6F);
    }

    /** They saw it coming. */
    @Override
    protected void onCounter(ServerPlayer p, Fighter f, DamageSource source) {
        pose(p, ArmPose.SPEED_TOO_SLOW, 10);
        SpeedMoves.show(p, Piece.WAKE_LOOK, p.getEyePosition(), p.getEyePosition().add(StyleHits.level(p)), .6, p);
        StyleHits.sound(p, SoundEvents.EXPERIENCE_ORB_PICKUP, .6F, 1.9F);
        say(p, "speed.heroesevolved.too_slow");
    }
    @Override public void forget(ServerPlayer p) { super.forget(p); GOING.remove(p.getUUID()); PASSED.remove(p.getUUID()); }
    @Override public void clear() { super.clear(); GOING.clear(); PASSED.clear(); }
}

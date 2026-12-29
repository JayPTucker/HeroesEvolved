package com.jayptucker.heroesevolved.speed;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.speed.SpeedMoves.Move;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Blitz, six ways: through somebody and out the other side, and they come too. */
final class Blitzes {
    private Blitzes() {}

    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> dive(p);
            case SPRINT -> shoulder(p);
            case SNEAK -> snatch(p);
            case DODGE -> round(p);
            default -> through(p);
        };
    }
    static float blow(ServerPlayer p) { return 4 + SpeedMoves.tier(p); }
    private static LivingEntity aim(ServerPlayer p, double reach) { return StyleHits.aimed(p, reach, 1.2); }

    // ---- Through them
    private static boolean through(ServerPlayer p) {
        LivingEntity t = aim(p, WakeGeometry.BLITZ);
        if (t == null || SpeedMoves.through(p, t, WakeGeometry.PAST) == null) return dash(p);
        SpeedMoves.go(new Line(p, t));
        return true;
    }
    /** Nobody there: they go anyway. */
    private static boolean dash(ServerPlayer p) {
        Vec3 from = p.position(), to = SpeedMoves.ground(p, SpeedService.swept(p, SpeedMoves.forward(p).scale(10)));
        if (to.distanceToSqr(from) < 1) return false;
        SpeedMoves.dash(p, to, 1.6);
        for (LivingEntity t : SpeedMoves.along(p, from, to, WakeGeometry.WIDE)) { StyleHits.hurt(p, t, WakeGeometry.BRUSH); Wake.of(p).seize(t, false); }
        SpeedMoves.pose(p, ArmPose.SPEED_THROUGH, 12);
        return true;
    }
    /** One, and while the key's down the next, and the next: up to six. */
    private static final class Line extends SpeedMoves.Hands {
        final Set<UUID> been = new HashSet<>();
        final LivingEntity first;
        int next = Press.HOLD;
        Line(ServerPlayer p, LivingEntity first) { super(p); this.first = first; }
        @Override protected void open() { go(first); }
        private void go(LivingEntity t) {
            been.add(t.getUUID());
            Vec3 to = SpeedMoves.through(p, t, WakeGeometry.PAST);
            if (to == null) return;
            Vec3 from = p.position();
            SpeedMoves.dash(p, to, 1.8);
            hit(p, t, blow(p), true);
            if (SpeedMoves.has(p, SpeedSkills.SHUNT)) shunt(t, to.subtract(from).multiply(1, 0, 1).normalize());
            SpeedMoves.pose(p, been.size() == 1 ? ArmPose.SPEED_THROUGH : ArmPose.SPEED_LINE, 12);
        }
        /** Into the next one, and then they've got both. */
        private void shunt(LivingEntity t, Vec3 way) {
            LivingEntity o = SpeedMoves.foes(p, t.position().add(0, 1, 0), 6).stream().filter(x -> x != t && !been.contains(x.getUUID()) && !Wake.carries(p, x) && p.hasLineOfSight(x))
                    .min(Comparator.comparingDouble(x -> x.distanceToSqr(t))).orElse(null);
            if (o == null) return;
            StyleHits.hurt(p, o, blow(p) * .7F);
            StyleHits.hurt(p, t, WakeGeometry.KNOCK);
            SpeedMoves.show(p, Piece.WAKE_HITS, SpeedMoves.middle(o), SpeedMoves.middle(o).add(way), 1.2, o);
            SpeedMoves.sound(p, o.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, .7F);
            Wake.of(p).seize(o, SpeedMoves.has(p, SpeedSkills.TOW_ROPE));
            Sparks.hit(p);
        }
        @Override protected boolean tick() {
            if (!held(Move.BLITZ) || been.size() >= WakeGeometry.LINE_MOST) return false;
            if (age < next) return true;
            LivingEntity t = SpeedMoves.foes(p, p.position().add(0, 1, 0), WakeGeometry.LINE).stream()
                    .filter(x -> !been.contains(x.getUUID()) && !Wake.carries(p, x) && p.hasLineOfSight(x) && SpeedMoves.through(p, x, WakeGeometry.PAST) != null)
                    .min(Comparator.comparingDouble(x -> x.distanceToSqr(p))).orElse(null);
            if (t == null) return false;
            next = age + WakeGeometry.LINE_EVERY;
            SpeedMoves.face(p, t);
            go(t);
            return true;
        }
    }
    /** The blow on the way by, and into the wake with them. */
    static void hit(ServerPlayer p, LivingEntity t, float damage, boolean hard) {
        StyleHits.hurt(p, t, damage);
        SpeedMoves.show(p, Piece.WAKE_HITS, SpeedMoves.middle(t), SpeedMoves.middle(t).add(Wake.of(p).way), hard ? 1.3 : .9, t);
        SpeedMoves.sound(p, t.position(), SoundEvents.PLAYER_ATTACK_STRONG, 1, 1.2F);
        if (t.isAlive()) Wake.of(p).seize(t, SpeedMoves.has(p, SpeedSkills.TOW_ROPE));
    }

    // ---- The rest
    /** Down off whatever they're on, into them. They bounce, and then they're theirs. */
    private static boolean dive(ServerPlayer p) {
        LivingEntity t = aim(p, WakeGeometry.DIVE);
        Vec3 from = p.position(), want = t != null ? t.position() : from.add(p.getLookAngle().scale(WakeGeometry.DIVE));
        Vec3 to = SpeedService.swept(p, want.subtract(from));
        if (t == null) to = SpeedMoves.ground(p, to);
        if (to.distanceToSqr(from) < 1) return false;
        SpeedMoves.dash(p, to, 1.8);
        StyleMotion.cushion(p, 60);
        int n = 0;
        for (LivingEntity o : SpeedMoves.foes(p, to.add(0, .8, 0), t == null ? 2.6 : 3.2)) {
            StyleHits.hurt(p, o, blow(p) + (o == t ? 2 : 0));
            StyleHits.shove(o, new Vec3(0, .62, 0));
            SpeedMoves.show(p, Piece.WAKE_HITS, SpeedMoves.middle(o), SpeedMoves.middle(o).add(0, 1, 0), 1.1, o);
            SpeedMoves.after(p, 6, () -> { if (o.isAlive()) Wake.of(p).seize(o, SpeedMoves.has(p, SpeedSkills.TOW_ROPE)); });
            n++;
        }
        SpeedMoves.pose(p, ArmPose.SPEED_DIVE, 14);
        SpeedMoves.show(p, Piece.WAKE_DOWN, to.add(0, 3, 0), to, .8 + n * .1, null);
        SpeedMoves.sound(p, to, SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, .7F);
        SpeedMoves.sound(p, to, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), .8F, .9F);
        return true;
    }
    /** They don't slow down, and it spins in behind them. */
    private static boolean shoulder(ServerPlayer p) {
        Vec3 way = SpeedMoves.forward(p), from = p.position(), to = SpeedMoves.ground(p, SpeedService.swept(p, way.scale(WakeGeometry.SHOULDER)));
        if (to.distanceToSqr(from) < 1) return false;
        double pace = Wake.of(p).pace;
        SpeedMoves.dash(p, to, Math.max(1.4, pace));
        StyleMotion.push(p, way.scale(Math.clamp(pace * .7, .6, 1.6)));
        for (LivingEntity t : SpeedMoves.along(p, from, to.add(way), 1.6)) if (!Wake.carries(p, t)) hit(p, t, blow(p) * .8F, false);
        SpeedMoves.pose(p, ArmPose.SPEED_SHOULDER, 10);
        SpeedMoves.sound(p, to, SoundEvents.PLAYER_ATTACK_KNOCKBACK, .7F, 1.1F);
        return true;
    }
    /** Whoever they're looking at with something in their hand. */
    static LivingEntity holding(ServerPlayer p) {
        LivingEntity t = aim(p, WakeGeometry.SNATCH);
        return t != null && !t.getMainHandItem().isEmpty() ? t : null;
    }
    /** By, and it's theirs. A person's is knocked out of their hand instead. */
    private static boolean snatch(ServerPlayer p) {
        LivingEntity t = holding(p);
        if (t == null) return false;
        Vec3 to = SpeedMoves.through(p, t, 1.4);
        if (to == null) return false;
        SpeedMoves.dash(p, to, 1.2);
        take(p, t);
        SpeedMoves.pose(p, ArmPose.SPEED_SNATCH, 14);
        SpeedMoves.sound(p, t.position(), SoundEvents.ITEM_PICKUP, 1, 1.6F);
        SpeedMoves.sound(p, t.position(), SoundEvents.PLAYER_ATTACK_SWEEP, .6F, 1.9F);
        return true;
    }
    static void take(ServerPlayer p, LivingEntity t) {
        ItemStack had = t.getMainHandItem().copy();
        if (had.isEmpty()) return;
        if (t instanceof ServerPlayer q) {
            q.drop(had, false, false);
            q.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            SpeedMoves.say(q, "speed.heroesevolved.out_of_your_hand");
        } else {
            t.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            if (t instanceof Mob m) m.setDropChance(EquipmentSlot.MAINHAND, 0);
            if (!p.getInventory().add(had)) p.drop(had, false);
        }
        SpeedMoves.show(p, Piece.WAKE_TAKES, SpeedMoves.middle(t), p.position().add(0, 1, 0), .4, null);
    }
    /** Once round it. They're behind it, and they've got hold of it. */
    private static boolean round(ServerPlayer p) {
        LivingEntity t = SpeedMoves.attacker(p, 10);
        if (t == null) return false;
        Vec3 from = p.position(), to = SpeedMoves.behind(p, t, 1.1);
        SpeedMoves.dash(p, to, 1.6);
        SpeedMoves.face(p, t);
        SpeedMoves.show(p, Piece.WAKE_ROUND, t.position(), from, t.getBbWidth() / 2 + 1.2, null);
        SpeedMoves.pose(p, ArmPose.SPEED_ROUND, 14);
        hit(p, t, blow(p), false);
        if (t instanceof Mob m && !Casts.boss(m)) m.setTarget(null);
        return true;
    }
}

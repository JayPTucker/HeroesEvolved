package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.ComboStyle;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.TimeGhostPayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * A Second Early: no wind-up, no follow-through, one exact movement stopped dead. Two fingers on the breastbone and its second is
 * theirs ({@link Seconds#touched} does the taking: these are touches like any other). Round the side of it, a palm put exactly where
 * they want it. Then they snap their fingers, and every second they are holding ends at once. The dodge is Not There, and the blow it
 * slipped is still hanging in the air for the next strike to turn round.
 */
public final class TimeCombat extends ComboStyle {
    public static final TimeCombat STYLE = new TimeCombat();
    private static final double REACH = 4, ENDS = 12, STEP = 4;
    /** The most a slipped blow can add to the strike that turns it round. */
    private static final float TURNED = 8;
    private static final Map<UUID, Float> SLIPPED = new HashMap<>();

    private TimeCombat() { super(ModAbilities.TIME_MANIPULATION_ID, "time.heroesevolved.too_tired"); }

    @Override protected boolean canFight(ServerPlayer p) { return super.canFight(p) && TimeMoves.free(p); }

    @Override
    protected void throwMove(ServerPlayer p, Fighter f, Move move, int level, boolean loaded) {
        double damage = move == Move.FINISHER ? 1.25 + .2 * level : move == Move.LOW ? 1.2 + .2 * level : .75 + .1 * level;
        LivingEntity marked = loaded ? f.marked() : null;
        LivingEntity foe = marked != null && marked.distanceToSqr(p) < 36 ? marked : StyleHits.aimed(p, REACH, 1);
        if (loaded) damage += SLIPPED.getOrDefault(p.getUUID(), 0F);
        SLIPPED.remove(p.getUUID());
        switch (move) {
            case LEAD -> strike(p, foe, damage, ArmPose.TIME_TAKE, 2, 1.7F);
            case REAR -> {
                if (foe != null && !loaded) round(p, foe);
                strike(p, foe, damage, ArmPose.TIME_PALM, 2, 1.35F);
            }
            case LOW -> low(p, foe, damage);
            case FINISHER -> snap(p, foe, damage);
        }
        if (loaded && foe != null) TimeMoves.show(p, Piece.SECOND_SPENT, foe.getBoundingBox().getCenter(), p.getEyePosition(), 1.6, foe);
    }

    /** The hand is there when it is drawn there. */
    private static void strike(ServerPlayer p, LivingEntity foe, double damage, ArmPose pose, int at, float pitch) {
        TimeMoves.pose(p, pose, 11);
        TimeMoves.sound(p, p.position().add(0, 1.2, 0), SoundEvents.PLAYER_ATTACK_WEAK, .5F, pitch);
        if (foe == null) return;
        Vec3 way = StyleHits.level(p);
        // Half a step in, and no more push than that.
        if (foe.distanceToSqr(p) > 5) StyleMotion.push(p, foe.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(.34));
        TimeMoves.later(p, at, () -> {
            if (!foe.isAlive() || foe.level() != p.level() || foe.distanceToSqr(p) > 30 + foe.getBbWidth()) return;
            StyleHits.hurt(p, foe, (float) damage);
            Vec3 on = foe.position().add(0, foe.getBbHeight() * .68, 0).subtract(way.scale(foe.getBbWidth() * .5));
            TimeMoves.show(p, Piece.TIME_TOUCH, on, on.subtract(way), pose == ArmPose.TIME_PALM ? 1.4 : 1, foe);
        });
    }

    /** Unhurried, round to the side of somebody who isn't there to see it. */
    private static void round(ServerPlayer p, LivingEntity foe) {
        if (SpaceTimeService.holder(foe) == null) return;
        Vec3 out = p.position().subtract(foe.position()).multiply(1, 0, 1);
        if (out.lengthSqr() < .01) return;
        double far = Math.max(1.3, Math.min(2, out.length()));
        Vec3 to = foe.position().add(out.normalize().yRot((float) Math.toRadians(62)).scale(far));
        to = new Vec3(to.x, p.getY(), to.z);
        if (!SpaceTimeService.safe(p, to)) return;
        StyleMotion.push(p, to.subtract(p.position()).scale(.42));
    }

    /** Low: two fingers behind the knee. It goes down where it stands. */
    private static void low(ServerPlayer p, LivingEntity foe, double damage) {
        strike(p, foe, damage, ArmPose.TIME_LOW, 3, 1);
        if (foe != null) TimeMoves.later(p, 4, () -> {
            if (foe.isAlive() && !Casts.boss(foe)) foe.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 30, 2));
        });
    }

    /** A snap of the fingers: every second they are holding ends, and everything that was waiting in it happens. */
    private static void snap(ServerPlayer p, LivingEntity foe, double damage) {
        TimeMoves.pose(p, ArmPose.TIME_SNAP, 14);
        TimeMoves.later(p, 3, () -> {
            TimeMoves.sound(p, p.getEyePosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, 1, 1.8F);
            TimeMoves.sound(p, p.getEyePosition(), SoundEvents.PLAYER_ATTACK_CRIT, .6F, 1.6F);
            if (foe != null && foe.isAlive() && foe.distanceToSqr(p) < 64) Seconds.quietly(() -> StyleHits.hurt(p, foe, (float) damage));
            for (LivingEntity t : StyleHits.foes(p, p.position(), ENDS)) {
                if (!p.getUUID().equals(SpaceTimeSkills.holder(t))) continue;
                Vec3 at = t.getBoundingBox().getCenter();
                SpaceTimeSkills.letGo(p.getServer(), t);
                if (!Casts.boss(t)) Casts.move(t, t.position().subtract(p.position()).multiply(1, 0, 1).normalize().scale(.5).add(0, .22, 0));
                TimeMoves.show(p, Piece.TIME_TOUCH, at, at.add(0, 1, 0), 2, t);
            }
        });
    }

    // ---- Not There

    @Override
    protected void dodgeMove(ServerPlayer p, Fighter f, FightingStyles.Dodge dodge, Vec3 direction, boolean special, int level) {
        Vec3 from = p.position(), way = direction.normalize(), to = SpeedService.swept(p, way.scale(special ? STEP + 1 : STEP), at -> true, true);
        TimeGhostPayload.echo(p, from, p.yBodyRot, 14, 0);
        TimeMoves.pose(p, ArmPose.TIME_SLIPPED, 11);
        StyleHits.blink(p, to);
        StyleMotion.push(p, way.scale(.12));
        TimeMoves.show(p, Piece.TIME_SLIP, from.add(0, 1, 0), to.add(0, 1, 0), 1, p);
        TimeMoves.sound(p, to, ModSounds.TIME_BLINK.get(), .45F, 1.7F);
        HangingCuts.stand(p, from);
        Press.dodge(p, null);
    }

    @Override
    protected void onCounter(ServerPlayer p, Fighter f, DamageSource source) {
        LivingEntity foe = f.marked();
        Press.dodge(p, foe);
        var swing = source.getEntity() instanceof LivingEntity by ? by.getAttribute(Attributes.ATTACK_DAMAGE) : null;
        SLIPPED.put(p.getUUID(), source.getDirectEntity() instanceof Projectile ? 6F : (float) Math.clamp(swing == null ? 3 : swing.getValue(), 1.5, TURNED));
        Vec3 at = p.position().add(0, 1.4, 0), from = foe == null ? at.add(StyleHits.level(p)) : foe.getEyePosition();
        TimeMoves.show(p, Piece.SECOND_SPENT, at, from, 1.3, p);
        TimeMoves.pose(p, ArmPose.TIME_COUNTER, 12);
        TimeMoves.sound(p, at, SoundEvents.AMETHYST_BLOCK_RESONATE, .9F, 1.5F);
        TimeMoves.say(p, "time.heroesevolved.counter");
    }

    @Override public void forget(ServerPlayer p) { super.forget(p); SLIPPED.remove(p.getUUID()); }
    @Override public void clear() { super.clear(); SLIPPED.clear(); }
}

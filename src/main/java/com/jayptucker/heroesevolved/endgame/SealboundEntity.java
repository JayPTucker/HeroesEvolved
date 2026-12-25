package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.combat.BossGear;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A Sealbound: an enderman the Living Seal grew over, chained to the top of a linked pillar to hold up the dome over its
 * crystal (endgame/SealSpires). It has an Endborn's body and an Endborn's two tricks, the rake and the fold, and none of
 * their clothes. It fights only whoever comes up to it, never leaves the top, and is hurt only from under the dome, by hand
 * or by a shot fired in there: no power answers where it stands.
 *
 * <p>Whatever is swung at it, a full blow takes between a twelfth and a fifth of its health ({@link SpireGeometry#GUARD_LEAST},
 * {@link SpireGeometry#GUARD_MOST}), so a pack's best sword and a plain iron one are both a fight. Only as many rake at once as
 * there are people up there.</p>
 */
public final class SealboundEntity extends EndbornEntity {
    private SealFight fight;
    private SealSpires.Spire spire;

    public SealboundEntity(EntityType<? extends SealboundEntity> type, Level level) { super(type, level); xpReward = 0; }
    public static AttributeSupplier.Builder createAttributes() {
        return EndbornEntity.createAttributes().add(Attributes.MAX_HEALTH, SpireGeometry.GUARD_HEALTH).add(Attributes.FOLLOW_RANGE, 24)
                .add(Attributes.KNOCKBACK_RESISTANCE, .5);
    }

    /** Puts it at {@code post} on {@code spire}'s top, looking out. */
    void binds(SealFight fight, SealSpires.Spire spire, Vec3 post) {
        this.fight = fight;
        this.spire = spire;
        ofScene();
        // A boss's guard pays no Mastery and rolls no gift of its own.
        getPersistentData().putBoolean(GiftedMobs.FOLLOWER, true);
        getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
        place(post, (float) Math.toDegrees(Math.atan2(post.z - spire.top.z, post.x - spire.top.x)) - 90);
        post(post, null);
    }

    @Override protected void registerGoals() { goalSelector.addGoal(0, new FloatGoal(this)); }

    /** Whether {@code e} is one of the fighters, up here with it. */
    private boolean here(Entity e) { return fight != null && e instanceof ServerPlayer p && fight.fighters().contains(p) && fight.spires.onTop(p) == spire; }
    @Override public void setTarget(LivingEntity target) { super.setTarget(target != null && here(target) ? target : null); }
    @Override protected boolean foe(Entity e) { return here(e); }

    @Override protected void customServerAiStep() {
        if (fight == null || !fight.fighting() || !spire.guards.contains(this)) { discard(); return; }
        // Thrown or walked off the top: it is chained to it.
        if (!SpireGeometry.over(spire.top, position(), 1) || getY() < spire.top.y - 2) go(spire.top.add(0, .05, 2.4));
        if (getTarget() != null && !here(getTarget())) setTarget(null);
        if (getTarget() == null || tickCount % 40 == 0) {
            ServerPlayer best = null;
            for (ServerPlayer p : fight.fighters()) if (here(p) && (best == null || p.distanceToSqr(this) < best.distanceToSqr(this))) best = p;
            if (best != null) setTarget(best);
        }
        super.customServerAiStep();
    }
    /** One of them rakes for each person up here; the others wait their turn. */
    @Override public void act(Act act) {
        if (act == Act.RAKE && fight != null) {
            int people = 0, raking = 0;
            for (ServerPlayer p : fight.fighters()) if (here(p)) people++;
            for (SealboundEntity g : spire.guards) if (g != this && g.act() == Act.RAKE) raking++;
            if (raking >= Math.max(1, people)) { super.act(Act.NONE); blowRests = 10; return; }
        }
        super.act(act);
    }
    @Override protected Vec3 stand(Vec3 at) { return fight != null && SpireGeometry.over(spire.top, at, -1.2) ? super.stand(new Vec3(at.x, spire.top.y, at.z)) : null; }
    @Override protected boolean strike(LivingEntity e, float damage) {
        return e instanceof ServerPlayer p && fight != null && fight.blow(p, null, SpireGeometry.GUARD_DAMAGE, damageSources().mobAttack(this));
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || BossGear.unstoppable(source)) return super.hurt(source, amount);
        if (fight == null || !(source.getEntity() instanceof ServerPlayer p) || !Float.isFinite(amount) || amount <= 0) return false;
        // From outside the dome nothing reaches it.
        if (fight.spires.shuts(p.position().add(0, .9, 0)) != spire) { fight.spires.ring(spire, p.getEyePosition(), getBoundingBox().getCenter()); return false; }
        float most = getMaxHealth();
        boolean landed = super.hurt(source, Mth.clamp(amount, amount >= 4 ? most * SpireGeometry.GUARD_LEAST : 0, most * SpireGeometry.GUARD_MOST));
        if (landed) { spire.fought = true; setTarget(p); }
        return landed;
    }
    @Override public boolean canBeLeashed() { return false; }
    @Override public boolean canChangeDimensions(Level from, Level to) { return false; }
}

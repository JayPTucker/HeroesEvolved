package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import java.util.*;

/**
 * A Starfall shard: a crystal of the Seal thrown from the Dragon's rings to a marked ring, flying straight so it lands as
 * the mark fills. Anything that turns it (a punch, Wind Arms, Bullet Catch, a quake's push, a force field) makes it the
 * turner's: a returned shard hits the Dragon for a share of its health past the Seal and shatters any knot it hits
 * (the projectiles lock, combat/BossLocks). No terrain explosion and no fire.
 *
 * <p>In its second type ({@code rift_glob}) it is a Riftwing's glob of breath: it bursts where it lands into a breath pool
 * and hits whoever is in {@link SealGeometry#GLOB_RADIUS}; sent back, it hits the Dragon, a knot or a Riftwing like a
 * returned shard.
 */
public final class EndBolt extends LargeFireball implements net.minecraft.world.entity.projectile.ItemSupplier {
    private float damage = 9;
    public EndBolt(EntityType<? extends EndBolt> type, Level level) { super(type, level); }
    public void shard(float value) { damage = value; }
    /** One of those thrown at whoever a move isn't for (SealGeometry.LOOSE_FLIGHT): worth less sent back. */
    boolean loose;
    /** Turned by a player: it is theirs now, and flies at the Dragon. */
    public boolean returned() { return getOwner() instanceof ServerPlayer; }
    /** A Riftwing's glob of breath rather than a shard. */
    public boolean glob() { return getType() == com.jayptucker.heroesevolved.registry.ModEntities.RIFT_GLOB.get(); }
    @Override public ItemStack getItem() { return new ItemStack(glob() ? Items.DRAGON_BREATH : Items.AMETHYST_SHARD); }
    /** Until it is sent back it passes the Seal's own brood and knots, and a glob its Dragon too. */
    @Override protected boolean canHitEntity(Entity target) {
        if (!returned() && (target instanceof Riftwing || target instanceof SealKnot
                || glob() && (target instanceof EnderDragonPart || target instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon))) return false;
        return super.canHitEntity(target);
    }
    @Override protected boolean shouldBurn() { return false; }
    /** A shard flies straight: no drag, so it lands exactly where and when its mark says. */
    @Override protected float getInertia() { return accelerationPower == 0 ? 1 : super.getInertia(); }
    @Override public void tick() {
        super.tick();
        if (!level().isClientSide) {
            if (tickCount > 180) discard();
            else if (glob()) { if (tickCount % 2 == 1) SetPiecePayload.sendSeeded((ServerLevel) level(), Piece.END_BROOD, position(), position().subtract(getDeltaMovement().scale(2)), 1, this, 0, SealBrood.seed(SealBrood.GLOB, returned() ? 1 : 0)); }
            else if (tickCount % 3 == 0) SetPiecePayload.sendSeeded((ServerLevel) level(), Piece.END_BATTLE_BOLT, position(), position().subtract(getDeltaMovement().scale(2)), 1, this, 0, returned() ? 7 : 0);
        }
    }
    /** A quake's push sends it back at the Dragon. */
    public void disrupt(ServerPlayer p) {
        setOwner(p);
        var battle = EndBattle.current();
        Vec3 aim = battle != null && battle.dragon != null && battle.dragon.isAlive() ? SealGeometry.chest(battle.dragon) : position().add(p.getLookAngle().scale(8));
        Vec3 to = aim.subtract(position());
        setDeltaMovement(to.lengthSqr() < 1e-4 ? p.getLookAngle() : to.normalize().scale(1.4));
        accelerationPower = 0;
        hurtMarked = true;
    }
    @Override protected void onHit(HitResult hit) { if (!level().isClientSide) impact(hit.getLocation(), hit instanceof EntityHitResult entityHit ? entityHit.getEntity() : null); }
    private void impact(Vec3 at, Entity direct) {
        if (!(level() instanceof ServerLevel level)) return;
        var battle = EndBattle.current();
        if (battle == null || battle.level != level) { discard(); return; }
        float radius = glob() ? SealGeometry.GLOB_RADIUS : SealGeometry.SHARD_RADIUS;
        Set<Entity> targets = new HashSet<>(level.getEntities(this, getBoundingBox().inflate(radius),
                e -> e instanceof LivingEntity && e.getBoundingBox().distanceToSqr(at) <= radius * radius));
        if (direct instanceof EnderDragonPart part) targets.add(part.parentMob);
        if (direct != null) targets.add(direct);
        for (Entity target : targets) {
            if (target == getOwner()) continue;
            if (returned()) {
                ServerPlayer owner = (ServerPlayer) getOwner();
                // A thrown crystal, not fire: the Dragon is immune to fire.
                if (target == battle.dragon || target instanceof SealKnot || target instanceof Riftwing) target.hurt(damageSources().thrown(this, owner), 14);
            } else if (target instanceof ServerPlayer p && battle.seal != null && battle.stage == EndBattle.DRAGON) {
                battle.seal.hit(p, glob() ? null : SealGeometry.Move.STARFALL, damage);
            }
        }
        if (glob() && !returned() && battle.seal != null && battle.stage == EndBattle.DRAGON) battle.seal.pool(battle.seal.groundAt(at), false);
        SetPiecePayload.sendSeeded(level, Piece.END_BATTLE_IMPACT, at, at, radius, null, 0, returned() ? 7 : 0);
        level.playSound(null, at.x, at.y, at.z, glob() ? net.minecraft.sounds.SoundEvents.SPLASH_POTION_BREAK : net.minecraft.sounds.SoundEvents.AMETHYST_CLUSTER_BREAK,
                net.minecraft.sounds.SoundSource.HOSTILE, 2, glob() ? .5F : .7F);
        discard();
    }
}

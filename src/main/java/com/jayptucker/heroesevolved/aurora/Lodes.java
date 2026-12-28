package com.jayptucker.heroesevolved.aurora;

import com.jayptucker.heroesevolved.item.ShipsCompassItem;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Lodes: slivers of charged iron standing along the wielder's field. Thrown ones come home, iron torn from the world or
 * a foe fills the orbit, and pulling iron in past a full orbit fills the glow for a Geomagnetic Storm. The Storm costs
 * nothing until the field starts on the iron in the wielder's own blood; when it ends they are Demagnetised, and the
 * Lodes lie where they fell until they are pulled back up.
 */
public final class Lodes extends Reserve {
    public static final Lodes LODES = new Lodes();
    /** Ticks for one Lode to be drawn from the ground's own iron. */
    public static final int REGROW = 50;

    private Lodes() { super(NewPowers.AURORA); }

    /** 8 at Level 1, 20 by Level 30, and as many more as the Ship's Compass has room for. */
    @Override protected boolean refills() { return true; }
    @Override public double capacity(ServerPlayer p) { return 8 + Math.floor((NewPowers.level(p, NewPowers.AURORA) - 1) * 12 / 29.0 + 1e-6) + (ShipsCompassItem.answers(p) ? ShipsCompassItem.LODES : 0); }

    @Override protected int pause() { return 30; }

    @Override protected double income(ServerPlayer p, Pool pool) {
        if (spent(p)) return 0;
        double near = AuroraField.ironNear(p);
        double place = p.level().dimension() == Level.NETHER ? .5 : p.level().dimension() == Level.END ? .6 : 1;
        // Whole Lodes only: the fraction builds in the pool and the art shows a new one as it completes.
        return (1 + near * 2) * place / REGROW;
    }

    /** Lodes ready to throw. */
    public int count(ServerPlayer p) { return surging(p) ? (int) capacity(p) : (int) Math.floor(of(p) + 1e-6); }

    /** Takes up to {@code n} whole Lodes and returns how many. */
    public int take(ServerPlayer p, int n) {
        int have = Math.min(n, count(p));
        if (have > 0) { spend(p, have); sync(p, false); }
        return have;
    }

    /** Iron pulled in from {@code from}: fills the orbit, then the glow. It is seen flying home. */
    public void pulled(ServerPlayer p, Vec3 from, double lodes) {
        if (lodes <= 0) return;
        double before = of(p), storm = p.level().isThundering() ? 1.5 : 1;
        give(p, lodes, false);
        double over = lodes - (of(p) - before);
        if (over > 0) glow(p, over / (capacity(p) * .6) * storm);
        SetPiecePayload.send(p.serverLevel(), Piece.AURORA_HOME, from, p.position(), (float) Math.max(1, Math.ceil(lodes)), p);
        sync(p, false);
    }

    /** A thrown Lode is home: back in the orbit, without counting as iron pulled in. */
    public void returned(ServerPlayer p, int n) { if (!surging(p)) give(p, n, false); sync(p, false); }

    // ---- The Storm

    @Override protected int safeTicks(ServerPlayer p) { return SAFE_TICKS + (SkillTreeService.has(p, "aurora_storm_sense") ? 80 : 0); }
    @Override protected int spentTicks(ServerPlayer p, int held) {
        int ticks = super.spentTicks(p, held);
        return SkillTreeService.has(p, "aurora_storm_sense") ? ticks * 3 / 5 : ticks;
    }

    @Override protected void surgeStarted(ServerPlayer p, Pool pool) {
        pool.amount = capacity(p);
        SetPiecePayload.send(p.serverLevel(), Piece.AURORA_STORM, p.position(), p.position().add(0, 1, 0), 1, p);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1.4F, .5F);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, .6F, 1.4F);
        p.displayClientMessage(Component.translatable("aurora.heroesevolved.storm"), true);
    }

    @Override protected void surged(ServerPlayer p, Pool pool, int over) {
        int age = (int) (now(p) - pool.surgeAt);
        // Iron near enough drifts in on its own; enemy shots are drawn in with it.
        if (age % 4 == 0) AuroraField.drift(p, SkillTreeService.has(p, "aurora_magnetar") ? 40 : 12);
        if (over > 0) {
            if (over == 1) p.displayClientMessage(Component.translatable("aurora.heroesevolved.storm_burns"), true);
            for (Projectile shot : com.jayptucker.heroesevolved.newpower.Shots.near(p, p.position().add(0, 1, 0), 10)) {
                Vec3 to = p.getBoundingBox().getCenter().subtract(shot.position());
                if (to.lengthSqr() > 4) shot.setDeltaMovement(shot.getDeltaMovement().add(to.normalize().scale(.06)));
            }
            // It pulls at the iron in the wielder's own blood, a little more each second; it never kills by itself.
            if (over % 20 == 0) {
                float hurt = Math.min(5, .5F + over / 20F * .5F);
                if (p.getHealth() > hurt + 1) p.hurt(p.damageSources().magic(), hurt);
                else endSurge(p);
            }
        }
    }

    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) {
        int fallen = (int) Math.floor(pool.amount);
        pool.amount = 0; pool.spentAt = now(p);
        Vec3 at = p.position();
        if (SkillTreeService.has(p, "aurora_iron_rain")) AuroraNodes.ironRain(p, fallen);
        else AuroraField.dropped(p, at, fallen);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.CHAIN_FALL, SoundSource.PLAYERS, 1.2F, .7F);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1, .8F);
        p.displayClientMessage(Component.translatable("aurora.heroesevolved.demagnetised"), true);
    }


    @Override protected int flags(ServerPlayer p) { return AuroraService.flags(p); }
}

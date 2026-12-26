package com.jayptucker.heroesevolved.cryo;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.phys.Vec3;

/**
 * The bands of rime up a cryokinetic's sleeves, one for each still they are allowed; the ones in use have a thread of coral in them.
 * Nothing is spent: it only counts. With every one in use they can start <b>Dead Calm</b>: for eight seconds whatever comes within six
 * blocks stops in the air by itself, and then it all breaks together, outward. Their hands are numb after, for longer the longer they
 * stayed; a friend with fire warms them.
 */
public final class Bands extends Reserve {
    public static final Bands BANDS = new Bands();

    private Bands() { super(ModAbilities.CRYOKINESIS_ID); }

    @Override public double capacity(ServerPlayer p) { return CryoGeometry.allowed(CryoMoves.level(p)); }
    @Override protected double income(ServerPlayer p, Pool pool) {
        int used = Stills.count(p);
        if (!spent(p) && !pool.given) pool.glow = Math.clamp(used / capacity(p), 0, 1);
        return capacity(p) - used - pool.amount;
    }
    @Override protected int safeTicks(ServerPlayer p) { return CryoGeometry.CALM_TICKS; }
    @Override protected int spentTicks(ServerPlayer p, int held) { return CryoGeometry.NUMB_HANDS + Math.max(0, held - CryoGeometry.CALM_TICKS); }

    @Override protected void surgeStarted(ServerPlayer p, Pool pool) {
        CryoMoves.pose(p, ArmPose.CRYO_WHITEOUT, 24);
        CryoMoves.show(p, Piece.CRYO_CALM, p.position(), p.position(), CryoGeometry.CALM, p);
        CryoMoves.sound(p, p.position(), SoundEvents.BEACON_DEACTIVATE, 1.2F, .5F);
        CryoMoves.sound(p, p.position(), SoundEvents.PLAYER_HURT_FREEZE, 1, .5F);
        CameraShakePayload.sendAround(p.serverLevel(), p.position(), CryoGeometry.CALM * 1.5, .4F, 8);
        CryoMoves.say(p, "cryo.heroesevolved.dead_calm");
    }
    @Override protected void surged(ServerPlayer p, Pool pool, int over) {
        long age = now(p) - pool.surgeAt;
        if (over == 1) CryoMoves.say(p, "cryo.heroesevolved.dead_calm_over");
        if (age % 20 == 10) CryoMoves.show(p, Piece.CRYO_CALM, p.position(), p.position(), CryoGeometry.CALM + .5, p);
        for (Entity e : p.serverLevel().getEntities(p, p.getBoundingBox().inflate(CryoGeometry.CALM), e -> e.isAlive() && e.distanceTo(p) <= CryoGeometry.CALM)) {
            if (e instanceof LivingEntity t) { if (StyleHits.hostile(p, t) && !(t instanceof ServerPlayer)) Stills.foe(p, t, true, CryoGeometry.CALM_MOST + 40); }
            else if (Catches.incoming(p, e)) Stills.thing(p, e);
        }
        for (Still s : Stills.of(p)) if (s.kind != Still.Kind.SPEED) s.until = Math.max(s.until, now(p) + 30);
        if (over >= CryoGeometry.CALM_MOST - CryoGeometry.CALM_TICKS) endSurge(p);
    }
    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) {
        for (Still s : Stills.of(p)) {
            if (s.kind == Still.Kind.SPEED || s.kind == Still.Kind.FALL) continue;
            Stills.turn(s, s.middle().subtract(p.getBoundingBox().getCenter()));
            Stills.crack(s, 1);
        }
        if (!p.isAlive()) return;
        CryoMoves.pose(p, ArmPose.CRYO_SHATTER, 14);
        CryoMoves.sound(p, p.position(), SoundEvents.GLASS_BREAK, 1.6F, .5F);
        CameraShakePayload.sendAround(p.serverLevel(), p.position(), CryoGeometry.CALM * 1.5, .7F, 10);
        CryoMoves.say(p, "cryo.heroesevolved.numb_hands");
    }

    /** Numb hands by a fire, or a friend holding one, are warm again. */
    void warm() {
        for (Pool pool : pools()) {
            ServerPlayer p = pool.player;
            if (!spent(p) || now(p) % 5 != 0) continue;
            boolean warm = p.level().getBlockStatesIfLoaded(p.getBoundingBox().inflate(2)).anyMatch(b -> b.is(BlockTags.FIRE) || b.getBlock() instanceof CampfireBlock && b.getValue(CampfireBlock.LIT));
            for (ServerPlayer f : p.serverLevel().players()) if (!warm && f != p && f.distanceTo(p) < 4 && Allies.allied(p, f)) warm = f.isOnFire() || holdsFire(f);
            if (!warm) continue;
            pool.spentUntil = -1000;
            CryoMoves.say(p, "cryo.heroesevolved.warmed");
            CryoMoves.sound(p, p.position(), SoundEvents.FIRE_AMBIENT, 1, 1.4F);
            sync(p, true);
        }
    }
    private static boolean holdsFire(ServerPlayer f) {
        return f.isHolding(s -> s.is(Items.TORCH) || s.is(Items.SOUL_TORCH) || s.is(Items.LAVA_BUCKET) || s.is(Items.FLINT_AND_STEEL) || s.is(Items.CAMPFIRE) || s.is(Items.FIRE_CHARGE))
                || com.jayptucker.heroesevolved.newpower.NewPowers.wields(f, ModAbilities.PYROKINESIS_ID);
    }
}

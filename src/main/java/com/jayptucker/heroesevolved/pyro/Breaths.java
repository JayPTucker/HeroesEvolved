package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The bars that glow in a pyrokinetic's ribs, one for each fire they hold dark ({@link Embers}): a count of what is out, not
 * something to spend. Holding as many as they can fills the glow, and so does every breath taken, a little at a time; full, it is
 * <b>Runaway</b>, when nothing waits. What follows is their own air: Out of Puff, longer the longer they stayed, unless a friend
 * stands by them for a second.
 */
public final class Breaths extends Reserve {
    public static final Breaths BREATHS = new Breaths();
    private static final ResourceLocation BENT = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "out_of_puff");
    private final Map<UUID, Integer> beside = new HashMap<>();

    private Breaths() { super(ModAbilities.PYROKINESIS_ID); }

    @Override public double capacity(ServerPlayer p) { return PyroGeometry.ribs(PyroMoves.level(p)); }
    /** The bars are however many are dark now. */
    @Override protected double income(ServerPlayer p, Pool pool) { return Embers.breaths(p) - pool.amount; }
    @Override protected int spentTicks(ServerPlayer p, int held) { return PyroGeometry.PUFFED + Math.max(0, held - SAFE_TICKS); }
    @Override protected int flags(ServerPlayer p) { return PyroMoves.flags(p); }

    /** Another fire has gone dark: the bar lights, and the glow with it. */
    void took(ServerPlayer p) {
        glow(p, Embers.breaths(p) >= capacity(p) ? 1 : 1 / (capacity(p) * 2));
        pool(p).amount = Embers.breaths(p);
        sync(p, true);
    }

    @Override protected void surgeStarted(ServerPlayer p, Pool pool) {
        PyroMoves.pose(p, ArmPose.PYRO_RUNAWAY, 26);
        PyroMoves.show(p, Piece.PYRO_RUNAWAY, p.position(), p.position().add(0, 1, 0), 1, p);
        PyroMoves.sound(p, p.position(), SoundEvents.BLAZE_SHOOT, 1.6F, .45F);
        PyroMoves.sound(p, p.position(), SoundEvents.SOUL_ESCAPE.value(), 1.6F, .6F);
        PyroMoves.say(p, "pyro.heroesevolved.runaway");
        Embers.open(p, Embers.held(p).stream().map(e -> e.body).toList());
    }

    @Override protected void surged(ServerPlayer p, Pool pool, int over) {
        pool.amount = Embers.breaths(p);
        if (over == 1) PyroMoves.say(p, "pyro.heroesevolved.runaway_over");
        if (over >= PyroGeometry.RUNAWAY_LONGEST - SAFE_TICKS) endSurge(p);
    }

    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) {
        pool.amount = 0;
        beside.remove(p.getUUID());
        // Any fire they have in the world goes out with their breath.
        Casts.forget(p, ModAbilities.PYROKINESIS_ID);
        Embers.forget(p);
        PyroFlightService.stop(p, true);
        if (!p.isAlive()) return;
        int ticks = spentTicks(p, held);
        PyroMoves.pose(p, ArmPose.PYRO_PUFFED, ticks);
        PyroMoves.show(p, Piece.PYRO_PUFFED, p.position(), p.position().add(0, 1, 0), 1, p);
        PyroMoves.sound(p, p.position(), SoundEvents.FIRE_EXTINGUISH, 1.2F, .55F);
        PyroMoves.sound(p, p.position(), SoundEvents.PLAYER_BREATH, 1, .7F);
        PyroMoves.say(p, "pyro.heroesevolved.out_of_puff");
        ScreenTintPayload.send(p, 0x66100804, Math.min(100, ticks), ScreenTintPayload.Style.VIGNETTE);
        var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.addOrUpdateTransientModifier(new AttributeModifier(BENT, -.45, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    /** Bent over, hands on knees: a friend beside them for a second gives them their breath back. */
    void puffed(ServerPlayer p) {
        if (!spent(p)) { stand(p); return; }
        p.setSprinting(false);
        boolean friend = false;
        for (LivingEntity t : Casts.friends(p, p.position(), 2.2, false)) if (t instanceof ServerPlayer) friend = true;
        if (!friend) { beside.remove(p.getUUID()); return; }
        if (beside.merge(p.getUUID(), 1, Integer::sum) < PyroGeometry.BREATH_BACK) return;
        breathe(p);
    }
    /** Their breath back, all at once. True if they were out of it. */
    public boolean breathe(ServerPlayer p) {
        if (!spent(p)) return false;
        pool(p).spentUntil = -1000;
        stand(p);
        PyroMoves.unpose(p);
        PyroMoves.sound(p, p.position(), SoundEvents.PLAYER_BREATH, 1, 1.2F);
        PyroMoves.say(p, "pyro.heroesevolved.breath_back");
        sync(p, true);
        return true;
    }
    private void stand(ServerPlayer p) {
        beside.remove(p.getUUID());
        var speed = p.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && speed.hasModifier(BENT)) speed.removeModifier(BENT);
    }

    @Override public void forget(ServerPlayer p) { stand(p); super.forget(p); }
    @Override public void clear() { super.clear(); beside.clear(); }
}

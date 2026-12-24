package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The arcs that climb an electrokinetic's back like the gap of a Jacob's ladder. Each turn of line laid takes one off
 * ({@code pool.away}); when the circuit closes they all fly home along it. One that isn't on a line comes home by itself
 * in {@link ElectroGeometry#RUNG_HOME} ticks. The glow is the arc between the palms: every foe a closing strikes feeds it,
 * and full it is <b>Arc Flash</b>, when the wielder is the circuit. What follows is a blown fuse: everything dark, longer
 * the longer they stayed, unless somebody jump-starts them ({@link #jumpStart}).
 */
public final class Rungs extends Reserve {
    public static final Rungs RUNGS = new Rungs();
    private static final ResourceLocation LIGHT = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "arc_flash");
    /** Bring the Weather: whose rungs come home three times as fast, and until when. */
    private final Map<UUID, Long> storms = new HashMap<>();

    private Rungs() { super(ModAbilities.ELECTROKINESIS_ID); }

    @Override public double capacity(ServerPlayer p) { return ElectroGeometry.rungs(ElectroMoves.level(p)); }

    @Override protected double income(ServerPlayer p, Pool pool) {
        if (spent(p)) return 0;
        double room = capacity(p) - pool.away - pool.amount;
        if (room <= 0) return 0;
        double rate = 1.0 / ElectroGeometry.RUNG_HOME;
        if (now(p) < storms.getOrDefault(p.getUUID(), -1000L)) rate *= 3;
        else if (p.serverLevel().isRainingAt(p.blockPosition().above())) rate *= p.serverLevel().isThundering() ? 2 : 1.5;
        return Math.min(room, rate);
    }
    @Override protected int spentTicks(ServerPlayer p, int held) { return ElectroGeometry.FUSE + Math.max(0, held - SAFE_TICKS); }
    @Override protected int flags(ServerPlayer p) { return ElectroMoves.flags(p); }

    /** Rungs at home that a line can take: a part of one is still on its way. */
    public int home(ServerPlayer p) { return (int) Math.floor(of(p) + 1e-6); }

    /** Takes up to {@code n} rungs onto the line; none leave in Arc Flash, when everything is free. Returns how many went. */
    int lay(ServerPlayer p, int n) {
        if (surging(p)) return 0;
        int out = Math.min(n, home(p));
        if (out > 0) { spend(p, out); pool(p).away += out; }
        return out;
    }
    /** {@code n} rungs came off a line without it closing: they find their own way home. */
    void drop(ServerPlayer p, int n) { Pool pool = pool(p); pool.away = Math.max(0, pool.away - n); }
    /** The circuit closed: every rung on it flies home at once. */
    void home(ServerPlayer p, int n) { drop(p, n); if (!spent(p)) give(p, n, false); }

    /** Bring the Weather. */
    void storm(ServerPlayer p, int ticks) { storms.put(p.getUUID(), now(p) + ticks); }

    // ---- Arc Flash

    @Override public boolean surge(ServerPlayer p, boolean free) {
        Circuit c = Circuit.of(p);
        if (c != null) c.clear(true);
        return super.surge(p, free);
    }

    @Override protected void surgeStarted(ServerPlayer p, Pool pool) {
        pool.amount = capacity(p);
        var gravity = p.getAttribute(Attributes.GRAVITY);
        if (gravity != null) gravity.addOrUpdateTransientModifier(new AttributeModifier(LIGHT, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        com.jayptucker.heroesevolved.combat.StyleMotion.push(p, p.getDeltaMovement().multiply(1, 0, 1).add(0, .06, 0));
        ElectroMoves.pose(p, ArmPose.ELECTRO_FLASH_ON, 24);
        ElectroMoves.show(p, Piece.ELECTRO_ARC_FLASH, p.position(), p.position().add(0, 1, 0), ElectroGeometry.FLASH_REACH, p);
        ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_POWER_UP.get(), 1.2F, 1);
        ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_BOLT.get(), 1, 1.1F);
        ElectroMoves.say(p, "electro.heroesevolved.arc_flash");
    }

    @Override protected void surged(ServerPlayer p, Pool pool, int over) {
        p.resetFallDistance();
        if (over >= ElectroGeometry.FLASH_LONGEST - SAFE_TICKS) { endSurge(p); return; }
        if (over == 1) ElectroMoves.say(p, "electro.heroesevolved.arc_flash_over");
        int age = (int) (now(p) - pool.surgeAt);
        if (age % 20 == 10) for (LivingEntity t : Circuit.within(p, p.position(), ElectroGeometry.FLASH_REACH)) Circuit.link(p, t, 1, true);
        if (age % 20 == 0 && age > 0) Circuit.close(p, 1, Circuit.How.FLASH, null);
    }

    @Override protected void surgeEnded(ServerPlayer p, Pool pool, int held) {
        light(p);
        Circuit c = Circuit.of(p);
        if (c != null) c.clear(false);
        pool.amount = 0; pool.away = 0;
        if (!p.isAlive()) return;
        ElectroMoves.say(p, "electro.heroesevolved.fuse_blown");
        ElectroMoves.show(p, Piece.ELECTRO_FUSE, p.position(), p.position().add(0, 1, 0), 1, p);
        ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_POWER_DOWN.get(), 1.2F, .9F);
        ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_FRY.get(), .8F, .8F);
        ScreenTintPayload.send(p, 0x66000814, Math.min(100, spentTicks(p, held)), ScreenTintPayload.Style.VIGNETTE);
        com.jayptucker.heroesevolved.grid.GridDisruption.brownout(p.serverLevel(), p.blockPosition(), 6, spentTicks(p, held));
    }

    /** Blows the fuse without a flash before it (Spare Fuse): dark for {@code ticks}. */
    void blow(ServerPlayer p, int ticks) {
        Circuit c = Circuit.of(p);
        if (c != null) c.clear(false);
        Pool pool = pool(p);
        if (pool.surging) endSurge(p);
        pool.amount = 0; pool.away = 0; pool.glow = 0;
        pool.spentUntil = now(p) + ticks;
        sync(p, true);
    }

    /** Power from outside: a hand on something live, or a friend's hit. True if there was a dark fuse to mend. */
    public boolean jumpStart(ServerPlayer p) {
        if (!spent(p)) return false;
        Pool pool = pool(p);
        pool.spentUntil = -1000; pool.amount = capacity(p);
        sync(p, true);
        Vec3 c = p.position().add(0, 1, 0);
        ElectroMoves.show(p, Piece.ELECTRO_JUMP, p.position(), c, 1, p);
        ElectroMoves.sound(p, c, ModSounds.ELECTRO_POWER_UP.get(), 1, 1.2F);
        ElectroMoves.say(p, "electro.heroesevolved.jump_started");
        return true;
    }

    private static void light(ServerPlayer p) {
        var gravity = p.getAttribute(Attributes.GRAVITY);
        if (gravity != null) gravity.removeModifier(LIGHT);
    }

    @Override public void forget(ServerPlayer p) { light(p); super.forget(p); storms.remove(p.getUUID()); }
    @Override public void clear() { super.clear(); storms.clear(); }

    /** Whether they have grown as far as an electrokinetic grows: sparks underfoot, eyes that light. */
    static boolean grown(ServerPlayer p) { return NewPowers.growth(ElectroMoves.level(p)) >= 2; }
}
